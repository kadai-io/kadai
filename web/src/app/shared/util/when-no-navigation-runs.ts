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

import { NavigationCancel, NavigationEnd, NavigationError, NavigationSkipped, Router } from '@angular/router';
import { filter, take } from 'rxjs/operators';

// a navigation started while another one runs would cancel it, so it waits until no navigation runs anymore
export function whenNoNavigationRuns(router: Router, navigate: () => void): void {
  if (!router.currentNavigation()) {
    navigate();
    return;
  }
  router.events
    .pipe(
      filter(
        (event) =>
          event instanceof NavigationEnd ||
          event instanceof NavigationCancel ||
          event instanceof NavigationError ||
          event instanceof NavigationSkipped
      ),
      take(1)
    )
    // the router still holds the navigation while it sends its last event, and a cancel can come from a newer
    // navigation that keeps running, so it checks again once the router is done
    .subscribe(() => queueMicrotask(() => whenNoNavigationRuns(router, navigate)));
}
