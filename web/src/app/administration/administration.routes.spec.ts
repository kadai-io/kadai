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

import { ActivatedRoute, NavigationEnd, NavigationStart, Params, Router } from '@angular/router';
import { Subject } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { detailOutletParams, whenNoNavigationRuns } from './administration.routes';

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

describe('whenNoNavigationRuns', () => {
  it('should navigate right away when no navigation runs', () => {
    const navigate = vi.fn();
    whenNoNavigationRuns({ currentNavigation: () => null } as unknown as Router, navigate);
    expect(navigate).toHaveBeenCalled();
  });

  it('should navigate once the running navigation ended', () => {
    const events = new Subject<unknown>();
    const navigate = vi.fn();
    whenNoNavigationRuns({ currentNavigation: () => ({}), events } as unknown as Router, navigate);
    events.next(new NavigationStart(1, '/'));
    expect(navigate).not.toHaveBeenCalled();
    events.next(new NavigationEnd(1, '/', '/'));
    events.next(new NavigationEnd(2, '/', '/'));
    expect(navigate).toHaveBeenCalledTimes(1);
  });
});
