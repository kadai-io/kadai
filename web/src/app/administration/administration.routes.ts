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

import { inject } from '@angular/core';
import { ActivatedRoute, NavigationEnd, Params, Router, Routes } from '@angular/router';

import { catchError, distinctUntilChanged, filter, map, startWith, tap } from 'rxjs/operators';
import { Observable, of } from 'rxjs';
import { Store } from '@ngxs/store';
import { FetchDomains, SelectDomain } from 'app/shared/store/domain-store/domain.actions';
import { DomainSelectors } from 'app/shared/store/domain-store/domain.selectors';
import { MASTER_DOMAIN } from 'app/shared/store/domain-store/domain.state';

export const WORKBASKETS_URL = '/kadai/administration/workbaskets';
export const CLASSIFICATIONS_URL = '/kadai/administration/classifications';

// the detail outlet comes and goes with the navigations, so its params are read from the route tree after each one
export function detailOutletParams(route: ActivatedRoute, router: Router): Observable<Params> {
  return router.events.pipe(
    filter((event) => event instanceof NavigationEnd),
    startWith(undefined),
    map(() => route.children.find((child) => child.outlet === 'detail')?.snapshot.params ?? {}),
    distinctUntilChanged((previous, current) => previous['id'] === current['id'])
  );
}

const domainGuard = () => {
  const store = inject(Store);

  return store.dispatch(new FetchDomains()).pipe(
    map(() => true),
    catchError(() => {
      return of(false);
    })
  );
};

export const workbasketDomainGuard = () => {
  const store = inject(Store);

  return store.dispatch(new FetchDomains()).pipe(
    tap(() => {
      if (store.selectSnapshot(DomainSelectors.isMasterDomainSelected)) {
        const domain = store.selectSnapshot(DomainSelectors.domains).find((domain) => domain !== MASTER_DOMAIN);
        if (domain !== undefined) {
          store.dispatch(new SelectDomain(domain));
        }
      }
    }),
    map(() => true),
    catchError(() => {
      return of(false);
    })
  );
};

export const routes: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./components/administration-overview/administration-overview.component').then(
        (m) => m.AdministrationOverviewComponent
      ),
    canActivate: [domainGuard],
    children: [
      {
        path: 'workbaskets',
        loadComponent: () =>
          import('./components/workbasket-overview/workbasket-overview.component').then(
            (m) => m.WorkbasketOverviewComponent
          ),
        canActivate: [workbasketDomainGuard],
        children: [
          {
            path: '',
            loadComponent: () =>
              import('./components/workbasket-overview/workbasket-overview.component').then(
                (m) => m.WorkbasketOverviewComponent
              ),
            outlet: 'master'
          },
          {
            path: ':id',
            loadComponent: () =>
              import('./components/workbasket-overview/workbasket-overview.component').then(
                (m) => m.WorkbasketOverviewComponent
              ),
            outlet: 'detail'
          },
          {
            path: '**',
            redirectTo: ''
          }
        ]
      },
      {
        path: 'classifications',
        loadComponent: () =>
          import('./components/classification-overview/classification-overview.component').then(
            (m) => m.ClassificationOverviewComponent
          ),
        canActivate: [domainGuard],
        children: [
          {
            path: '',
            loadComponent: () =>
              import('./components/classification-overview/classification-overview.component').then(
                (m) => m.ClassificationOverviewComponent
              ),
            outlet: 'master'
          },
          {
            path: ':id',
            loadComponent: () =>
              import('./components/classification-overview/classification-overview.component').then(
                (m) => m.ClassificationOverviewComponent
              ),
            outlet: 'detail'
          },
          {
            path: '**',
            redirectTo: ''
          }
        ]
      },
      {
        path: 'access-items-management',
        loadComponent: () =>
          import('./components/access-items-management/access-items-management.component').then(
            (m) => m.AccessItemsManagementComponent
          ),
        canActivate: [domainGuard],
        children: [
          {
            path: '**',
            redirectTo: ''
          }
        ]
      },
      {
        path: 'task-routing',
        canActivate: [domainGuard],
        loadChildren: () => import('@task-routing/task-routing.routes').then((taskRouting) => taskRouting.routes)
      }
    ]
  },
  {
    path: '',
    redirectTo: '',
    pathMatch: 'full'
  },
  {
    path: '**',
    redirectTo: ''
  }
];
