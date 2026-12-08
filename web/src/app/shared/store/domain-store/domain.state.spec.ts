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

import { TestBed } from '@angular/core/testing';
import { Location } from '@angular/common';
import { provideLocationMocks, SpyLocation } from '@angular/common/testing';
import { provideRouter, Router } from '@angular/router';
import { NgxsModule, Store } from '@ngxs/store';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { DomainState } from './domain.state';
import { DomainSelectors } from './domain.selectors';
import { FetchDomains, SelectDomain } from './domain.actions';
import { DomainService } from 'app/shared/services/domain/domain.service';

describe('DomainState', () => {
  let domainServiceMock: { getDomains: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    domainServiceMock = { getDomains: vi.fn().mockReturnValue(of(['DOMAIN_A', 'DOMAIN_B', ''])) };
  });

  // the state reads the url when it is created, so the path has to be set up before the store exists
  const createStoreAt = async (path: string, { navigate = true } = {}): Promise<Store> => {
    TestBed.configureTestingModule({
      imports: [NgxsModule.forRoot([DomainState])],
      providers: [
        provideRouter([{ path: '**', children: [] }]),
        provideLocationMocks(),
        {
          provide: Location,
          useFactory: () => {
            const location = new SpyLocation();
            location.setInitialPath(path);
            return location;
          }
        },
        { provide: DomainService, useValue: domainServiceMock }
      ]
    });
    const store = TestBed.inject(Store);
    if (navigate) {
      await TestBed.inject(Router).navigateByUrl(path);
    }
    return store;
  };

  const domainInUrl = (): string | undefined => {
    const router = TestBed.inject(Router);
    return router.parseUrl(router.url).queryParams['domain'];
  };

  describe('FetchDomains', () => {
    it('should store the domains from the backend', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.domains)).toEqual(['DOMAIN_A', 'DOMAIN_B', '']);
    });

    it('should not request the domains again when they are already loaded', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new FetchDomains());
      store.dispatch(new FetchDomains());
      expect(domainServiceMock.getDomains).toHaveBeenCalledTimes(1);
    });

    it('should select the first domain when the url has no domain, e.g. right after login', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_A');
      await vi.waitFor(() => expect(domainInUrl()).toBe('DOMAIN_A'));
    });

    it('should select the domain the url asks for', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets?domain=DOMAIN_B');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_B');
    });

    it('should select the master domain the url asks for on classifications', async () => {
      const store = await createStoreAt('/kadai/administration/classifications?domain=');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('');
    });

    it('should keep the master domain the url asks for on workbaskets', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets?domain=');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('');
    });

    it('should keep the master domain the url asks for on monitor', async () => {
      const store = await createStoreAt('/kadai/monitor?domain=');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('');
    });

    it('should select the first domain when the url asks for one that is not offered', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets?domain=WRONG_DOMAIN');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_A');
      await vi.waitFor(() => expect(domainInUrl()).toBe('DOMAIN_A'));
    });

    it('should select the first domain when the url cannot be parsed', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets/(detail:WBI:00', { navigate: false });
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_A');
    });

    it('should not select a domain when the backend offers none', async () => {
      domainServiceMock.getDomains.mockReturnValue(of([]));
      const store = await createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBeUndefined();
    });

    it('should keep an already selected domain', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new SelectDomain('DOMAIN_B'));
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_B');
    });
  });

  describe('SelectDomain', () => {
    it('should store the selected domain', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new SelectDomain('DOMAIN_B'));
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_B');
    });

    it('should write the selected domain to the url', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new SelectDomain('DOMAIN_B'));
      await vi.waitFor(() => expect(domainInUrl()).toBe('DOMAIN_B'));
    });

    it('should write the master domain to the url as an empty string', async () => {
      const store = await createStoreAt('/kadai/administration/classifications');
      store.dispatch(new SelectDomain(''));
      await vi.waitFor(() => expect(domainInUrl()).toBe(''));
    });

    it('should keep the other query params when writing the domain to the url', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets?tab=information');
      store.dispatch(new SelectDomain('DOMAIN_B'));
      await vi.waitFor(() => expect(domainInUrl()).toBe('DOMAIN_B'));
      const router = TestBed.inject(Router);
      expect(router.parseUrl(router.url).queryParams['tab']).toBe('information');
    });

    it('should not start a navigation while another one is running', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets');
      const router = TestBed.inject(Router);
      vi.spyOn(router, 'currentNavigation').mockReturnValue({} as ReturnType<Router['currentNavigation']>);
      const navigateSpy = vi.spyOn(router, 'navigate');
      store.dispatch(new SelectDomain('DOMAIN_B'));
      expect(navigateSpy).not.toHaveBeenCalled();
    });
  });

  describe('url synchronisation', () => {
    it('should write the selected domain back after a navigation drops it', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new SelectDomain('DOMAIN_B'));
      await vi.waitFor(() => expect(domainInUrl()).toBe('DOMAIN_B'));

      await TestBed.inject(Router).navigateByUrl('/kadai/administration/classifications?tab=information');

      await vi.waitFor(() => expect(domainInUrl()).toBe('DOMAIN_B'));
      const router = TestBed.inject(Router);
      expect(router.parseUrl(router.url).queryParams['tab']).toBe('information');
    });

    it('should not write the domain to the url outside administration and monitor', async () => {
      const store = await createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new SelectDomain('DOMAIN_B'));
      await vi.waitFor(() => expect(domainInUrl()).toBe('DOMAIN_B'));

      await TestBed.inject(Router).navigateByUrl('/kadai/workplace/tasks');

      expect(domainInUrl()).toBeUndefined();
    });
  });

  describe('DomainSelectors.isMasterDomainSelected', () => {
    it('should be true when the master domain is selected', async () => {
      const store = await createStoreAt('/kadai/administration/classifications');
      store.dispatch(new SelectDomain(''));
      expect(store.selectSnapshot(DomainSelectors.isMasterDomainSelected)).toBe(true);
    });

    it('should be false when a regular domain is selected', async () => {
      const store = await createStoreAt('/kadai/administration/classifications');
      store.dispatch(new SelectDomain('DOMAIN_A'));
      expect(store.selectSnapshot(DomainSelectors.isMasterDomainSelected)).toBe(false);
    });

    it('should be false before any domain is selected', async () => {
      const store = await createStoreAt('/kadai/administration/classifications');
      expect(store.selectSnapshot(DomainSelectors.isMasterDomainSelected)).toBe(false);
    });
  });
});
