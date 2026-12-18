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

import { DOCUMENT } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import {
  HttpClient,
  HttpErrorResponse,
  HttpXsrfTokenExtractor,
  provideHttpClient,
  withInterceptors,
  withNoXsrfProtection
} from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { httpClientInterceptor } from './http-client.interceptor';
import { NotificationService } from 'app/shared/services/notifications/notification.service';
import { RequestInProgressService } from 'app/shared/services/request-in-progress/request-in-progress.service';
import { RuntimeConfigService } from 'app/shared/services/runtime-config/runtime-config.service';

describe('httpClientInterceptor', () => {
  const url = 'http://host/kadai/api/v1/tasks';

  let http: HttpClient;
  let httpMock: HttpTestingController;
  let xsrfToken: string | null;
  const runtimeConfigService = { kadaiRestUrl: '', kadaiLogoutUrl: '' };
  const notificationService = { showError: vi.fn() };
  const requestInProgressService = { setRequestInProgress: vi.fn() };

  beforeEach(() => {
    xsrfToken = null;
    runtimeConfigService.kadaiRestUrl = 'http://host/kadai/api';
    runtimeConfigService.kadaiLogoutUrl = 'http://host/kadai/logout';
    notificationService.showError.mockClear();
    requestInProgressService.setRequestInProgress.mockClear();

    TestBed.configureTestingModule({
      providers: [
        // Angular's own XSRF interceptor adds the token to same-origin requests by itself, which would mask what
        // this interceptor does.
        provideHttpClient(withNoXsrfProtection(), withInterceptors([httpClientInterceptor])),
        provideHttpClientTesting(),
        { provide: HttpXsrfTokenExtractor, useValue: { getToken: () => xsrfToken } },
        { provide: RuntimeConfigService, useValue: runtimeConfigService },
        { provide: NotificationService, useValue: notificationService },
        { provide: RequestInProgressService, useValue: requestInProgressService }
      ]
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  const failWith = (body: string | object | null, status: number, requestUrl = url): HttpErrorResponse => {
    let received: HttpErrorResponse | undefined;
    http.get(requestUrl).subscribe({ error: (error) => (received = error) });
    httpMock.expectOne(requestUrl).flush(body, { status, statusText: 'Error' });
    return received!;
  };

  describe('request headers', () => {
    it('should never add credentials', () => {
      http.get(url).subscribe();

      const req = httpMock.expectOne(url);
      expect(req.request.headers.has('Authorization')).toBe(false);
      req.flush({});
    });

    it('should keep an Authorization header that the caller set explicitly', () => {
      http.get(url, { headers: { Authorization: 'Bearer caller-token' } }).subscribe();

      const req = httpMock.expectOne(url);
      expect(req.request.headers.get('Authorization')).toBe('Bearer caller-token');
      req.flush({});
    });

    describe('content type', () => {
      it.each([
        ['POST', () => http.post(url, { name: 'task' })],
        ['PUT', () => http.put(url, { name: 'task' })],
        ['POST with an empty string body', () => http.post(url, '')]
      ])('should add the hal+json content type to a %s request with a body', (_, send) => {
        send().subscribe();

        const req = httpMock.expectOne(url);
        expect(req.request.headers.get('Content-Type')).toBe('application/hal+json');
        req.flush({});
      });

      it.each([
        ['GET', () => http.get(url)],
        ['DELETE', () => http.delete(url)],
        ['POST without a body', () => http.post(url, null)]
      ])('should not add a content type to a %s request', (_, send) => {
        send().subscribe();

        const req = httpMock.expectOne(url);
        expect(req.request.headers.has('Content-Type')).toBe(false);
        req.flush({});
      });

      it('should not add a content type to requests to other origins', () => {
        http.get('https://cdn.example.com/icons/external.svg').subscribe();

        const req = httpMock.expectOne('https://cdn.example.com/icons/external.svg');
        expect(req.request.headers.has('Content-Type')).toBe(false);
        req.flush({});
      });

      it('should not add the hal+json content type to multipart requests', () => {
        http.post(url, new FormData(), { headers: { 'Content-Type': 'multipart/form-data' } }).subscribe();

        const req = httpMock.expectOne(url);
        expect(req.request.headers.get('Content-Type')).toBeNull();
        req.flush({});
      });
    });

    describe('XSRF token', () => {
      beforeEach(() => {
        xsrfToken = 'token-123';
      });

      const sendTo = (requestUrl: string, method = 'POST'): string | null => {
        const hasBody = ['POST', 'PUT', 'PATCH'].includes(method);
        http.request(method, requestUrl, hasBody ? { body: {} } : {}).subscribe();
        const req = httpMock.expectOne(requestUrl);
        const sent = req.request.headers.get('X-XSRF-TOKEN');
        req.flush({});
        return sent;
      };

      it('should not add an XSRF header without a token', () => {
        xsrfToken = null;

        expect(sendTo(url)).toBeNull();
      });

      it.each([
        ['an absolute REST API URL', 'http://host/kadai/api/v1/tasks'],
        ['the absolute REST API URL itself', 'http://host/kadai/api'],
        ['an absolute REST API URL with a query', 'http://host/kadai/api/v1/tasks?state=READY'],
        ['an absolute REST API URL with a different case in the host', 'http://HOST/kadai/api/v1/tasks'],
        ['an absolute REST API URL with an explicit default port', 'http://host:80/kadai/api/v1/tasks'],
        ['the absolute logout URL', 'http://host/kadai/logout']
      ])('should add the XSRF token to %s', (_, requestUrl) => {
        expect(sendTo(requestUrl)).toBe('token-123');
      });

      it.each(['POST', 'PUT', 'PATCH', 'DELETE'])(
        'should add the XSRF token to %s requests to the REST API',
        (method) => {
          expect(sendTo(url, method)).toBe('token-123');
        }
      );

      it.each([
        ['the REST API', url],
        ['the logout URL', 'http://host/kadai/logout'],
        ['a root relative URL', '/kadai/api/v1/tasks'],
        ['an absolute URL on the origin of the UI', `${new URL(document.baseURI).origin}/kadai/api/v1/tasks`]
      ])('should not add the XSRF token to GET and HEAD requests to %s', (_, requestUrl) => {
        expect(sendTo(requestUrl, 'GET')).toBeNull();
        expect(sendTo(requestUrl, 'HEAD')).toBeNull();
      });

      it.each([
        ['a root relative URL', '/kadai/api/v1/tasks'],
        ['a document relative URL', 'kadai/api/v1/tasks'],
        ['a relative URL outside of the REST API', 'environments/data-sources/some-file.json'],
        ['an absolute URL on the origin of the UI', `${new URL(document.baseURI).origin}/kadai/api/v1/tasks`]
      ])('should add the XSRF token to %s', (_, requestUrl) => {
        expect(sendTo(requestUrl)).toBe('token-123');
      });

      it('should add the XSRF token to a relative REST API URL when the REST API is configured relatively', () => {
        runtimeConfigService.kadaiRestUrl = '/kadai/api';
        runtimeConfigService.kadaiLogoutUrl = '/kadai/logout';

        expect(sendTo('/kadai/api/v1/tasks')).toBe('token-123');
        expect(sendTo('/kadai/logout')).toBe('token-123');
      });

      it('should add the XSRF token when the REST API is configured with a trailing slash', () => {
        runtimeConfigService.kadaiRestUrl = 'http://host/kadai/api/';

        expect(sendTo('http://host/kadai/api/v1/tasks')).toBe('token-123');
        expect(sendTo('http://host/kadai/api')).toBe('token-123');
      });

      it('should add the XSRF token when the REST API is configured without a path', () => {
        runtimeConfigService.kadaiRestUrl = 'http://api.example.com';

        expect(sendTo('http://api.example.com/v1/tasks')).toBe('token-123');
        expect(sendTo('http://api.example.com.example.net/v1/tasks')).toBeNull();
        expect(sendTo('http://api.example.com@example.net/v1/tasks')).toBeNull();
      });

      it('should follow a changed runtime configuration', () => {
        runtimeConfigService.kadaiRestUrl = 'http://other-host:8080/kadai/api';

        expect(sendTo('http://other-host:8080/kadai/api/v1/tasks')).toBe('token-123');
        expect(sendTo(url)).toBeNull();
      });

      it.each([
        ['an absolute URL on another origin', 'https://cdn.example.com/icons/external.svg'],
        ['a protocol relative URL on another origin', '//cdn.example.com/icons/external.svg'],
        ['another origin with the path of the REST API', 'https://cdn.example.com/kadai/api/v1/tasks'],
        ['the REST API host on another port', 'http://host:9090/kadai/api/v1/tasks'],
        ['the REST API host with another protocol', 'https://host/kadai/api/v1/tasks'],
        ['a host that merely starts like the REST API host', 'http://host.example.com/kadai/api/v1/tasks'],
        ['another host that carries the REST API host as user name', 'http://host@example.com/kadai/api/v1/tasks'],
        ['a path that merely starts like the REST API path', 'http://host/kadai/api-foo/v1/tasks'],
        ['a path that leaves the REST API path', 'http://host/kadai/api/../other'],
        ['another path on the REST API host', 'http://host/icons/external.svg'],
        ['a URL that cannot be parsed', 'http://'],
        ['a data URL', 'data:image/svg+xml,%3Csvg%2F%3E']
      ])('should not add the XSRF token to %s', (_, requestUrl) => {
        expect(sendTo(requestUrl)).toBeNull();
      });

      it('should not add the XSRF token to other origins when no REST API URL is configured', () => {
        runtimeConfigService.kadaiRestUrl = '';
        runtimeConfigService.kadaiLogoutUrl = '';

        expect(sendTo('https://cdn.example.com/icons/external.svg')).toBeNull();
        expect(sendTo('/kadai/api/v1/tasks')).toBe('token-123');
      });

      it('should not add the XSRF token to URLs with an opaque origin, not even when the page has one', () => {
        TestBed.resetTestingModule();
        TestBed.configureTestingModule({
          providers: [
            provideHttpClient(withNoXsrfProtection(), withInterceptors([httpClientInterceptor])),
            provideHttpClientTesting(),
            { provide: DOCUMENT, useValue: { baseURI: 'about:blank' } },
            { provide: HttpXsrfTokenExtractor, useValue: { getToken: () => xsrfToken } },
            { provide: RuntimeConfigService, useValue: runtimeConfigService },
            { provide: NotificationService, useValue: notificationService },
            { provide: RequestInProgressService, useValue: requestInProgressService }
          ]
        });
        http = TestBed.inject(HttpClient);
        httpMock = TestBed.inject(HttpTestingController);

        expect(sendTo('data:image/svg+xml,%3Csvg%2F%3E')).toBeNull();
        expect(sendTo('/kadai/api/v1/tasks')).toBeNull();
        expect(sendTo(url)).toBe('token-123');
      });

      it('should ignore a configured URL that cannot be parsed', () => {
        runtimeConfigService.kadaiRestUrl = 'http://';

        expect(sendTo('https://cdn.example.com/icons/external.svg')).toBeNull();
        expect(sendTo('http://host/kadai/logout')).toBe('token-123');
      });
    });
  });

  describe('error handling', () => {
    it('should show the KADAI error key with its message variables', () => {
      failWith({ error: { key: 'TASK_INVALID_STATE', messageVariables: { taskId: 'TKI:1' } } }, 409);

      expect(notificationService.showError).toHaveBeenCalledWith('TASK_INVALID_STATE', { taskId: 'TKI:1' });
    });

    it('should default missing message variables of a KADAI error', () => {
      failWith({ error: { key: 'TASK_INVALID_STATE' } }, 409);

      expect(notificationService.showError).toHaveBeenCalledWith('TASK_INVALID_STATE', {});
    });

    it('should keep the original error and show a fallback notification for an empty 401 body', () => {
      const error = failWith(null, 401);

      expect(error).toBeInstanceOf(HttpErrorResponse);
      expect(error.status).toBe(401);
      expect(notificationService.showError).toHaveBeenCalledWith('FALLBACK', {});
    });

    it.each([
      ['plain text', 'Internal Server Error'],
      ['an object without a KADAI error', { message: 'boom' }],
      ['a KADAI error without a key', { error: { messageVariables: {} } }]
    ])('should show a fallback notification for %s', (_, body) => {
      const error = failWith(body, 500);

      expect(error.status).toBe(500);
      expect(notificationService.showError).toHaveBeenCalledWith('FALLBACK', {});
    });

    it('should not notify about 404 responses', () => {
      failWith(null, 404);

      expect(notificationService.showError).not.toHaveBeenCalled();
    });

    it('should not notify about a failing runtime configuration file', () => {
      failWith(null, 500, 'environments/data-sources/environment-information.json');

      expect(notificationService.showError).not.toHaveBeenCalled();
    });

    it('should reset the loading state on errors', () => {
      failWith(null, 500);

      expect(requestInProgressService.setRequestInProgress).toHaveBeenCalledWith(false);
    });
  });
});
