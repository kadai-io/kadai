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

import { Action, NgxsAfterBootstrap, State, StateContext, Store } from '@ngxs/store';
import { catchError, concatMap, filter, take, tap } from 'rxjs/operators';
import { EMPTY, Observable, of, throwError } from 'rxjs';
import { WorkbasketService } from 'app/shared/services/workbasket/workbasket.service';
import { Workbasket } from 'app/shared/models/workbasket';
import {
  CopyWorkbasket,
  CreateWorkbasket,
  DeselectWorkbasket,
  FetchAvailableDistributionTargets,
  FetchWorkbasketDistributionTargets,
  GetWorkbasketAccessItems,
  GetWorkbasketsSummary,
  MarkWorkbasketForDeletion,
  OnButtonPressed,
  RemoveDistributionTarget,
  SaveNewWorkbasket,
  SelectComponent,
  SelectWorkbasket,
  SetActiveAction,
  TransferDistributionTargets,
  UpdateWorkbasket,
  UpdateWorkbasketAccessItems,
  UpdateWorkbasketDistributionTargets
} from './workbasket.actions';
import { WorkbasketSummaryRepresentation } from 'app/shared/models/workbasket-summary-representation';
import { ACTION } from 'app/shared/models/action';
import { NotificationService } from 'app/shared/services/notifications/notification.service';
import { WorkbasketAccessItemsRepresentation } from 'app/shared/models/workbasket-access-items-representation';
import { WorkbasketDistributionTargets } from 'app/shared/models/workbasket-distribution-targets';
import { WorkbasketSummary } from 'app/shared/models/workbasket-summary';
import { WorkbasketComponent } from 'app/administration/models/workbasket-component';
import { ButtonAction } from 'app/administration/models/button-action';
import { ActivatedRoute, NavigationEnd, Router } from '@angular/router';
import { WORKBASKETS_URL } from 'app/administration/administration.routes';
import { RequestInProgressService } from 'app/shared/services/request-in-progress/request-in-progress.service';
import { WorkbasketType } from 'app/shared/models/workbasket-type';
import { KadaiDate } from 'app/shared/util/kadai.date';
import { DomainSelectors } from 'app/shared/store/domain-store/domain.selectors';
import { SelectDomain } from 'app/shared/store/domain-store/domain.actions';
import { ClearWorkbasketFilter } from 'app/shared/store/filter-store/filter.actions';
import { inject, Injectable } from '@angular/core';
import { WorkbasketQueryPagingParameter } from 'app/shared/models/workbasket-query-paging-parameter';
import { Side } from 'app/administration/models/workbasket-distribution-enums';

class InitializeStore {
  static readonly type = '[Workbasket] Initializing state';
}

@Injectable({
  providedIn: 'root'
})
@State<WorkbasketStateModel>({
  name: 'workbasket'
})
export class WorkbasketState implements NgxsAfterBootstrap {
  private workbasketService = inject(WorkbasketService);
  private router = inject(Router);
  private notificationService = inject(NotificationService);
  private store = inject(Store);
  private previousDomain?: string;
  private route = inject(ActivatedRoute);
  private requestInProgressService = inject(RequestInProgressService);

  @Action(InitializeStore)
  initializeStore(ctx: StateContext<WorkbasketStateModel>): Observable<any> {
    // read the selected tab from the route
    this.route.queryParams.pipe(take(2)).subscribe((params) => {
      let tabName: string = params.tab;
      let tab: number;

      switch (tabName) {
        case 'information':
          tab = WorkbasketComponent.INFORMATION;
          break;
        case 'access-items':
          tab = WorkbasketComponent.ACCESS_ITEMS;
          break;
        case 'distribution-targets':
          tab = WorkbasketComponent.DISTRIBUTION_TARGETS;
          break;
        default:
          tab = WorkbasketComponent.INFORMATION;
      }

      ctx.patchState({
        badgeMessage: '',
        availableDistributionTargetsPage: 0,
        distributionTargetsPage: 0,
        workbasketDistributionTargets: { distributionTargets: [], _links: {} },
        availableDistributionTargets: { workbaskets: [], _links: {} }
      });

      ctx.dispatch(new SelectComponent(tab));
    });
    return of(null);
  }

  @Action(SelectDomain)
  deselectWorkbasketOfAnotherDomain(
    ctx: StateContext<WorkbasketStateModel>,
    { domain }: SelectDomain
  ): Observable<any> {
    const domainSwitched = this.previousDomain !== undefined && this.previousDomain !== domain;
    this.previousDomain = domain;

    const workbasketDomain = ctx.getState().selectedWorkbasket?.domain;
    if (domainSwitched && workbasketDomain && workbasketDomain !== domain) {
      return ctx.dispatch(new DeselectWorkbasket());
    }
    return of(null);
  }

  // a newer request cancels an older one, so an outdated response can't overwrite the list
  @Action(GetWorkbasketsSummary, { cancelUncompleted: true })
  getWorkbasketsSummary(ctx: StateContext<WorkbasketStateModel>, action: GetWorkbasketsSummary): Observable<any> {
    ctx.patchState({
      paginatedWorkbasketsSummary: undefined
    });
    return this.workbasketService
      .getWorkBasketsSummary(action.forceRequest, action.filterParameter, action.sortParameter, action.pageParameter)
      .pipe(
        take(1),
        tap((paginatedWorkbasketsSummary) => {
          ctx.patchState({ paginatedWorkbasketsSummary });
        })
      );
  }

  @Action(SelectWorkbasket)
  selectWorkbasket(ctx: StateContext<WorkbasketStateModel>, action: SelectWorkbasket): Observable<any> {
    let selectedComponent;
    switch (ctx.getState().selectedComponent) {
      case WorkbasketComponent.INFORMATION:
        selectedComponent = 'information';
        break;
      case WorkbasketComponent.ACCESS_ITEMS:
        selectedComponent = 'access-items';
        break;
      case WorkbasketComponent.DISTRIBUTION_TARGETS:
        selectedComponent = 'distribution-targets';
        break;
    }

    const id = action.workbasketId;
    if (typeof id !== 'undefined') {
      return this.workbasketService.getWorkBasket(id).pipe(
        take(1),
        tap((selectedWorkbasket) => {
          ctx.patchState({
            selectedWorkbasket,
            action: ACTION.READ,
            badgeMessage: ''
          });

          const links = ctx.getState().selectedWorkbasket._links;
          if (links) {
            ctx.dispatch(new GetWorkbasketAccessItems(links.accessItems.href));
          }

          this.navigateInWorkbaskets(action.workbasketId, selectedComponent);

          ctx.dispatch(new ClearWorkbasketFilter('selectedDistributionTargets'));
          ctx.dispatch(new ClearWorkbasketFilter('availableDistributionTargets'));
          ctx.dispatch(new FetchWorkbasketDistributionTargets(true));
          ctx.dispatch(new FetchAvailableDistributionTargets(true));
        })
      );
    }
    return of(null);
  }

  @Action(DeselectWorkbasket)
  deselectWorkbasket(ctx: StateContext<WorkbasketStateModel>): Observable<any> {
    this.navigateInWorkbaskets(undefined, null);
    ctx.patchState({
      selectedWorkbasket: undefined,
      action: ACTION.READ
    });
    return of(null);
  }

  @Action(SetActiveAction)
  setActiveAction(ctx: StateContext<WorkbasketStateModel>, action: SetActiveAction): Observable<any> {
    ctx.patchState({ action: action.action });
    return of(null);
  }

  @Action(SelectComponent)
  selectComponent(ctx: StateContext<WorkbasketStateModel>, action: SelectComponent): Observable<any> {
    switch (action.component) {
      case WorkbasketComponent.INFORMATION:
        ctx.patchState({ selectedComponent: WorkbasketComponent.INFORMATION });
        this.updateTabInUrl('information');
        break;
      case WorkbasketComponent.ACCESS_ITEMS:
        ctx.patchState({ selectedComponent: WorkbasketComponent.ACCESS_ITEMS });
        this.updateTabInUrl('access-items');
        break;
      case WorkbasketComponent.DISTRIBUTION_TARGETS:
        ctx.patchState({ selectedComponent: WorkbasketComponent.DISTRIBUTION_TARGETS });
        this.updateTabInUrl('distribution-targets');
        break;
    }
    return of(null);
  }

  @Action(OnButtonPressed)
  doWorkbasketDetailsAction(ctx: StateContext<WorkbasketStateModel>, action: OnButtonPressed): Observable<any> {
    ctx.patchState({ button: action.button });
    return of(null);
  }

  @Action(SaveNewWorkbasket)
  saveNewWorkbasket(ctx: StateContext<WorkbasketStateModel>, action: SaveNewWorkbasket): Observable<any> {
    ctx.dispatch(new OnButtonPressed(undefined));
    return this.workbasketService.createWorkbasket(action.workbasket).pipe(
      take(1),
      tap((workbasketUpdated) => {
        this.notificationService.showSuccess('WORKBASKET_CREATE', { workbasketKey: workbasketUpdated.key });

        this.navigateInWorkbaskets(undefined, null);
      }),
      concatMap((workbasketUpdated) =>
        workbasketUpdated.workbasketId ? ctx.dispatch(new SelectWorkbasket(workbasketUpdated.workbasketId)) : EMPTY
      )
    );
  }

  @Action(CopyWorkbasket)
  copyWorkbasket(ctx: StateContext<WorkbasketStateModel>): Observable<any> {
    this.navigateInWorkbaskets('new-workbasket', null);
    ctx.dispatch(new OnButtonPressed(undefined));

    const workbasket = { ...ctx.getState().selectedWorkbasket };
    delete workbasket.workbasketId;

    ctx.patchState({
      action: ACTION.COPY,
      selectedWorkbasket: workbasket,
      badgeMessage: `Copying workbasket: ${workbasket.key}`
    });

    ctx.dispatch(new ClearWorkbasketFilter('selectedDistributionTargets'));
    ctx.dispatch(new ClearWorkbasketFilter('availableDistributionTargets'));

    return of(null);
  }

  @Action(CreateWorkbasket)
  createWorkbasket(ctx: StateContext<WorkbasketStateModel>): Observable<any> {
    return this.store.select(DomainSelectors.selectedDomain).pipe(
      filter((domain): domain is string => domain !== undefined),
      take(1),
      tap((domain) => {
        this.navigateInWorkbaskets('new-workbasket', null);

        if (ctx.getState().availableDistributionTargets.workbaskets.length === 0) {
          ctx.dispatch(new FetchAvailableDistributionTargets(true));
        }

        const emptyWorkbasket: Workbasket = {};
        emptyWorkbasket.domain = domain;
        emptyWorkbasket.type = WorkbasketType.PERSONAL;

        const date: string = KadaiDate.getDate();
        emptyWorkbasket.created = date;
        emptyWorkbasket.modified = date;
        emptyWorkbasket.owner = '';

        const accessItems: WorkbasketAccessItemsRepresentation = { accessItems: [], _links: {} };
        const distributionTargets: WorkbasketDistributionTargets = {
          _links: {},
          distributionTargets: []
        };

        ctx.patchState({
          action: ACTION.CREATE,
          selectedWorkbasket: emptyWorkbasket,
          selectedComponent: WorkbasketComponent.INFORMATION,
          badgeMessage: `Creating new workbasket`,
          workbasketAccessItems: accessItems,
          workbasketDistributionTargets: distributionTargets
        });

        ctx.dispatch(new ClearWorkbasketFilter('selectedDistributionTargets'));
        ctx.dispatch(new ClearWorkbasketFilter('availableDistributionTargets'));

        return of(null);
      })
    );
  }

  @Action(UpdateWorkbasket)
  updateWorkbasket(ctx: StateContext<WorkbasketStateModel>, action: UpdateWorkbasket): Observable<any> {
    ctx.dispatch(new OnButtonPressed(undefined));
    return this.workbasketService.updateWorkbasket(action.url, action.workbasket).pipe(
      take(1),
      tap((updatedWorkbasket) => {
        this.notificationService.showSuccess('WORKBASKET_UPDATE', { workbasketKey: updatedWorkbasket.key });

        const paginatedWorkbasketSummary = { ...ctx.getState().paginatedWorkbasketsSummary };
        paginatedWorkbasketSummary.workbaskets = updateWorkbasketSummaryRepresentation(
          paginatedWorkbasketSummary.workbaskets,
          action.workbasket
        );
        ctx.patchState({
          selectedWorkbasket: updatedWorkbasket,
          paginatedWorkbasketsSummary: paginatedWorkbasketSummary
        });
      })
    );
  }

  @Action(RemoveDistributionTarget)
  removeDistributionTarget(ctx: StateContext<WorkbasketStateModel>, action: RemoveDistributionTarget): Observable<any> {
    ctx.dispatch(new OnButtonPressed(undefined));
    return this.workbasketService.removeDistributionTarget(action.url).pipe(
      take(1),
      tap(() => {
        this.notificationService.showSuccess('WORKBASKET_DISTRIBUTION_TARGET_REMOVE', {
          workbasketKey: ctx.getState().selectedWorkbasket.key
        });
      })
    );
  }

  @Action(MarkWorkbasketForDeletion)
  deleteWorkbasket(ctx: StateContext<WorkbasketStateModel>, action: MarkWorkbasketForDeletion): Observable<any> {
    ctx.dispatch(new OnButtonPressed(undefined));
    return this.workbasketService.markWorkbasketForDeletion(action.url).pipe(
      take(1),
      tap((response) => {
        if (response.status !== 202) {
          this.notificationService.showSuccess('WORKBASKET_REMOVE', {
            workbasketKey: ctx.getState().selectedWorkbasket.key
          });

          ctx.dispatch(new DeselectWorkbasket());
        }
      })
    );
  }

  @Action(GetWorkbasketAccessItems)
  getWorkbasketAccessItems(ctx: StateContext<WorkbasketStateModel>, action: GetWorkbasketAccessItems): Observable<any> {
    return this.workbasketService.getWorkBasketAccessItems(action.url).pipe(
      take(1),
      tap((workbasketAccessItemsRepresentation) => {
        ctx.patchState({
          workbasketAccessItems: workbasketAccessItemsRepresentation
        });
      })
    );
  }

  @Action(UpdateWorkbasketAccessItems)
  updateWorkbasketAccessItems(
    ctx: StateContext<WorkbasketStateModel>,
    action: UpdateWorkbasketAccessItems
  ): Observable<any> {
    ctx.dispatch(new OnButtonPressed(undefined));
    return this.workbasketService
      .updateWorkBasketAccessItem(action.url, { accessItems: action.workbasketAccessItems })
      .pipe(
        take(1),
        tap((workbasketAccessItems) => {
          ctx.patchState({
            workbasketAccessItems
          });
          this.notificationService.showSuccess('WORKBASKET_ACCESS_ITEM_SAVE', {
            workbasketKey: ctx.getState().selectedWorkbasket.key
          });
          return of(null);
        })
      );
  }

  @Action(UpdateWorkbasketDistributionTargets)
  updateWorkbasketDistributionTargets(ctx: StateContext<WorkbasketStateModel>): Observable<any> {
    this.requestInProgressService.setRequestInProgress(true);
    const links = ctx.getState().selectedWorkbasket._links;
    if (!links) return EMPTY;
    return this.workbasketService
      .updateWorkBasketsDistributionTargets(
        links.distributionTargets.href,
        new Set(
          ctx
            .getState()
            .workbasketDistributionTargets.distributionTargets.map((w) => w.workbasketId)
            .filter((id): id is string => !!id)
        )
      )
      .pipe(
        take(1),
        tap((updatedWorkbasketsDistributionTargets) => {
          ctx.patchState({
            workbasketDistributionTargets: updatedWorkbasketsDistributionTargets
          });
        }),
        concatMap(() => {
          const workbasketId = ctx.getState().selectedWorkbasket?.workbasketId;
          if (typeof workbasketId !== 'undefined') {
            return this.workbasketService.getWorkBasket(workbasketId).pipe(
              tap((selectedWorkbasket) => {
                ctx.patchState({
                  selectedWorkbasket,
                  action: ACTION.READ
                });
                ctx.dispatch(new ClearWorkbasketFilter('selectedDistributionTargets'));
                ctx.dispatch(new ClearWorkbasketFilter('availableDistributionTargets'));
              })
            );
          }
          return of(null);
        }),
        tap(() => {
          this.requestInProgressService.setRequestInProgress(false);
          this.notificationService.showSuccess('WORKBASKET_DISTRIBUTION_TARGET_SAVE', {
            workbasketName: ctx.getState().selectedWorkbasket.name
          });
          ctx.dispatch(new FetchAvailableDistributionTargets(true));
          ctx.dispatch(new FetchWorkbasketDistributionTargets(true));
        }),
        catchError((error) => {
          this.requestInProgressService.setRequestInProgress(false);
          return throwError(() => error);
        })
      );
  }

  @Action(FetchWorkbasketDistributionTargets)
  fetchWorkbasketDistributionTargets(
    ctx: StateContext<WorkbasketStateModel>,
    action: FetchWorkbasketDistributionTargets
  ): Observable<any> {
    const { selectedWorkbasket, distributionTargetsPage, workbasketDistributionTargets } = ctx.getState();
    const { filterParameter, sortParameter, refetchAll } = action;
    const nextDistributionTargetsPage = refetchAll ? 1 : distributionTargetsPage + 1;
    if (!selectedWorkbasket._links) return EMPTY;
    return this.workbasketService
      .getWorkBasketsDistributionTargets(
        selectedWorkbasket._links.distributionTargets.href,
        filterParameter,
        sortParameter,
        new WorkbasketQueryPagingParameter(nextDistributionTargetsPage)
      )
      .pipe(
        take(1),
        tap((wbt: WorkbasketDistributionTargets) => {
          if (!refetchAll && workbasketDistributionTargets) {
            const completeArray = workbasketDistributionTargets.distributionTargets.concat(wbt.distributionTargets);
            const idArrayNoDupe = [...new Set(completeArray.map((wb) => wb.workbasketId))];
            wbt.distributionTargets = idArrayNoDupe.map((id) => completeArray.find((wb) => wb.workbasketId === id)!);
          }
          const distributionTargetSet = new Set(wbt.distributionTargets.map((wb) => wb.workbasketId));
          let availableTargets = structuredClone(ctx.getState().availableDistributionTargets);
          availableTargets.workbaskets = availableTargets.workbaskets.filter((wb) => {
            return !distributionTargetSet.has(wb.workbasketId);
          });
          ctx.patchState({
            workbasketDistributionTargets: wbt,
            availableDistributionTargets: availableTargets,
            distributionTargetsPage: nextDistributionTargetsPage
          });
        })
      );
  }

  @Action(FetchAvailableDistributionTargets)
  fetchAvailableDistributionTargets(
    ctx: StateContext<WorkbasketStateModel>,
    action: FetchAvailableDistributionTargets
  ): Observable<any> {
    const { availableDistributionTargetsPage, availableDistributionTargets } = ctx.getState();
    const { filterParameter, sortParameter, refetchAll } = action;
    const nextAvailableDistributionTargetsPage = refetchAll ? 1 : availableDistributionTargetsPage + 1;
    if (!refetchAll && nextAvailableDistributionTargetsPage > (availableDistributionTargets.page?.totalPages ?? 0)) {
      return of(null);
    }
    return this.workbasketService
      .getWorkBasketsSummary(
        true,
        filterParameter,
        sortParameter,
        new WorkbasketQueryPagingParameter(nextAvailableDistributionTargetsPage)
      )
      .pipe(
        take(1),
        tap((wbSummaryRepresentation: WorkbasketSummaryRepresentation) => {
          const distributionTargetSet = new Set(
            ctx.getState().workbasketDistributionTargets.distributionTargets.map((wb) => wb.workbasketId)
          );
          wbSummaryRepresentation.workbaskets = wbSummaryRepresentation.workbaskets.filter((wb) => {
            return !distributionTargetSet.has(wb.workbasketId);
          });
          if (!refetchAll && availableDistributionTargets) {
            wbSummaryRepresentation.workbaskets = availableDistributionTargets.workbaskets.concat(
              wbSummaryRepresentation.workbaskets
            );
          }
          ctx.patchState({
            availableDistributionTargets: wbSummaryRepresentation,
            availableDistributionTargetsPage: nextAvailableDistributionTargetsPage
          });
        })
      );
  }

  @Action(TransferDistributionTargets)
  transferDistributionTargets(ctx: StateContext<WorkbasketStateModel>, action: TransferDistributionTargets): void {
    let { availableDistributionTargets, workbasketDistributionTargets } = ctx.getState();
    const workbasketSummarySet = new Set(action.workbasketSummaries.map((wb) => wb.workbasketId));
    availableDistributionTargets = structuredClone(availableDistributionTargets);
    workbasketDistributionTargets = structuredClone(workbasketDistributionTargets);
    if (action.targetSide === Side.AVAILABLE) {
      workbasketDistributionTargets.distributionTargets = workbasketDistributionTargets.distributionTargets.filter(
        (wb) => !workbasketSummarySet.has(wb.workbasketId)
      );
      availableDistributionTargets.workbaskets = availableDistributionTargets.workbaskets.concat(
        action.workbasketSummaries
      );
    } else {
      availableDistributionTargets.workbaskets = availableDistributionTargets.workbaskets.filter(
        (wb) => !workbasketSummarySet.has(wb.workbasketId)
      );
      workbasketDistributionTargets.distributionTargets = workbasketDistributionTargets.distributionTargets.concat(
        action.workbasketSummaries
      );
    }
    ctx.patchState({
      availableDistributionTargets,
      workbasketDistributionTargets
    });
  }

  ngxsAfterBootstrap(ctx: StateContext<WorkbasketStateModel>): void {
    ctx.dispatch(new InitializeStore());
  }

  // the workbasket urls look like /kadai/administration/workbaskets/(detail:<id>)?tab=<tab>,
  // a null tab removes it from the url and the other query params like the domain stay
  private navigateInWorkbaskets(detail: string | undefined, tab: string | null | undefined): void {
    this.whenNoNavigationRuns(() => {
      // outside the workbaskets there is nothing to update
      if (!this.router.url.startsWith(WORKBASKETS_URL)) {
        return;
      }
      const commands = detail ? [WORKBASKETS_URL, { outlets: { detail: [detail] } }] : [WORKBASKETS_URL];
      this.router.navigate(commands, { queryParams: { tab }, queryParamsHandling: 'merge' });
    });
  }

  // only a tab that is already in the url is updated
  private updateTabInUrl(tab: string): void {
    this.whenNoNavigationRuns(() => {
      if (this.router.parseUrl(this.router.url).queryParams['tab'] !== undefined) {
        this.router.navigate([], { queryParams: { tab }, queryParamsHandling: 'merge' });
      }
    });
  }

  // a navigation started while another one runs would cancel it, e.g. the one writing a newly selected domain
  private whenNoNavigationRuns(navigate: () => void): void {
    if (!this.router.currentNavigation()) {
      navigate();
      return;
    }
    this.router.events
      .pipe(
        filter((event) => event instanceof NavigationEnd),
        take(1)
      )
      .subscribe(() => navigate());
  }
}

function updateWorkbasketSummaryRepresentation(
  workbasketsSummary: WorkbasketSummary[],
  selectedWorkbasket: Workbasket
) {
  return workbasketsSummary.map((w) => {
    if (w.workbasketId === selectedWorkbasket.workbasketId) {
      const workbasketSummary: WorkbasketSummary = selectedWorkbasket;
      return workbasketSummary;
    }
    return w;
  });
}

export interface WorkbasketStateModel {
  paginatedWorkbasketsSummary: WorkbasketSummaryRepresentation;
  selectedWorkbasket: Workbasket;
  action: ACTION;
  workbasketAccessItems: WorkbasketAccessItemsRepresentation;
  workbasketDistributionTargets: WorkbasketDistributionTargets;
  distributionTargetsPage: number;
  availableDistributionTargets: WorkbasketSummaryRepresentation;
  availableDistributionTargetsPage: number;
  selectedComponent: WorkbasketComponent;
  badgeMessage: string;
  button: ButtonAction | undefined;
}
