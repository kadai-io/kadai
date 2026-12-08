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

import { inject, Injectable } from '@angular/core';
import { Location } from '@angular/common';
import { NavigationEnd, Router, UrlSerializer } from '@angular/router';
import { Action, NgxsOnInit, State, StateContext } from '@ngxs/store';
import { Observable, of } from 'rxjs';
import { filter, tap } from 'rxjs/operators';
import { DomainService } from 'app/shared/services/domain/domain.service';
import { FetchDomains, SelectDomain } from './domain.actions';

// the backend models the master domain as the empty string (SharedConstants.MASTER_DOMAIN)
export const MASTER_DOMAIN = '';

export interface DomainStateModel {
  // as offered by the backend, the master domain included
  domains: string[];
  // undefined until the domains are loaded and one of them is selected
  selectedDomain?: string;
}

@Injectable({
  providedIn: 'root'
})
@State<DomainStateModel>({
  name: 'domain',
  defaults: { domains: [], selectedDomain: undefined }
})
export class DomainState implements NgxsOnInit {
  private domainService = inject(DomainService);
  private router = inject(Router);

  // the url is only read at startup, so going back to an entry with another domain doesn't switch it
  private readonly domainFromUrl: string | undefined = this.domainInUrl(inject(Location).path(), inject(UrlSerializer));

  ngxsOnInit(ctx: StateContext<DomainStateModel>): void {
    // navigations drop the query params they don't name, so the domain is written back after each one
    this.router.events
      .pipe(filter((event) => event instanceof NavigationEnd))
      .subscribe(() => this.writeDomainToUrl(ctx.getState().selectedDomain));
  }

  @Action(FetchDomains)
  fetchDomains(ctx: StateContext<DomainStateModel>): Observable<string[]> {
    const { domains } = ctx.getState();
    if (domains.length > 0) {
      return of(domains);
    }
    return this.domainService.getDomains().pipe(
      tap((fetchedDomains) => {
        ctx.patchState({ domains: fetchedDomains });
        if (ctx.getState().selectedDomain === undefined && fetchedDomains.length > 0) {
          const domainFromUrl = this.domainFromUrl;
          const isOffered = domainFromUrl !== undefined && fetchedDomains.includes(domainFromUrl);
          ctx.dispatch(new SelectDomain(isOffered ? domainFromUrl : fetchedDomains[0]));
        }
      })
    );
  }

  @Action(SelectDomain)
  selectDomain(ctx: StateContext<DomainStateModel>, { domain }: SelectDomain): void {
    ctx.patchState({ selectedDomain: domain });
    // a navigation started now would cancel the running one, which writes the domain when it ends
    if (!this.router.currentNavigation()) {
      this.writeDomainToUrl(domain);
    }
  }

  private writeDomainToUrl(domain: string | undefined): void {
    const url = this.router.url;
    if (domain === undefined || !(url.startsWith('/kadai/administration') || url.startsWith('/kadai/monitor'))) {
      return;
    }
    if (this.router.parseUrl(url).queryParams['domain'] !== domain) {
      this.router.navigate([], { queryParams: { domain }, queryParamsHandling: 'merge', replaceUrl: true });
    }
  }

  private domainInUrl(url: string, urlSerializer: UrlSerializer): string | undefined {
    try {
      return urlSerializer.parse(url).queryParams['domain'];
    } catch {
      return undefined;
    }
  }
}
