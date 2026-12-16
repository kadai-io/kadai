/*
 * Copyright [2026] [envite consulting GmbH]
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 *
 *
 */

import { DOCUMENT, inject } from '@angular/core';
import {
  HttpErrorResponse,
  HttpHandlerFn,
  HttpHeaders,
  HttpInterceptorFn,
  HttpRequest,
  HttpXsrfTokenExtractor
} from '@angular/common/http';
import { tap } from 'rxjs/operators';
import { environment } from 'environments/environment';
import { NotificationService } from 'app/shared/services/notifications/notification.service';
import { RequestInProgressService } from 'app/shared/services/request-in-progress/request-in-progress.service';
import { RuntimeConfigService } from 'app/shared/services/runtime-config/runtime-config.service';

interface ErrorNotification {
  key: string;
  messageVariables: object;
}

const FALLBACK_NOTIFICATION: ErrorNotification = { key: 'FALLBACK', messageVariables: {} };

// Requests that must not change anything on the server. Like Angular's own XSRF handling, they never carry the token.
const SAFE_METHODS: ReadonlyArray<string> = ['GET', 'HEAD'];

export const tokenInterceptor: HttpInterceptorFn = (req: HttpRequest<unknown>, next: HttpHandlerFn) => {
  let request = req;
  if (!environment.production) {
    request = req.clone({ headers: req.headers.set('Authorization', 'Basic YWRtaW46YWRtaW4=') });
  }
  return next(request);
};

export const httpClientInterceptor: HttpInterceptorFn = (request: HttpRequest<unknown>, next: HttpHandlerFn) => {
  const tokenExtractor = inject(HttpXsrfTokenExtractor);
  const notificationService = inject(NotificationService);
  const requestInProgressService = inject(RequestInProgressService);
  const runtimeConfigService = inject(RuntimeConfigService);
  const baseUri = inject(DOCUMENT).baseURI;

  let req = request;
  if (req.headers.get('Content-Type') === 'multipart/form-data') {
    req = req.clone({ headers: new HttpHeaders() });
  } else if (req.body !== null) {
    // A content type describes the body. Without one it is pointless and, for requests to other origins
    // (e.g. icons), it would turn a simple request into one that needs a CORS preflight.
    req = req.clone({ setHeaders: { 'Content-Type': 'application/hal+json' } });
  }
  const kadaiUrls = [runtimeConfigService.kadaiRestUrl, runtimeConfigService.kadaiLogoutUrl];
  if (!SAFE_METHODS.includes(req.method) && isKadaiRequest(req.url, baseUri, kadaiUrls)) {
    const token = tokenExtractor.getToken();
    if (token !== null) {
      req = req.clone({ setHeaders: { 'X-XSRF-TOKEN': token } });
    }
  }
  if (!environment.production) {
    req = req.clone({ headers: req.headers.set('Authorization', 'Basic YWRtaW46YWRtaW4=') });
  }
  return next(req).pipe(
    tap({
      error: (error) => {
        requestInProgressService.setRequestInProgress(false);

        if (
          error.status !== 404 &&
          (!(error instanceof HttpErrorResponse) || (error.url ?? '').indexOf('environment-information.json') === -1)
        ) {
          const { key, messageVariables } = toErrorNotification(error);
          notificationService.showError(key, messageVariables);
        }
      }
    })
  );
};

// The XSRF token is a secret of the user's session and must not be handed to anyone but KADAI. Angular's own
// XSRF handling skips every request to another origin. That does not cover the development setup, where the UI and
// the REST API are on different ports of the same host (they share the cookie) and the REST API is configured as an
// absolute URL. So the token is sent to (non-safe) requests
//  - to the origin that serves the UI (this includes all relative URLs), and
//  - to the configured KADAI endpoints, e.g. the REST API, which are compared by origin and path.
// Everything else, including anything that cannot be parsed, is treated as foreign.
function isKadaiRequest(requestUrl: string, baseUri: string, kadaiUrls: string[]): boolean {
  const target = parseUrl(requestUrl, baseUri);
  // URLs with an opaque origin (data:, blob:, ...) are never KADAI, not even if the page itself has one.
  if (target === null || target.origin === 'null') {
    return false;
  }
  if (target.origin === new URL(baseUri).origin) {
    return true;
  }
  return kadaiUrls.some((kadaiUrl) => {
    const endpoint = parseUrl(kadaiUrl, baseUri);
    return endpoint !== null && isEndpointOrBelow(target, endpoint);
  });
}

// Compares parsed URLs instead of strings: a plain `startsWith` would also match `http://host.example.com` for
// `http://host`, `http://host@example.com` or `http://host/kadai/api-foo` for `http://host/kadai/api`.
function isEndpointOrBelow(target: URL, endpoint: URL): boolean {
  if (target.origin !== endpoint.origin) {
    return false;
  }
  const endpointPath = endpoint.pathname.replace(/\/$/, '');
  return target.pathname === endpointPath || target.pathname.startsWith(`${endpointPath}/`);
}

function parseUrl(url: string, base: string): URL | null {
  try {
    return new URL(url, base);
  } catch {
    return null;
  }
}

// The error body is not guaranteed to be a KADAI error object: it can be empty (e.g. a 401 without body),
// plain text or HTML. Reading it must never throw, otherwise the original HTTP error is replaced.
function toErrorNotification(error: unknown): ErrorNotification {
  const body = error instanceof HttpErrorResponse ? error.error : undefined;
  const kadaiError = isObject(body) ? body['error'] : undefined;
  if (!isObject(kadaiError) || typeof kadaiError['key'] !== 'string') {
    return FALLBACK_NOTIFICATION;
  }
  return {
    key: kadaiError['key'],
    messageVariables: isObject(kadaiError['messageVariables']) ? kadaiError['messageVariables'] : {}
  };
}

function isObject(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}
