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
import { NavigationSkipped, NavigationSkippedCode, NavigationStart, provideRouter, Router } from '@angular/router';
import { Subject } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { whenNoNavigationRuns } from './when-no-navigation-runs';

describe('whenNoNavigationRuns', () => {
  let guardResult: Subject<boolean>;
  let router: Router;

  beforeEach(() => {
    guardResult = new Subject<boolean>();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'guarded', canActivate: [() => guardResult], children: [] },
          { path: '**', children: [] }
        ])
      ]
    });
    router = TestBed.inject(Router);
  });

  it('should navigate right away when no navigation runs', () => {
    const navigate = vi.fn();
    whenNoNavigationRuns(router, navigate);
    expect(navigate).toHaveBeenCalled();
  });

  it('should navigate once the running navigation ended', async () => {
    const navigation = router.navigateByUrl('/guarded');
    const navigate = vi.fn();
    whenNoNavigationRuns(router, navigate);
    expect(navigate).not.toHaveBeenCalled();

    await vi.waitFor(() => expect(guardResult.observed).toBe(true));
    guardResult.next(true);
    await navigation;

    await vi.waitFor(() => expect(navigate).toHaveBeenCalledTimes(1));
    expect(router.url).toBe('/guarded');
  });

  it('should navigate once a guard canceled the running navigation', async () => {
    const navigation = router.navigateByUrl('/guarded');
    const navigate = vi.fn();
    whenNoNavigationRuns(router, navigate);

    await vi.waitFor(() => expect(guardResult.observed).toBe(true));
    guardResult.next(false);
    await navigation;

    await vi.waitFor(() => expect(navigate).toHaveBeenCalledTimes(1));
  });

  it('should navigate once the running navigation failed', async () => {
    const navigation = router.navigateByUrl('/guarded').catch(() => false);
    const navigate = vi.fn();
    whenNoNavigationRuns(router, navigate);

    await vi.waitFor(() => expect(guardResult.observed).toBe(true));
    guardResult.error(new Error('guard failed'));
    await navigation;

    await vi.waitFor(() => expect(navigate).toHaveBeenCalledTimes(1));
  });

  it('should wait for a newer navigation that replaced the running one', async () => {
    router.navigateByUrl('/guarded');
    const navigate = vi.fn();
    whenNoNavigationRuns(router, navigate);

    const newerNavigation = router.navigateByUrl('/other');
    await Promise.resolve();
    expect(navigate).not.toHaveBeenCalled();

    expect(await newerNavigation).toBe(true);
    await vi.waitFor(() => expect(navigate).toHaveBeenCalledTimes(1));
    expect(router.url).toBe('/other');
  });

  it('should navigate once the running navigation was skipped', async () => {
    const events = new Subject<unknown>();
    let currentNavigation: object | null = {};
    const navigate = vi.fn();
    whenNoNavigationRuns({ currentNavigation: () => currentNavigation, events } as unknown as Router, navigate);
    events.next(new NavigationStart(1, '/'));
    expect(navigate).not.toHaveBeenCalled();

    currentNavigation = null;
    events.next(new NavigationSkipped(1, '/', '', NavigationSkippedCode.IgnoredSameUrlNavigation));

    await vi.waitFor(() => expect(navigate).toHaveBeenCalledTimes(1));
  });
});
