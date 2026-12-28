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
import { ActivatedRoute, NavigationEnd, NavigationStart, Params, provideRouter, Router } from '@angular/router';
import { NgxsModule, Store } from '@ngxs/store';
import { firstValueFrom, of, Subject, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { detailOutletParams, workbasketDomainGuard } from './administration.routes';
import { DomainService } from 'app/shared/services/domain/domain.service';
import { DomainState } from 'app/shared/store/domain-store/domain.state';
import { DomainSelectors } from 'app/shared/store/domain-store/domain.selectors';
import { SelectDomain } from 'app/shared/store/domain-store/domain.actions';

describe('detailOutletParams', () => {
  const setUp = () => {
    const events = new Subject<unknown>();
    const route = { children: [] as unknown[] };
    const emitted: Params[] = [];
    detailOutletParams(route as unknown as ActivatedRoute, { events } as unknown as Router).subscribe((params) =>
      emitted.push(params)
    );
    const navigateTo = (id?: string) => {
      route.children = id
        ? [
            { outlet: 'master', snapshot: { params: {} } },
            { outlet: 'detail', snapshot: { params: { id } } }
          ]
        : [];
      events.next(new NavigationEnd(1, '/', '/'));
    };
    return { events, emitted, navigateTo };
  };

  it('should emit the params of the detail outlet right away', () => {
    const { emitted } = setUp();
    expect(emitted).toEqual([{}]);
  });

  it('should follow a detail outlet that a later navigation adds, changes and removes', () => {
    const { emitted, navigateTo } = setUp();
    navigateTo('ID01');
    navigateTo('ID02');
    navigateTo(undefined);
    expect(emitted).toEqual([{}, { id: 'ID01' }, { id: 'ID02' }, {}]);
  });

  it('should not emit again when a navigation keeps the id', () => {
    const { emitted, navigateTo } = setUp();
    navigateTo('ID01');
    navigateTo('ID01');
    expect(emitted).toEqual([{}, { id: 'ID01' }]);
  });

  it('should ignore other router events', () => {
    const { events, emitted } = setUp();
    events.next(new NavigationStart(1, '/'));
    expect(emitted).toEqual([{}]);
  });
});

describe('workbasketDomainGuard', () => {
  it('should switch from the master domain to the first other domain', async () => {
    TestBed.configureTestingModule({
      imports: [NgxsModule.forRoot([DomainState])],
      providers: [
        provideRouter([]),
        { provide: DomainService, useValue: { getDomains: vi.fn().mockReturnValue(of(['', 'DOMAIN_A', 'DOMAIN_B'])) } }
      ]
    });
    const store = TestBed.inject(Store);
    store.dispatch(new SelectDomain(''));

    const result = await firstValueFrom(TestBed.runInInjectionContext(() => workbasketDomainGuard()));

    expect(result).toBe(true);
    expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_A');
  });

  it('should keep a domain other than the master domain', async () => {
    TestBed.configureTestingModule({
      imports: [NgxsModule.forRoot([DomainState])],
      providers: [
        provideRouter([]),
        { provide: DomainService, useValue: { getDomains: vi.fn().mockReturnValue(of(['', 'DOMAIN_A', 'DOMAIN_B'])) } }
      ]
    });
    const store = TestBed.inject(Store);
    store.dispatch(new SelectDomain('DOMAIN_B'));

    await firstValueFrom(TestBed.runInInjectionContext(() => workbasketDomainGuard()));

    expect(store.selectSnapshot(DomainSelectors.selectedDomain)).toBe('DOMAIN_B');
  });

  it('should not activate the workbaskets when the domains cannot be loaded', async () => {
    TestBed.configureTestingModule({
      imports: [NgxsModule.forRoot([DomainState])],
      providers: [
        provideRouter([]),
        {
          provide: DomainService,
          useValue: { getDomains: vi.fn().mockReturnValue(throwError(() => new Error('backend down'))) }
        }
      ]
    });

    const result = await firstValueFrom(TestBed.runInInjectionContext(() => workbasketDomainGuard()));

    expect(result).toBe(false);
  });
});
