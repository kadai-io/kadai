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

import { Component, ElementRef, inject, input, OnDestroy, OnInit, signal, viewChild } from '@angular/core';
import { Observable, Subject } from 'rxjs';

import { WorkbasketSummaryRepresentation } from 'app/shared/models/workbasket-summary-representation';
import { WorkbasketSummary } from 'app/shared/models/workbasket-summary';
import { Direction, Sorting, WorkbasketQuerySortParameter } from 'app/shared/models/sorting';

import { WorkbasketService } from 'app/shared/services/workbasket/workbasket.service';
import { OrientationService } from 'app/shared/services/orientation/orientation.service';
import { ImportExportService } from 'app/administration/services/import-export.service';
import { Actions, ofActionCompleted, ofActionDispatched, Store } from '@ngxs/store';
import { delay, filter, takeUntil, tap } from 'rxjs/operators';
import {
  DeselectWorkbasket,
  GetWorkbasketsSummary,
  SelectWorkbasket
} from 'app/shared/store/workbasket-store/workbasket.actions';
import { WorkbasketSelectors } from 'app/shared/store/workbasket-store/workbasket.selectors';
import { Workbasket } from 'app/shared/models/workbasket';
import { MatListOption, MatSelectionList } from '@angular/material/list';
import { DomainSelectors } from 'app/shared/store/domain-store/domain.selectors';
import { RequestInProgressService } from 'app/shared/services/request-in-progress/request-in-progress.service';
import { WorkbasketQueryFilterParameter } from 'app/shared/models/workbasket-query-filter-parameter';
import { QueryPagingParameter } from 'app/shared/models/query-paging-parameter';
import { FilterSelectors } from 'app/shared/store/filter-store/filter.selectors';
import { WorkbasketListToolbarComponent } from 'app/administration/components/workbasket-list-toolbar/workbasket-list-toolbar.component';
import { AsyncPipe } from '@angular/common';
import { IconTypeComponent } from 'app/administration/components/type-icon/icon-type.component';
import { MatDivider } from '@angular/material/divider';
import { PaginationComponent } from 'app/shared/components/pagination/pagination.component';
import { toSignal } from '@angular/core/rxjs-interop';

@Component({
  selector: 'kadai-administration-workbasket-list',
  templateUrl: './workbasket-list.component.html',
  styleUrls: ['./workbasket-list.component.scss'],
  imports: [
    WorkbasketListToolbarComponent,
    MatSelectionList,
    MatListOption,
    IconTypeComponent,
    MatDivider,
    PaginationComponent,
    AsyncPipe
  ]
})
export class WorkbasketListComponent implements OnInit, OnDestroy {
  expanded = input(false);
  selectedId = signal<string | undefined>(undefined);
  type = 'workbaskets';
  workbasketDefaultSortBy: WorkbasketQuerySortParameter = WorkbasketQuerySortParameter.NAME;
  sort: Sorting<WorkbasketQuerySortParameter> = {
    'sort-by': this.workbasketDefaultSortBy,
    order: Direction.ASC
  };
  filterBy: WorkbasketQueryFilterParameter = {};
  pageParameter: QueryPagingParameter = {
    page: 1,
    'page-size': 9
  };
  requestInProgress = toSignal(inject(RequestInProgressService).getRequestInProgress(), { initialValue: false });
  requestInProgressLocal = signal(false);
  resetPagingSubject = new Subject<null>();
  workbasketsSummary$: Observable<WorkbasketSummary[]> = inject(Store).select(WorkbasketSelectors.workbasketsSummary);
  workbasketsSummaryRepresentation$: Observable<WorkbasketSummaryRepresentation> = inject(Store).select(
    WorkbasketSelectors.workbasketsSummaryRepresentation
  );
  selectedWorkbasket$: Observable<Workbasket> = inject(Store).select(WorkbasketSelectors.selectedWorkbasket);
  getWorkbasketListFilter$: Observable<WorkbasketQueryFilterParameter> = inject(Store).select(
    FilterSelectors.getWorkbasketListFilter
  );
  destroy$ = new Subject<void>();
  toolbarElement = viewChild<ElementRef>('wbToolbar');
  private store = inject(Store);
  private workbasketService = inject(WorkbasketService);
  private orientationService = inject(OrientationService);
  private importExportService = inject(ImportExportService);
  private requestInProgressService = inject(RequestInProgressService);
  private ngxsActions$ = inject(Actions);
  private elementRef = inject(ElementRef);

  constructor() {
    this.ngxsActions$.pipe(ofActionDispatched(GetWorkbasketsSummary), takeUntil(this.destroy$)).subscribe(() => {
      this.requestInProgressService.setRequestInProgress(true);
      this.requestInProgressLocal.set(true);
    });
    this.ngxsActions$
      .pipe(ofActionCompleted(GetWorkbasketsSummary), takeUntil(this.destroy$))
      .subscribe(({ result }) => {
        // a canceled request was replaced by a newer one that is still running
        if (result.canceled) {
          return;
        }
        this.requestInProgressService.setRequestInProgress(false);
        this.requestInProgressLocal.set(false);
      });
  }

  ngOnInit() {
    this.requestInProgressService.setRequestInProgress(true);
    this.selectedWorkbasket$.pipe(takeUntil(this.destroy$)).subscribe((selectedWorkbasket) => {
      if (typeof selectedWorkbasket !== 'undefined') {
        this.selectedId.set(selectedWorkbasket.workbasketId);
      } else {
        this.selectedId.set(undefined);
      }
    });

    this.workbasketService
      .workbasketSavedTriggered()
      .pipe(takeUntil(this.destroy$))
      .subscribe(() => {
        this.performRequest();
      });

    this.orientationService
      .getOrientation()
      .pipe(takeUntil(this.destroy$))
      .subscribe(() => {
        this.refreshWorkbasketList();
      });

    this.importExportService
      .getImportingFinished()
      .pipe(takeUntil(this.destroy$))
      .subscribe(() => {
        this.refreshWorkbasketList();
      });

    this.store
      .select(DomainSelectors.selectedDomain)
      .pipe(
        filter((domain): domain is string => domain !== undefined),
        takeUntil(this.destroy$)
      )
      .subscribe((domain) => {
        this.filterBy.domain = [domain];
        this.performRequest();
      });

    this.workbasketService
      .getWorkbasketActionToolbarExpansion()
      .pipe(
        takeUntil(this.destroy$),
        tap(() => this.requestInProgressService.setRequestInProgress(true)),
        delay(1),
        takeUntil(this.destroy$)
      )
      .subscribe(() => {
        this.refreshWorkbasketList();
      });

    this.getWorkbasketListFilter$.pipe(takeUntil(this.destroy$)).subscribe((filter) => {
      this.performFilter(filter);
    });
  }

  selectWorkbasket(id: string) {
    this.requestInProgressService.setRequestInProgress(true);
    if (this.selectedId() === id) {
      this.store
        .dispatch(new DeselectWorkbasket())
        .pipe(takeUntil(this.destroy$))
        .subscribe(() => this.requestInProgressService.setRequestInProgress(false));
    } else {
      this.store
        .dispatch(new SelectWorkbasket(id))
        .pipe(takeUntil(this.destroy$))
        .subscribe(() => this.requestInProgressService.setRequestInProgress(false));
    }
  }

  performSorting(sort: Sorting<WorkbasketQuerySortParameter>) {
    this.sort = sort;
    this.performRequest();
  }

  performFilter(filterBy: WorkbasketQueryFilterParameter) {
    const domain = this.filterBy.domain;
    this.filterBy = { ...filterBy };
    this.filterBy.domain = domain;
    this.resetPagingSubject.next(null);
  }

  changePage(page: number) {
    this.pageParameter.page = page;
    this.performRequest();
  }

  refreshWorkbasketList() {
    const listItemHeight = parseFloat(
      getComputedStyle(this.elementRef.nativeElement).getPropertyValue('--workbasket-item-height')
    );
    const cards = this.orientationService.calculateNumberItemsList(
      window.innerHeight,
      listItemHeight,
      200 + (this.toolbarElement()?.nativeElement?.offsetHeight ?? 0),
      false
    );
    // the backend rejects a 'page-size' below 1
    this.pageParameter['page-size'] = Math.max(1, cards);
    this.performRequest();
  }

  performRequest() {
    // without a domain the backend returns the workbaskets of all domains
    if (this.filterBy.domain === undefined) {
      return;
    }
    this.store
      .dispatch(new GetWorkbasketsSummary(true, this.filterBy, this.sort, this.pageParameter))
      .pipe(takeUntil(this.destroy$))
      .subscribe(() => {
        this.requestInProgressService.setRequestInProgress(false);
      });
  }

  showFullTextIfTruncated(event: MouseEvent) {
    const line = event.target as HTMLElement;
    line.title = line.scrollWidth > line.clientWidth ? (line.textContent?.trim() ?? '') : '';
  }

  ngOnDestroy() {
    this.destroy$.next();
    this.destroy$.complete();
  }
}
