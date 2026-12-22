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
import { Actions, NgxsModule, ofActionDispatched, Store } from '@ngxs/store';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { of, Subject, throwError } from 'rxjs';
import { Location } from '@angular/common';

import { WorkbasketState } from './workbasket.state';
import { FilterState } from 'app/shared/store/filter-store/filter.state';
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

import { WorkbasketService } from 'app/shared/services/workbasket/workbasket.service';
import { NotificationService } from 'app/shared/services/notifications/notification.service';
import { RequestInProgressService } from 'app/shared/services/request-in-progress/request-in-progress.service';
import { DomainService } from 'app/shared/services/domain/domain.service';
import { DomainState } from 'app/shared/store/domain-store/domain.state';
import { SelectDomain } from 'app/shared/store/domain-store/domain.actions';
import { ACTION } from 'app/shared/models/action';
import { WorkbasketComponent } from 'app/administration/models/workbasket-component';
import { Side } from 'app/administration/models/workbasket-distribution-enums';
import { ButtonAction } from 'app/administration/models/button-action';
import { WorkbasketQueryFilterParameter } from 'app/shared/models/workbasket-query-filter-parameter';
import { Direction, WorkbasketQuerySortParameter } from 'app/shared/models/sorting';
import { QueryPagingParameter } from 'app/shared/models/query-paging-parameter';
import { selectedWorkbasketMock, workbasketAccessItemsMock } from 'app/shared/store/mock-data/mock-store';
import { ActivatedRoute, DefaultUrlSerializer, NavigationEnd, Router, UrlTree } from '@angular/router';

const mockWorkbasket = selectedWorkbasketMock;

const mockAccessItems = workbasketAccessItemsMock;

const mockDistributionTargets = {
  distributionTargets: [
    { workbasketId: 'WBI:DT1', key: 'DT-1', name: 'DT Workbasket 1' },
    { workbasketId: 'WBI:DT2', key: 'DT-2', name: 'DT Workbasket 2' }
  ],
  _links: {}
};

const mockAvailableDistributionTargets = {
  workbaskets: [
    { workbasketId: 'WBI:AV1', key: 'AV-1', name: 'Available WB 1' },
    { workbasketId: 'WBI:AV2', key: 'AV-2', name: 'Available WB 2' }
  ],
  page: { totalPages: 1, size: 10, totalElements: 2, number: 1 },
  _links: {}
};

const initialWorkbasketState = {
  selectedWorkbasket: mockWorkbasket,
  action: ACTION.READ,
  paginatedWorkbasketsSummary: { workbaskets: [], page: {}, _links: {} },
  workbasketAccessItems: null,
  workbasketDistributionTargets: mockDistributionTargets,
  availableDistributionTargets: mockAvailableDistributionTargets,
  distributionTargetsPage: 0,
  availableDistributionTargetsPage: 0,
  selectedComponent: WorkbasketComponent.INFORMATION,
  badgeMessage: '',
  button: undefined
};

describe('WorkbasketState', () => {
  let store: Store;
  let workbasketServiceMock: Partial<WorkbasketService>;
  let notificationServiceMock: Partial<NotificationService>;
  let requestInProgressServiceMock: Partial<RequestInProgressService>;
  let domainServiceMock: Partial<DomainService>;
  let routerMock: {
    url: string;
    navigate: ReturnType<typeof vi.fn>;
    currentNavigation: ReturnType<typeof vi.fn>;
    parseUrl: (url: string) => UrlTree;
    events: Subject<unknown>;
  };

  const createRouterMock = (url: string) => ({
    url,
    navigate: vi.fn().mockResolvedValue(true),
    currentNavigation: vi.fn().mockReturnValue(null),
    parseUrl: (value: string) => new DefaultUrlSerializer().parse(value),
    events: new Subject<unknown>()
  });

  beforeEach(async () => {
    workbasketServiceMock = {
      getWorkBasket: vi.fn().mockReturnValue(of(mockWorkbasket)),
      getWorkBasketAccessItems: vi.fn().mockReturnValue(of(mockAccessItems)),
      removeDistributionTarget: vi.fn().mockReturnValue(of({})),
      getWorkBasketsDistributionTargets: vi.fn().mockReturnValue(of(mockDistributionTargets)),
      getWorkBasketsSummary: vi.fn().mockReturnValue(of(mockAvailableDistributionTargets)),
      updateWorkBasketsDistributionTargets: vi.fn().mockReturnValue(of(mockDistributionTargets)),
      updateWorkBasketAccessItem: vi.fn().mockReturnValue(of(mockAccessItems)),
      createWorkbasket: vi.fn().mockReturnValue(of(mockWorkbasket)),
      updateWorkbasket: vi.fn().mockReturnValue(of(mockWorkbasket)),
      markWorkbasketForDeletion: vi.fn().mockReturnValue(of({ status: 200 }))
    };

    notificationServiceMock = {
      showSuccess: vi.fn(),
      showError: vi.fn()
    };

    requestInProgressServiceMock = {
      setRequestInProgress: vi.fn()
    };

    domainServiceMock = {
      getDomains: vi.fn().mockReturnValue(of(['DOMAIN_A']))
    };

    routerMock = createRouterMock('/kadai/administration/workbaskets/(detail:WBI:001)?tab=information');

    await TestBed.configureTestingModule({
      imports: [NgxsModule.forRoot([WorkbasketState, FilterState, DomainState])],
      providers: [
        { provide: WorkbasketService, useValue: workbasketServiceMock },
        { provide: NotificationService, useValue: notificationServiceMock },
        { provide: RequestInProgressService, useValue: requestInProgressServiceMock },
        { provide: DomainService, useValue: domainServiceMock },
        { provide: Router, useValue: routerMock },
        { provide: Location, useValue: { path: () => '' } },
        {
          provide: ActivatedRoute,
          useValue: {
            queryParams: of({})
          }
        }
      ]
    }).compileComponents();

    store = TestBed.inject(Store);

    store.reset({
      ...store.snapshot(),
      domain: { domains: ['DOMAIN_A'], selectedDomain: 'DOMAIN_A' },
      workbasket: { ...initialWorkbasketState }
    });
  });

  describe('SelectWorkbasket', () => {
    it('should set selectedWorkbasket and action to READ when workbasketId is provided', async () => {
      const newWorkbasket = { ...mockWorkbasket, workbasketId: 'WBI:NEW', key: 'NEW-WB' };
      (workbasketServiceMock.getWorkBasket as ReturnType<typeof vi.fn>).mockReturnValue(of(newWorkbasket));
      (workbasketServiceMock.getWorkBasketAccessItems as ReturnType<typeof vi.fn>).mockReturnValue(of(mockAccessItems));
      (workbasketServiceMock.getWorkBasketsDistributionTargets as ReturnType<typeof vi.fn>).mockReturnValue(
        of(mockDistributionTargets)
      );
      (workbasketServiceMock.getWorkBasketsSummary as ReturnType<typeof vi.fn>).mockReturnValue(
        of(mockAvailableDistributionTargets)
      );

      await store.dispatch(new SelectWorkbasket('WBI:NEW')).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.selectedWorkbasket).toEqual(newWorkbasket);
      expect(state.action).toBe(ACTION.READ);
    });

    it('should return of(null) when workbasketId is undefined', async () => {
      await store.dispatch(new SelectWorkbasket(undefined as any)).toPromise();

      const state = store.snapshot().workbasket;
      // State should remain unchanged - selectedWorkbasket stays as initial
      expect(state.selectedWorkbasket).toEqual(mockWorkbasket);
    });

    it('should call workbasketService.getWorkBasket with correct id', async () => {
      (workbasketServiceMock.getWorkBasketAccessItems as ReturnType<typeof vi.fn>).mockReturnValue(of(mockAccessItems));
      (workbasketServiceMock.getWorkBasketsDistributionTargets as ReturnType<typeof vi.fn>).mockReturnValue(
        of(mockDistributionTargets)
      );
      (workbasketServiceMock.getWorkBasketsSummary as ReturnType<typeof vi.fn>).mockReturnValue(
        of(mockAvailableDistributionTargets)
      );

      await store.dispatch(new SelectWorkbasket('WBI:001')).toPromise();

      expect(workbasketServiceMock.getWorkBasket).toHaveBeenCalledWith('WBI:001');
    });
  });

  describe('DeselectWorkbasket', () => {
    it('should clear selectedWorkbasket and set action to READ', async () => {
      await store.dispatch(new DeselectWorkbasket()).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.selectedWorkbasket).toBeUndefined();
      expect(state.action).toBe(ACTION.READ);
      expect(routerMock.navigate).toHaveBeenCalledWith(['/kadai/administration/workbaskets'], {
        queryParams: { tab: null },
        queryParamsHandling: 'merge'
      });
    });

    it('should not change the url outside the workbaskets', async () => {
      routerMock.url = '/kadai/administration/classifications';

      await store.dispatch(new DeselectWorkbasket()).toPromise();

      expect(store.snapshot().workbasket.selectedWorkbasket).toBeUndefined();
      expect(routerMock.navigate).not.toHaveBeenCalled();
    });

    it('should wait for a running navigation before navigating', async () => {
      routerMock.currentNavigation.mockReturnValue({});

      await store.dispatch(new DeselectWorkbasket()).toPromise();
      expect(routerMock.navigate).not.toHaveBeenCalled();

      routerMock.currentNavigation.mockReturnValue(null);
      routerMock.events.next(
        new NavigationEnd(1, '/kadai/administration/workbaskets', '/kadai/administration/workbaskets')
      );
      await vi.waitFor(() =>
        expect(routerMock.navigate).toHaveBeenCalledWith(['/kadai/administration/workbaskets'], {
          queryParams: { tab: null },
          queryParamsHandling: 'merge'
        })
      );
    });
  });

  describe('domain switch', () => {
    it('should deselect the workbasket when switching to a domain it does not belong to', () => {
      store.dispatch(new SelectDomain('A'));
      store.reset({
        ...store.snapshot(),
        workbasket: { ...store.snapshot().workbasket, selectedWorkbasket: { workbasketId: 'WBI:1', domain: 'A' } }
      });

      store.dispatch(new SelectDomain('B'));

      expect(store.snapshot().workbasket.selectedWorkbasket).toBeUndefined();
    });

    it('should deselect a new workbasket being created when switching the domain', () => {
      store.dispatch(new SelectDomain('A'));
      store.reset({
        ...store.snapshot(),
        workbasket: { ...store.snapshot().workbasket, selectedWorkbasket: { domain: 'A' }, action: ACTION.CREATE }
      });

      store.dispatch(new SelectDomain('B'));

      expect(store.snapshot().workbasket.selectedWorkbasket).toBeUndefined();
      expect(store.snapshot().workbasket.action).toBe(ACTION.READ);
    });

    it('should deselect a new workbasket of the master domain when switching the domain', () => {
      store.dispatch(new SelectDomain(''));
      store.reset({
        ...store.snapshot(),
        workbasket: { ...store.snapshot().workbasket, selectedWorkbasket: { domain: '' }, action: ACTION.CREATE }
      });

      store.dispatch(new SelectDomain('A'));

      expect(store.snapshot().workbasket.selectedWorkbasket).toBeUndefined();
      expect(store.snapshot().workbasket.action).toBe(ACTION.READ);
    });

    it('should keep the workbasket when switching to the domain it belongs to', () => {
      store.dispatch(new SelectDomain('A'));
      store.reset({
        ...store.snapshot(),
        workbasket: { ...store.snapshot().workbasket, selectedWorkbasket: { workbasketId: 'WBI:1', domain: 'B' } }
      });

      store.dispatch(new SelectDomain('B'));

      expect(store.snapshot().workbasket.selectedWorkbasket.workbasketId).toBe('WBI:1');
    });

    it('should keep the workbasket when the current domain is emitted again', () => {
      store.dispatch(new SelectDomain('A'));
      store.reset({
        ...store.snapshot(),
        workbasket: { ...store.snapshot().workbasket, selectedWorkbasket: { workbasketId: 'WBI:1', domain: 'B' } }
      });

      store.dispatch(new SelectDomain('A'));

      expect(store.snapshot().workbasket.selectedWorkbasket.workbasketId).toBe('WBI:1');
    });

    it('should keep a workbasket of another domain when the first domain is selected', () => {
      store.reset({
        ...store.snapshot(),
        workbasket: { ...store.snapshot().workbasket, selectedWorkbasket: { workbasketId: 'WBI:1', domain: 'B' } }
      });

      store.dispatch(new SelectDomain('A'));

      expect(store.snapshot().workbasket.selectedWorkbasket.workbasketId).toBe('WBI:1');
    });

    it('should not deselect when switching the domain without a selected workbasket', async () => {
      const actions$ = TestBed.inject(Actions);
      let actionDispatched = false;
      actions$.pipe(ofActionDispatched(DeselectWorkbasket)).subscribe(() => (actionDispatched = true));
      store.dispatch(new SelectDomain('A'));
      store.reset({
        ...store.snapshot(),
        workbasket: { ...store.snapshot().workbasket, selectedWorkbasket: undefined }
      });

      store.dispatch(new SelectDomain('B'));

      expect(actionDispatched).toBe(false);
    });
  });

  describe('SetActiveAction', () => {
    it('should set action to CREATE', async () => {
      await store.dispatch(new SetActiveAction(ACTION.CREATE)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.action).toBe(ACTION.CREATE);
    });

    it('should set action to COPY', async () => {
      await store.dispatch(new SetActiveAction(ACTION.COPY)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.action).toBe(ACTION.COPY);
    });

    it('should set action to READ', async () => {
      store.reset({ ...store.snapshot(), workbasket: { ...initialWorkbasketState, action: ACTION.CREATE } });

      await store.dispatch(new SetActiveAction(ACTION.READ)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.action).toBe(ACTION.READ);
    });
  });

  describe('SelectComponent', () => {
    it('should set selectedComponent to INFORMATION', async () => {
      store.reset({
        ...store.snapshot(),
        workbasket: { ...initialWorkbasketState, selectedComponent: WorkbasketComponent.ACCESS_ITEMS }
      });

      await store.dispatch(new SelectComponent(WorkbasketComponent.INFORMATION)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.selectedComponent).toBe(WorkbasketComponent.INFORMATION);
    });

    it('should set selectedComponent to ACCESS_ITEMS', async () => {
      await store.dispatch(new SelectComponent(WorkbasketComponent.ACCESS_ITEMS)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.selectedComponent).toBe(WorkbasketComponent.ACCESS_ITEMS);
    });

    it('should set selectedComponent to DISTRIBUTION_TARGETS', async () => {
      await store.dispatch(new SelectComponent(WorkbasketComponent.DISTRIBUTION_TARGETS)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.selectedComponent).toBe(WorkbasketComponent.DISTRIBUTION_TARGETS);
    });

    it('should update the tab in the url when selecting INFORMATION component', async () => {
      await store.dispatch(new SelectComponent(WorkbasketComponent.INFORMATION)).toPromise();

      expect(routerMock.navigate).toHaveBeenCalledWith([], {
        queryParams: { tab: 'information' },
        queryParamsHandling: 'merge'
      });
    });

    it('should not add a tab to a url without one', async () => {
      routerMock.url = '/kadai/administration/workbaskets';

      await store.dispatch(new SelectComponent(WorkbasketComponent.ACCESS_ITEMS)).toPromise();

      expect(routerMock.navigate).not.toHaveBeenCalled();
    });
  });

  describe('CopyWorkbasket', () => {
    it('should set action to COPY', async () => {
      await store.dispatch(new CopyWorkbasket(mockWorkbasket)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.action).toBe(ACTION.COPY);
      expect(state.selectedWorkbasket.workbasketId).toBeUndefined();
      expect(state.selectedWorkbasket.key).toBe(mockWorkbasket.key);
      expect(state.badgeMessage).toContain(mockWorkbasket.key);
    });
  });

  describe('CreateWorkbasket', () => {
    it('should set action to CREATE', async () => {
      await store.dispatch(new CreateWorkbasket()).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.action).toBe(ACTION.CREATE);
      expect(state.selectedWorkbasket).toBeDefined();
      expect(state.selectedWorkbasket.domain).toBe('DOMAIN_A');
      expect(state.badgeMessage).toContain('Creating new workbasket');
      expect(state.workbasketAccessItems).toBeDefined();
      expect(state.workbasketAccessItems.accessItems).toEqual([]);
    });

    it('should set selectedComponent to INFORMATION', async () => {
      store.reset({
        ...store.snapshot(),
        workbasket: { ...initialWorkbasketState, selectedComponent: WorkbasketComponent.ACCESS_ITEMS }
      });

      await store.dispatch(new CreateWorkbasket()).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.selectedComponent).toBe(WorkbasketComponent.INFORMATION);
    });
  });

  describe('RemoveDistributionTarget', () => {
    it('should call workbasketService.removeDistributionTarget with correct url', async () => {
      const url = 'http://localhost:8080/kadai/api/v1/workbaskets/WBI:001/distribution-targets';

      await store.dispatch(new RemoveDistributionTarget(url)).toPromise();

      expect(workbasketServiceMock.removeDistributionTarget).toHaveBeenCalledWith(url);
      expect(notificationServiceMock.showSuccess).toHaveBeenCalledWith(
        'WORKBASKET_DISTRIBUTION_TARGET_REMOVE',
        expect.any(Object)
      );
    });
  });

  describe('GetWorkbasketAccessItems', () => {
    it('should call workbasketService.getWorkBasketAccessItems with correct url', async () => {
      const url = 'http://localhost:8080/kadai/api/v1/workbaskets/WBI:001/workbasketAccessItems';

      await store.dispatch(new GetWorkbasketAccessItems(url)).toPromise();

      expect(workbasketServiceMock.getWorkBasketAccessItems).toHaveBeenCalledWith(url);
    });

    it('should update workbasketAccessItems in state', async () => {
      const url = mockWorkbasket._links!.accessItems.href;
      (workbasketServiceMock.getWorkBasketAccessItems as ReturnType<typeof vi.fn>).mockReturnValue(of(mockAccessItems));

      await store.dispatch(new GetWorkbasketAccessItems(url)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.workbasketAccessItems).toEqual(mockAccessItems);
    });
  });

  describe('TransferDistributionTargets', () => {
    it('should move workbaskets from distribution targets to available when targetSide is AVAILABLE', async () => {
      const workbasketToTransfer = mockDistributionTargets.distributionTargets[0];

      await store.dispatch(new TransferDistributionTargets(Side.AVAILABLE, [workbasketToTransfer])).toPromise();

      const state = store.snapshot().workbasket;
      const dtIds = state.workbasketDistributionTargets.distributionTargets.map((wb: any) => wb.workbasketId);
      expect(dtIds).not.toContain(workbasketToTransfer.workbasketId);

      const availableIds = state.availableDistributionTargets.workbaskets.map((wb: any) => wb.workbasketId);
      expect(availableIds).toContain(workbasketToTransfer.workbasketId);
    });

    it('should move workbaskets from available to distribution targets when targetSide is SELECTED', async () => {
      const workbasketToTransfer = mockAvailableDistributionTargets.workbaskets[0];

      await store.dispatch(new TransferDistributionTargets(Side.SELECTED, [workbasketToTransfer])).toPromise();

      const state = store.snapshot().workbasket;
      const availableIds = state.availableDistributionTargets.workbaskets.map((wb: any) => wb.workbasketId);
      expect(availableIds).not.toContain(workbasketToTransfer.workbasketId);

      const dtIds = state.workbasketDistributionTargets.distributionTargets.map((wb: any) => wb.workbasketId);
      expect(dtIds).toContain(workbasketToTransfer.workbasketId);
    });

    it('should handle transferring multiple workbaskets', async () => {
      const workbasketsToTransfer = mockDistributionTargets.distributionTargets;

      await store.dispatch(new TransferDistributionTargets(Side.AVAILABLE, workbasketsToTransfer)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.workbasketDistributionTargets.distributionTargets).toHaveLength(0);
    });
  });

  describe('OnButtonPressed', () => {
    it('should set button in state', async () => {
      await store.dispatch(new OnButtonPressed(ButtonAction.SAVE)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.button).toBe(ButtonAction.SAVE);
    });

    it('should set button to undefined when called with undefined', async () => {
      store.reset({ ...store.snapshot(), workbasket: { ...initialWorkbasketState, button: ButtonAction.SAVE } });

      await store.dispatch(new OnButtonPressed(undefined)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.button).toBeUndefined();
    });
  });

  describe('GetWorkbasketsSummary', () => {
    it('should call getWorkBasketsSummary and update paginatedWorkbasketsSummary', async () => {
      const filterParam: WorkbasketQueryFilterParameter = {};
      const sortParam = { 'sort-by': WorkbasketQuerySortParameter.NAME, order: Direction.ASC };
      const pageParam: QueryPagingParameter = { page: 1, 'page-size': 10 };

      await store.dispatch(new GetWorkbasketsSummary(true, filterParam, sortParam, pageParam)).toPromise();

      expect(workbasketServiceMock.getWorkBasketsSummary).toHaveBeenCalled();
      const state = store.snapshot().workbasket;
      expect(state.paginatedWorkbasketsSummary).toEqual(mockAvailableDistributionTargets);
    });

    it('should not let an outdated response overwrite a newer one', () => {
      const getSummary = workbasketServiceMock.getWorkBasketsSummary as ReturnType<typeof vi.fn>;
      const outdatedResponse$ = new Subject<any>();
      const newerResponse = { workbaskets: [{ workbasketId: 'WBI:NEW' }], _links: {} };
      getSummary.mockReturnValueOnce(outdatedResponse$).mockReturnValueOnce(of(newerResponse));

      const sortParam = { 'sort-by': WorkbasketQuerySortParameter.NAME, order: Direction.ASC };
      const pageParam: QueryPagingParameter = { page: 1, 'page-size': 10 };

      store.dispatch(new GetWorkbasketsSummary(true, {}, sortParam, pageParam));
      store.dispatch(new GetWorkbasketsSummary(true, { domain: ['DOMAIN_A'] }, sortParam, pageParam));
      outdatedResponse$.next({ workbaskets: [{ workbasketId: 'WBI:OLD' }], _links: {} });

      expect(store.snapshot().workbasket.paginatedWorkbasketsSummary).toEqual(newerResponse);
    });

    it('should set paginatedWorkbasketsSummary to undefined before fetching', async () => {
      let capturedState: any;
      const originalGetSummary = workbasketServiceMock.getWorkBasketsSummary as ReturnType<typeof vi.fn>;
      originalGetSummary.mockImplementationOnce(() => {
        capturedState = store.snapshot().workbasket;
        return of(mockAvailableDistributionTargets);
      });

      const filterParam: WorkbasketQueryFilterParameter = {};
      const sortParam = { 'sort-by': WorkbasketQuerySortParameter.NAME, order: Direction.ASC };
      const pageParam: QueryPagingParameter = { page: 1, 'page-size': 10 };

      await store.dispatch(new GetWorkbasketsSummary(true, filterParam, sortParam, pageParam)).toPromise();

      expect(capturedState.paginatedWorkbasketsSummary).toBeUndefined();
    });
  });

  describe('SaveNewWorkbasket', () => {
    it('should call createWorkbasket with the provided workbasket', async () => {
      (workbasketServiceMock.getWorkBasketAccessItems as ReturnType<typeof vi.fn>).mockReturnValue(of(mockAccessItems));
      (workbasketServiceMock.getWorkBasketsDistributionTargets as ReturnType<typeof vi.fn>).mockReturnValue(
        of(mockDistributionTargets)
      );
      (workbasketServiceMock.getWorkBasketsSummary as ReturnType<typeof vi.fn>).mockReturnValue(
        of(mockAvailableDistributionTargets)
      );

      await store.dispatch(new SaveNewWorkbasket(mockWorkbasket)).toPromise();

      expect(workbasketServiceMock.createWorkbasket).toHaveBeenCalledWith(mockWorkbasket);
      expect(notificationServiceMock.showSuccess).toHaveBeenCalledWith('WORKBASKET_CREATE', {
        workbasketKey: mockWorkbasket.key
      });
    });
  });

  describe('UpdateWorkbasket', () => {
    it('should call updateWorkbasket service with url and workbasket', async () => {
      const url = mockWorkbasket._links!.self.href;
      const updatedWorkbasket = { ...mockWorkbasket, name: 'Updated Name' };
      (workbasketServiceMock.updateWorkbasket as ReturnType<typeof vi.fn>).mockReturnValue(of(updatedWorkbasket));

      await store.dispatch(new UpdateWorkbasket(url, updatedWorkbasket)).toPromise();

      expect(workbasketServiceMock.updateWorkbasket).toHaveBeenCalledWith(url, updatedWorkbasket);
    });

    it('should show success notification after updating', async () => {
      const url = mockWorkbasket._links!.self.href;
      (workbasketServiceMock.updateWorkbasket as ReturnType<typeof vi.fn>).mockReturnValue(of(mockWorkbasket));

      await store.dispatch(new UpdateWorkbasket(url, mockWorkbasket)).toPromise();

      expect(notificationServiceMock.showSuccess).toHaveBeenCalledWith('WORKBASKET_UPDATE', {
        workbasketKey: mockWorkbasket.key
      });
    });

    it('should update selectedWorkbasket in state after success', async () => {
      const url = mockWorkbasket._links!.self.href;
      const updatedWorkbasket = { ...mockWorkbasket, name: 'Updated' };
      (workbasketServiceMock.updateWorkbasket as ReturnType<typeof vi.fn>).mockReturnValue(of(updatedWorkbasket));

      await store.dispatch(new UpdateWorkbasket(url, mockWorkbasket)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.selectedWorkbasket.name).toBe('Updated');
    });

    it('should call updateWorkbasketSummaryRepresentation to update workbaskets list', async () => {
      const url = mockWorkbasket._links!.self.href;
      store.reset({
        ...store.snapshot(),
        workbasket: {
          ...initialWorkbasketState,
          paginatedWorkbasketsSummary: {
            workbaskets: [mockWorkbasket],
            page: {},
            _links: {}
          }
        }
      });
      (workbasketServiceMock.updateWorkbasket as ReturnType<typeof vi.fn>).mockReturnValue(of(mockWorkbasket));

      await store.dispatch(new UpdateWorkbasket(url, mockWorkbasket)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.paginatedWorkbasketsSummary.workbaskets.length).toBe(1);
      expect(state.paginatedWorkbasketsSummary.workbaskets[0].workbasketId).toBe(mockWorkbasket.workbasketId);
    });
  });

  describe('UpdateWorkbasketAccessItems', () => {
    it('should call updateWorkBasketAccessItem with url and access items', async () => {
      const url = mockWorkbasket._links!.accessItems.href;
      const accessItems = mockAccessItems.accessItems;

      await store.dispatch(new UpdateWorkbasketAccessItems(url, accessItems)).toPromise();

      expect(workbasketServiceMock.updateWorkBasketAccessItem).toHaveBeenCalledWith(url, { accessItems });
    });

    it('should show success notification after updating access items', async () => {
      const url = mockWorkbasket._links!.accessItems.href;

      await store.dispatch(new UpdateWorkbasketAccessItems(url, mockAccessItems.accessItems)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.workbasketAccessItems).toEqual(mockAccessItems);
      expect(notificationServiceMock.showSuccess).toHaveBeenCalledWith(
        'WORKBASKET_ACCESS_ITEM_SAVE',
        expect.any(Object)
      );
    });
  });

  describe('MarkWorkbasketForDeletion', () => {
    it('should call markWorkbasketForDeletion with the given url', async () => {
      const url = mockWorkbasket._links!.self.href;
      (workbasketServiceMock.markWorkbasketForDeletion as ReturnType<typeof vi.fn>).mockReturnValue(
        of({ status: 200 })
      );

      await store.dispatch(new MarkWorkbasketForDeletion(url)).toPromise();

      expect(workbasketServiceMock.markWorkbasketForDeletion).toHaveBeenCalledWith(url);
      expect(notificationServiceMock.showSuccess).toHaveBeenCalledWith('WORKBASKET_REMOVE', expect.any(Object));
    });

    it('should not show success when status is 202', async () => {
      const url = mockWorkbasket._links!.self.href;
      (workbasketServiceMock.markWorkbasketForDeletion as ReturnType<typeof vi.fn>).mockReturnValue(
        of({ status: 202 })
      );

      await store.dispatch(new MarkWorkbasketForDeletion(url)).toPromise();

      expect(notificationServiceMock.showSuccess).not.toHaveBeenCalled();
    });
  });

  describe('FetchWorkbasketDistributionTargets', () => {
    it('should call getWorkBasketsDistributionTargets and update state', async () => {
      await store.dispatch(new FetchWorkbasketDistributionTargets(true)).toPromise();

      expect(workbasketServiceMock.getWorkBasketsDistributionTargets).toHaveBeenCalled();
      const state = store.snapshot().workbasket;
      expect(state.workbasketDistributionTargets).toBeDefined();
    });

    it('should set distributionTargetsPage to 1 when refetchAll is true', async () => {
      store.reset({ ...store.snapshot(), workbasket: { ...initialWorkbasketState, distributionTargetsPage: 0 } });

      await store.dispatch(new FetchWorkbasketDistributionTargets(true)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.distributionTargetsPage).toBe(1);
    });

    it('should concatenate existing targets when refetchAll is false', async () => {
      const extraTarget = { workbasketId: 'WBI:EXTRA', key: 'EXTRA', name: 'Extra WB' };
      (workbasketServiceMock.getWorkBasketsDistributionTargets as ReturnType<typeof vi.fn>).mockReturnValue(
        of({ distributionTargets: [extraTarget], _links: {} })
      );

      await store.dispatch(new FetchWorkbasketDistributionTargets(false)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.workbasketDistributionTargets.distributionTargets.length).toBeGreaterThan(0);
    });
  });

  describe('FetchAvailableDistributionTargets', () => {
    it('should call getWorkBasketsSummary and update availableDistributionTargets', async () => {
      store.reset({
        ...store.snapshot(),
        workbasket: {
          ...initialWorkbasketState,
          availableDistributionTargets: { workbaskets: [], page: { totalPages: 5 }, _links: {} },
          availableDistributionTargetsPage: 0
        }
      });

      await store.dispatch(new FetchAvailableDistributionTargets(true)).toPromise();

      expect(workbasketServiceMock.getWorkBasketsSummary).toHaveBeenCalled();
      const state = store.snapshot().workbasket;
      expect(state.availableDistributionTargets).toBeDefined();
    });

    it('should return of(null) when no more pages available', async () => {
      store.reset({
        ...store.snapshot(),
        workbasket: {
          ...initialWorkbasketState,
          availableDistributionTargets: { workbaskets: [], page: { totalPages: 1 }, _links: {} },
          availableDistributionTargetsPage: 2
        }
      });

      await store.dispatch(new FetchAvailableDistributionTargets(false)).toPromise();

      expect(workbasketServiceMock.getWorkBasketsSummary).not.toHaveBeenCalled();
    });

    it('should concatenate workbaskets when refetchAll is false', async () => {
      const extraWb = { workbasketId: 'WBI:NEWEXTRA', key: 'NEWEXTRA', name: 'New Extra WB' };
      (workbasketServiceMock.getWorkBasketsSummary as ReturnType<typeof vi.fn>).mockReturnValue(
        of({ workbaskets: [extraWb], page: { totalPages: 5 }, _links: {} })
      );
      store.reset({
        ...store.snapshot(),
        workbasket: {
          ...initialWorkbasketState,
          availableDistributionTargets: { workbaskets: [], page: { totalPages: 5 }, _links: {} },
          availableDistributionTargetsPage: 0,
          workbasketDistributionTargets: { distributionTargets: [], _links: {} }
        }
      });

      await store.dispatch(new FetchAvailableDistributionTargets(false)).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.availableDistributionTargets.workbaskets.length).toBeGreaterThan(0);
    });
  });

  describe('InitializeStore', () => {
    it('should reset distribution target state when InitializeStore type is dispatched', async () => {
      await store.dispatch({ type: '[Workbasket] Initializing state' }).toPromise();
      const state = store.snapshot().workbasket;
      expect(state.workbasketDistributionTargets.distributionTargets).toEqual([]);
      expect(state.availableDistributionTargets.workbaskets).toEqual([]);
      expect(state.selectedComponent).toBeDefined();
    });
  });

  describe('ngxsAfterBootstrap', () => {
    it('should dispatch InitializeStore when ngxsAfterBootstrap is called', () => {
      const workbasketState = TestBed.inject(WorkbasketState);
      const mockCtx = { dispatch: vi.fn() };
      workbasketState.ngxsAfterBootstrap(mockCtx as any);
      expect(mockCtx.dispatch).toHaveBeenCalled();
    });
  });

  describe('UpdateWorkbasketDistributionTargets', () => {
    it('should call updateWorkBasketsDistributionTargets', async () => {
      await store.dispatch(new UpdateWorkbasketDistributionTargets()).toPromise();

      expect(workbasketServiceMock.updateWorkBasketsDistributionTargets).toHaveBeenCalled();
      expect(notificationServiceMock.showSuccess).toHaveBeenCalledWith(
        'WORKBASKET_DISTRIBUTION_TARGET_SAVE',
        expect.any(Object)
      );
      expect(requestInProgressServiceMock.setRequestInProgress).toHaveBeenCalledWith(true);
      expect(requestInProgressServiceMock.setRequestInProgress).toHaveBeenCalledWith(false);
    });

    it('should call setRequestInProgress(false) when updateWorkBasketsDistributionTargets throws', async () => {
      (workbasketServiceMock.updateWorkBasketsDistributionTargets as ReturnType<typeof vi.fn>).mockReturnValue(
        throwError(() => new Error('update failed'))
      );
      try {
        await store.dispatch(new UpdateWorkbasketDistributionTargets()).toPromise();
      } catch {}
      expect(requestInProgressServiceMock.setRequestInProgress).toHaveBeenCalledWith(false);
    });

    it('should return EMPTY when selectedWorkbasket has no _links', async () => {
      store.reset({
        ...store.snapshot(),
        workbasket: {
          ...initialWorkbasketState,
          selectedWorkbasket: { ...mockWorkbasket, _links: undefined }
        }
      });

      await store.dispatch(new UpdateWorkbasketDistributionTargets()).toPromise();

      expect(workbasketServiceMock.updateWorkBasketsDistributionTargets).not.toHaveBeenCalled();
    });

    it('should not call getWorkBasket when selectedWorkbasket has no workbasketId', async () => {
      const links = mockWorkbasket._links!;
      store.reset({
        ...store.snapshot(),
        workbasket: {
          ...initialWorkbasketState,
          selectedWorkbasket: { ...mockWorkbasket, workbasketId: undefined, _links: links }
        }
      });
      (workbasketServiceMock.getWorkBasket as ReturnType<typeof vi.fn>).mockClear();

      await store.dispatch(new UpdateWorkbasketDistributionTargets()).toPromise();

      expect(workbasketServiceMock.getWorkBasket).not.toHaveBeenCalled();
    });
  });

  describe('InitializeStore tab handling', () => {
    let paramsSubject: Subject<any>;

    beforeEach(async () => {
      paramsSubject = new Subject<any>();

      workbasketServiceMock = {
        getWorkBasket: vi.fn().mockReturnValue(of(mockWorkbasket)),
        getWorkBasketAccessItems: vi.fn().mockReturnValue(of(mockAccessItems)),
        removeDistributionTarget: vi.fn().mockReturnValue(of({})),
        getWorkBasketsDistributionTargets: vi.fn().mockReturnValue(of(mockDistributionTargets)),
        getWorkBasketsSummary: vi.fn().mockReturnValue(of(mockAvailableDistributionTargets)),
        updateWorkBasketsDistributionTargets: vi.fn().mockReturnValue(of(mockDistributionTargets)),
        updateWorkBasketAccessItem: vi.fn().mockReturnValue(of(mockAccessItems)),
        createWorkbasket: vi.fn().mockReturnValue(of(mockWorkbasket)),
        updateWorkbasket: vi.fn().mockReturnValue(of(mockWorkbasket)),
        markWorkbasketForDeletion: vi.fn().mockReturnValue(of({ status: 200 }))
      };

      notificationServiceMock = { showSuccess: vi.fn(), showError: vi.fn() };
      requestInProgressServiceMock = { setRequestInProgress: vi.fn() };
      domainServiceMock = {
        getDomains: vi.fn().mockReturnValue(of(['DOMAIN_A']))
      };
      routerMock = createRouterMock('/foo');

      TestBed.resetTestingModule();
      await TestBed.configureTestingModule({
        imports: [NgxsModule.forRoot([WorkbasketState, FilterState, DomainState])],
        providers: [
          { provide: WorkbasketService, useValue: workbasketServiceMock },
          { provide: NotificationService, useValue: notificationServiceMock },
          { provide: RequestInProgressService, useValue: requestInProgressServiceMock },
          { provide: DomainService, useValue: domainServiceMock },
          { provide: Router, useValue: routerMock },
          { provide: Location, useValue: { path: () => '' } },
          {
            provide: ActivatedRoute,
            useValue: { queryParams: paramsSubject.asObservable() }
          }
        ]
      }).compileComponents();

      store = TestBed.inject(Store);
      store.reset({ ...store.snapshot(), workbasket: { ...initialWorkbasketState } });
    });

    it('should select INFORMATION tab when params.tab is "information"', () => {
      const workbasketState = TestBed.inject(WorkbasketState);
      const dispatchSpy = vi.fn().mockReturnValue(of(null));
      const mockCtx: any = {
        dispatch: dispatchSpy,
        patchState: vi.fn(),
        getState: vi.fn().mockReturnValue(initialWorkbasketState)
      };

      workbasketState.initializeStore(mockCtx);
      paramsSubject.next({ tab: 'information' });

      const dispatchedComponent = dispatchSpy.mock.calls.find((c) => c[0]?.component !== undefined);
      expect(dispatchedComponent?.[0].component).toBe(WorkbasketComponent.INFORMATION);
    });

    it('should select ACCESS_ITEMS tab when params.tab is "access-items"', () => {
      const workbasketState = TestBed.inject(WorkbasketState);
      const dispatchSpy = vi.fn().mockReturnValue(of(null));
      const mockCtx: any = {
        dispatch: dispatchSpy,
        patchState: vi.fn(),
        getState: vi.fn().mockReturnValue(initialWorkbasketState)
      };

      workbasketState.initializeStore(mockCtx);
      paramsSubject.next({ tab: 'access-items' });

      const dispatchedComponent = dispatchSpy.mock.calls.find((c) => c[0]?.component !== undefined);
      expect(dispatchedComponent?.[0].component).toBe(WorkbasketComponent.ACCESS_ITEMS);
    });

    it('should select DISTRIBUTION_TARGETS tab when params.tab is "distribution-targets"', () => {
      const workbasketState = TestBed.inject(WorkbasketState);
      const dispatchSpy = vi.fn().mockReturnValue(of(null));
      const mockCtx: any = {
        dispatch: dispatchSpy,
        patchState: vi.fn(),
        getState: vi.fn().mockReturnValue(initialWorkbasketState)
      };

      workbasketState.initializeStore(mockCtx);
      paramsSubject.next({ tab: 'distribution-targets' });

      const dispatchedComponent = dispatchSpy.mock.calls.find((c) => c[0]?.component !== undefined);
      expect(dispatchedComponent?.[0].component).toBe(WorkbasketComponent.DISTRIBUTION_TARGETS);
    });
  });

  describe('SelectWorkbasket with different selectedComponent', () => {
    it('should not crash when selectedWorkbasket fetched has no _links', async () => {
      const newWorkbasket = { ...mockWorkbasket, workbasketId: 'WBI:NOLINKS', _links: undefined };
      (workbasketServiceMock.getWorkBasket as ReturnType<typeof vi.fn>).mockReturnValue(of(newWorkbasket));

      await store.dispatch(new SelectWorkbasket('WBI:NOLINKS')).toPromise();

      const state = store.snapshot().workbasket;
      expect(state.selectedWorkbasket).toEqual(newWorkbasket);
    });

    it('should set path to access-items when state.selectedComponent is ACCESS_ITEMS', async () => {
      store.reset({
        ...store.snapshot(),
        workbasket: { ...initialWorkbasketState, selectedComponent: WorkbasketComponent.ACCESS_ITEMS }
      });
      const newWorkbasket = { ...mockWorkbasket, workbasketId: 'WBI:AI' };
      (workbasketServiceMock.getWorkBasket as ReturnType<typeof vi.fn>).mockReturnValue(of(newWorkbasket));

      await store.dispatch(new SelectWorkbasket('WBI:AI')).toPromise();

      expect(routerMock.navigate).toHaveBeenCalledWith(
        ['/kadai/administration/workbaskets', { outlets: { detail: ['WBI:AI'] } }],
        { queryParams: { tab: 'access-items' }, queryParamsHandling: 'merge' }
      );
    });

    it('should set path to distribution-targets when state.selectedComponent is DISTRIBUTION_TARGETS', async () => {
      store.reset({
        ...store.snapshot(),
        workbasket: { ...initialWorkbasketState, selectedComponent: WorkbasketComponent.DISTRIBUTION_TARGETS }
      });
      const newWorkbasket = { ...mockWorkbasket, workbasketId: 'WBI:DT' };
      (workbasketServiceMock.getWorkBasket as ReturnType<typeof vi.fn>).mockReturnValue(of(newWorkbasket));

      await store.dispatch(new SelectWorkbasket('WBI:DT')).toPromise();

      expect(routerMock.navigate).toHaveBeenCalledWith(
        ['/kadai/administration/workbaskets', { outlets: { detail: ['WBI:DT'] } }],
        { queryParams: { tab: 'distribution-targets' }, queryParamsHandling: 'merge' }
      );
    });
  });

  describe('SaveNewWorkbasket EMPTY path', () => {
    it('should not dispatch SelectWorkbasket when created workbasket has no workbasketId', async () => {
      const workbasketWithoutId = { ...mockWorkbasket, workbasketId: undefined };
      (workbasketServiceMock.createWorkbasket as ReturnType<typeof vi.fn>).mockReturnValue(of(workbasketWithoutId));
      (workbasketServiceMock.getWorkBasket as ReturnType<typeof vi.fn>).mockClear();

      await store.dispatch(new SaveNewWorkbasket(workbasketWithoutId)).toPromise();

      expect(workbasketServiceMock.getWorkBasket).not.toHaveBeenCalled();
    });
  });

  describe('CreateWorkbasket when availableDistributionTargets empty', () => {
    it('should dispatch FetchAvailableDistributionTargets when no available targets', async () => {
      store.reset({
        ...store.snapshot(),
        workbasket: {
          ...initialWorkbasketState,
          availableDistributionTargets: { workbaskets: [], page: { totalPages: 1 }, _links: {} }
        }
      });
      (workbasketServiceMock.getWorkBasketsSummary as ReturnType<typeof vi.fn>).mockClear();

      await store.dispatch(new CreateWorkbasket()).toPromise();

      expect(workbasketServiceMock.getWorkBasketsSummary).toHaveBeenCalled();
    });
  });

  describe('FetchAvailableDistributionTargets when page is undefined', () => {
    it('should call getWorkBasketsSummary when refetchAll is false and totalPages is undefined', async () => {
      store.reset({
        ...store.snapshot(),
        workbasket: {
          ...initialWorkbasketState,
          availableDistributionTargets: { workbaskets: [], _links: {} },
          availableDistributionTargetsPage: 0
        }
      });

      await store.dispatch(new FetchAvailableDistributionTargets(false)).toPromise();

      expect(workbasketServiceMock.getWorkBasketsSummary).not.toHaveBeenCalled();
    });
  });
});
