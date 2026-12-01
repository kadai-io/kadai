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
import { provideRouter, UrlSerializer } from '@angular/router';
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
  const createStoreAt = (path: string): Store => {
    TestBed.configureTestingModule({
      imports: [NgxsModule.forRoot([DomainState])],
      providers: [
        provideRouter([]),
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
    return TestBed.inject(Store);
  };

  const domainInUrl = (): string | undefined =>
    TestBed.inject(UrlSerializer).parse(TestBed.inject(Location).path()).queryParams['domain'];

  describe('FetchDomains', () => {
    it('should store the domains from the backend', () => {
      const store = createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.domains)).toEqual(['DOMAIN_A', 'DOMAIN_B', '']);
    });

    it('should not request the domains again when they are already loaded', () => {
      const store = createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new FetchDomains());
      store.dispatch(new FetchDomains());
      expect(domainServiceMock.getDomains).toHaveBeenCalledTimes(1);
    });

    it('should select the first domain when the url has no domain, e.g. right after login', () => {
      const store = createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_A');
      expect(domainInUrl()).toBe('DOMAIN_A');
    });

    it('should select the domain the url asks for', () => {
      const store = createStoreAt('/kadai/administration/workbaskets?domain=DOMAIN_B');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_B');
    });

    it('should select the master domain the url asks for on classifications', () => {
      const store = createStoreAt('/kadai/administration/classifications?domain=');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('');
    });

    it('should keep the master domain the url asks for on workbaskets', () => {
      const store = createStoreAt('/kadai/administration/workbaskets?domain=');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('');
    });

    it('should keep the master domain the url asks for on monitor', () => {
      const store = createStoreAt('/kadai/monitor?domain=');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('');
    });

    it('should select the first domain when the url asks for one that is not offered', () => {
      const store = createStoreAt('/kadai/administration/workbaskets?domain=WRONG_DOMAIN');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_A');
      expect(domainInUrl()).toBe('DOMAIN_A');
    });

    it('should select the first domain when the url cannot be parsed', () => {
      const store = createStoreAt('/kadai/administration/workbaskets/(detail:WBI:00');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_A');
    });

    it('should not select a domain when the backend offers none', () => {
      domainServiceMock.getDomains.mockReturnValue(of([]));
      const store = createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBeUndefined();
    });

    it('should keep an already selected domain', () => {
      const store = createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new SelectDomain('DOMAIN_B'));
      store.dispatch(new FetchDomains());
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_B');
    });
  });

  describe('SelectDomain', () => {
    it('should store the selected domain', () => {
      const store = createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new SelectDomain('DOMAIN_B'));
      expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_B');
    });

    it('should write the selected domain to the url', () => {
      const store = createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new SelectDomain('DOMAIN_B'));
      expect(domainInUrl()).toBe('DOMAIN_B');
    });

    it('should write the master domain to the url as an empty string', () => {
      const store = createStoreAt('/kadai/administration/classifications');
      store.dispatch(new SelectDomain(''));
      expect(domainInUrl()).toBe('');
    });

    it('should keep the history state when writing the domain to the url', () => {
      const store = createStoreAt('/kadai/administration/workbaskets');
      TestBed.inject(Location).go('/kadai/administration/workbaskets', '', { navigationId: 1 });
      store.dispatch(new SelectDomain('DOMAIN_B'));
      expect(TestBed.inject(Location).getState()).toEqual({ navigationId: 1 });
    });
  });

  describe('url synchronisation', () => {
    it('should restore the selected domain after the url is rewritten', () => {
      const store = createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new SelectDomain('DOMAIN_B'));

      TestBed.inject(Location).go('/kadai/administration/workbaskets/(detail:WBI:1)?tab=information');

      const queryParams = TestBed.inject(UrlSerializer).parse(TestBed.inject(Location).path()).queryParams;
      expect(queryParams['domain']).toBe('DOMAIN_B');
      expect(queryParams['tab']).toBe('information');
    });

    it('should not write the domain to the url outside administration and monitor', () => {
      const store = createStoreAt('/kadai/administration/workbaskets');
      store.dispatch(new SelectDomain('DOMAIN_B'));

      TestBed.inject(Location).go('/kadai/workplace/tasks');

      expect(domainInUrl()).toBeUndefined();
    });
  });

  describe('DomainSelectors.isMasterDomainSelected', () => {
    it('should be true when the master domain is selected', () => {
      const store = createStoreAt('/kadai/administration/classifications');
      store.dispatch(new SelectDomain(''));
      expect(store.selectSnapshot(DomainSelectors.isMasterDomainSelected)).toBe(true);
    });

    it('should be false when a regular domain is selected', () => {
      const store = createStoreAt('/kadai/administration/classifications');
      store.dispatch(new SelectDomain('DOMAIN_A'));
      expect(store.selectSnapshot(DomainSelectors.isMasterDomainSelected)).toBe(false);
    });

    it('should be false before any domain is selected', () => {
      const store = createStoreAt('/kadai/administration/classifications');
      expect(store.selectSnapshot(DomainSelectors.isMasterDomainSelected)).toBe(false);
    });
  });
});
