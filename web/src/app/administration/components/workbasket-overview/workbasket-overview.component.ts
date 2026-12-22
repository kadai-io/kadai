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

import { Component, ElementRef, inject, OnInit, signal, viewChild } from '@angular/core';
import { Store } from '@ngxs/store';
import { Observable, Subject } from 'rxjs';
import { ActivatedRoute, Router } from '@angular/router';
import { detailOutletParams, WORKBASKETS_URL } from 'app/administration/administration.routes';
import { whenNoNavigationRuns } from 'app/shared/util/when-no-navigation-runs';
import { take, takeUntil } from 'rxjs/operators';
import { ACTION } from 'app/shared/models/action';
import { WorkbasketAndAction, WorkbasketSelectors } from 'app/shared/store/workbasket-store/workbasket.selectors';

import { CreateWorkbasket, SelectWorkbasket } from 'app/shared/store/workbasket-store/workbasket.actions';
import { Workbasket } from 'app/shared/models/workbasket';
import { WorkbasketListComponent } from 'app/administration/components/workbasket-list/workbasket-list.component';

import { MatIcon } from '@angular/material/icon';
import { WorkbasketDetailsComponent } from 'app/administration/components/workbasket-details/workbasket-details.component';
import { SvgIconComponent } from 'app/shared/components/svg-icon/svg-icon.component';

@Component({
  selector: 'kadai-administration-workbasket-overview',
  templateUrl: './workbasket-overview.component.html',
  styleUrls: ['./workbasket-overview.component.scss'],
  imports: [WorkbasketListComponent, MatIcon, WorkbasketDetailsComponent, SvgIconComponent]
})
export class WorkbasketOverviewComponent implements OnInit {
  showDetail = signal(false);
  selectedWorkbasketAndAction$: Observable<WorkbasketAndAction> = inject(Store).select(
    WorkbasketSelectors.selectedWorkbasketAndAction
  );
  selectedWorkbasket$: Observable<Workbasket> = inject(Store).select(WorkbasketSelectors.selectedWorkbasket);
  destroy$ = new Subject<void>();
  routerParams: any;
  expanded = true;
  workbasketList = viewChild<ElementRef>('workbasketList');
  toggleButton = viewChild<ElementRef>('toggleButton');
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private store = inject(Store);

  ngOnInit() {
    // restores the selection when coming back to the workbaskets, later navigations are handled by the params below
    this.route.url.pipe(take(1), takeUntil(this.destroy$)).subscribe((params) => {
      if (params[0].path !== 'workbaskets') {
        return;
      }
      const { selectedWorkbasket, action } = this.store.selectSnapshot(WorkbasketSelectors.selectedWorkbasketAndAction);
      if (selectedWorkbasket?.workbasketId !== undefined) {
        this.store.dispatch(new SelectWorkbasket(selectedWorkbasket.workbasketId));
      } else if (action === ACTION.CREATE || action === ACTION.COPY) {
        // an unsaved new or copied workbasket stays open, so the url shows it again
        whenNoNavigationRuns(this.router, () => {
          const currentAction = this.store.selectSnapshot(WorkbasketSelectors.selectedWorkbasketAndAction).action;
          const isStillOpen = currentAction === ACTION.CREATE || currentAction === ACTION.COPY;
          if (isStillOpen && this.router.url.startsWith(WORKBASKETS_URL)) {
            this.router.navigate([WORKBASKETS_URL, { outlets: { detail: ['new-workbasket'] } }], {
              queryParamsHandling: 'merge'
            });
          }
        });
      }
    });
    detailOutletParams(this.route, this.router)
      .pipe(takeUntil(this.destroy$))
      .subscribe((params) => {
        this.routerParams = params;
        if (this.routerParams.id) {
          this.showDetail.set(true);
          // the state navigates here itself after it selected, created or copied a workbasket
          const { selectedWorkbasket, action } = this.store.selectSnapshot(
            WorkbasketSelectors.selectedWorkbasketAndAction
          );
          if (this.routerParams.id === 'new-workbasket') {
            if (action !== ACTION.CREATE && action !== ACTION.COPY) {
              this.store.dispatch(new CreateWorkbasket());
            }
          } else if (selectedWorkbasket?.workbasketId !== this.routerParams.id) {
            this.store.dispatch(new SelectWorkbasket(this.routerParams.id));
          }
        }
      });
    this.selectedWorkbasketAndAction$.pipe(takeUntil(this.destroy$)).subscribe((state) => {
      this.showDetail.set(!!state.selectedWorkbasket || state.action === 1);
    });
  }

  toggleWidth() {
    if (this.workbasketList()?.nativeElement.offsetWidth === 250) {
      this.expanded = true;
      this.workbasketList()!.nativeElement.style.width = '500px';
      this.workbasketList()!.nativeElement.style.minWidth = '500px';
      this.toggleButton()!.nativeElement.style.left = '480px';
    } else {
      this.expanded = false;
      this.workbasketList()!.nativeElement.style.width = '250px';
      this.workbasketList()!.nativeElement.style.minWidth = '250px';
      this.toggleButton()!.nativeElement.style.left = '230px';
    }
  }
}
