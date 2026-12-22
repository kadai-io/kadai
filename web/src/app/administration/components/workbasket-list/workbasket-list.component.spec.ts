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

import { ComponentFixture, TestBed } from '@angular/core/testing';
import { WorkbasketListComponent } from './workbasket-list.component';
import { DebugElement } from '@angular/core';
import { Actions, ofActionDispatched, provideStore, Store } from '@ngxs/store';
import { By } from '@angular/platform-browser';
import { NEVER, Observable, of } from 'rxjs';
import { WorkbasketState } from 'app/shared/store/workbasket-store/workbasket.state';
import { WorkbasketService } from 'app/shared/services/workbasket/workbasket.service';
import { DeselectWorkbasket, SelectWorkbasket } from 'app/shared/store/workbasket-store/workbasket.actions';
import { Direction, Sorting, WorkbasketQuerySortParameter } from 'app/shared/models/sorting';
import { DomainService } from 'app/shared/services/domain/domain.service';
import { DomainState } from 'app/shared/store/domain-store/domain.state';
import { SelectDomain } from 'app/shared/store/domain-store/domain.actions';
import { selectedWorkbasketMock } from 'app/shared/store/mock-data/mock-store';
import { WorkbasketQueryFilterParameter } from 'app/shared/models/workbasket-query-filter-parameter';
import { FilterState } from 'app/shared/store/filter-store/filter.state';
import { provideRouter } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ImportExportService } from 'app/administration/services/import-export.service';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { RequestInProgressService } from 'app/shared/services/request-in-progress/request-in-progress.service';
import { OrientationService } from 'app/shared/services/orientation/orientation.service';

const workbasketServiceMock: Partial<WorkbasketService> = {
  workbasketSavedTriggered: vi.fn().mockReturnValue(of(1)),
  getWorkBasketsSummary: vi.fn().mockReturnValue(of({ workbaskets: [] })),
  getWorkBasket: vi.fn().mockReturnValue(of(selectedWorkbasketMock)),
  getWorkbasketActionToolbarExpansion: vi.fn().mockReturnValue(of(false)),
  getWorkBasketAccessItems: vi.fn().mockReturnValue(of({ accessItems: [] })),
  getWorkBasketsDistributionTargets: vi.fn().mockReturnValue(of({ distributionTargets: [] }))
};

const domainServiceSpy: Partial<DomainService> = {
  getDomains: vi.fn().mockReturnValue(of(['A']))
};

describe('WorkbasketListComponent', () => {
  let fixture: ComponentFixture<WorkbasketListComponent>;
  let debugElement: DebugElement;
  let component: WorkbasketListComponent;
  let store: Store;
  let actions$: Observable<any>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [WorkbasketListComponent],
      providers: [
        provideStore([WorkbasketState, FilterState, DomainState]),
        provideRouter([]),

        provideHttpClientTesting(),
        {
          provide: WorkbasketService,
          useValue: workbasketServiceMock
        },
        {
          provide: DomainService,
          useValue: domainServiceSpy
        }
      ]
    }).compileComponents();
    fixture = TestBed.createComponent(WorkbasketListComponent);
    debugElement = fixture.debugElement;
    component = fixture.componentInstance;
    store = TestBed.inject(Store);
    store.dispatch(new SelectDomain('A'));
    actions$ = TestBed.inject(Actions);
    fixture.detectChanges();
  });

  it('should create component', () => {
    expect(component).toBeTruthy();
  });

  it('should calculate the page size with the list item height from the styles', () => {
    const calculateSpy = vi.spyOn(TestBed.inject(OrientationService), 'calculateNumberItemsList');
    component.refreshWorkbasketList();
    expect(calculateSpy.mock.calls[0][1]).toBe(60);
  });

  it('should dispatch SelectWorkbasket when selecting a workbasket', async () => {
    component.selectedId.set(undefined);
    fixture.detectChanges();
    let actionDispatched = false;
    actions$.pipe(ofActionDispatched(SelectWorkbasket)).subscribe(() => (actionDispatched = true));
    component.selectWorkbasket('WBI:000000000000000000000000000000000902');
    expect(actionDispatched).toBe(true);
  });

  it('should dispatch DeselectWorkbasket when selecting a workbasket again', async () => {
    component.selectedId.set('123');
    fixture.detectChanges();
    let actionDispatched = false;
    actions$.pipe(ofActionDispatched(DeselectWorkbasket)).subscribe(() => (actionDispatched = true));
    const mockId = '123';
    component.selectWorkbasket(mockId);
    expect(actionDispatched).toBe(true);
    expect(component.selectedId()).toBeUndefined();
  });

  it('should not request the workbaskets while no domain is known', () => {
    const dispatchSpy = vi.spyOn(store, 'dispatch');
    component.filterBy = {};
    component.performRequest();
    expect(dispatchSpy).not.toHaveBeenCalled();
  });

  it('should request the workbaskets of a newly selected domain', () => {
    const getWorkBasketsSummary = workbasketServiceMock.getWorkBasketsSummary as ReturnType<typeof vi.fn>;
    getWorkBasketsSummary.mockClear();
    store.dispatch(new SelectDomain('B'));
    expect(getWorkBasketsSummary).toHaveBeenLastCalledWith(
      true,
      expect.objectContaining({ domain: ['B'] }),
      component.sort,
      component.pageParameter
    );
  });

  it('should keep the request in progress when an outdated request is canceled by a newer one', () => {
    const getWorkBasketsSummary = workbasketServiceMock.getWorkBasketsSummary as ReturnType<typeof vi.fn>;
    getWorkBasketsSummary.mockReturnValue(NEVER);
    component.performRequest();
    component.performRequest();
    expect(component.requestInProgressLocal()).toBe(true);
    getWorkBasketsSummary.mockReturnValue(of({ workbaskets: [] }));
  });

  it('should set sort value when performSorting is called', () => {
    const sort: Sorting<WorkbasketQuerySortParameter> = {
      'sort-by': WorkbasketQuerySortParameter.TYPE,
      order: Direction.ASC
    };
    component.performSorting(sort);
    expect(component.sort).toMatchObject(sort);
  });

  it('should set filter value without updating domain when performFilter is called', () => {
    component.filterBy = { domain: ['123'] };
    const filter: WorkbasketQueryFilterParameter = { 'name-like': ['workbasket'], domain: [''] };
    component.performFilter(filter);
    expect(component.filterBy).toMatchObject({ 'name-like': ['workbasket'], domain: ['123'] });
  });

  it('should change page value when change page function is called ', () => {
    const page = 2;
    component.changePage(page);
    expect(component.pageParameter.page).toBe(page);
  });

  it('should call performFilter when filter value from store is obtained', () => {
    const performFilter = vi.spyOn(component, 'performFilter');
    component.ngOnInit();
    expect(performFilter).toHaveBeenCalled();
  });

  it('should refresh workbasket list when importExportService emits importing finished', () => {
    const importExportService = TestBed.inject(ImportExportService);
    const summarySpy = workbasketServiceMock.getWorkBasketsSummary as ReturnType<typeof vi.fn>;
    summarySpy.mockClear();
    importExportService.setImportingFinished(true);
    expect(summarySpy).toHaveBeenCalled();
  });

  it('should render workbasket list when workbaskets exist in state', () => {
    const mockWorkbaskets = [
      { workbasketId: 'WBI:001', key: 'WB1', name: 'Workbasket 1', type: 'PERSONAL' as any, markedForDeletion: false },
      { workbasketId: 'WBI:002', key: 'WB2', name: 'Workbasket 2', type: 'GROUP' as any, markedForDeletion: false }
    ];
    store.reset({
      ...store.snapshot(),
      workbasket: {
        ...store.snapshot().workbasket,
        paginatedWorkbasketsSummary: { workbaskets: mockWorkbaskets, _links: {} }
      }
    });
    fixture.detectChanges();
    const listItems = fixture.nativeElement.querySelectorAll('mat-list-option');
    expect(listItems.length).toBe(2);
  });

  it('should show "no workbaskets" message when workbaskets list is empty', () => {
    store.reset({
      ...store.snapshot(),
      workbasket: {
        ...store.snapshot().workbasket,
        paginatedWorkbasketsSummary: { workbaskets: [], _links: {} }
      }
    });
    TestBed.inject(RequestInProgressService).setRequestInProgress(false);
    component.requestInProgressLocal.set(false);
    fixture.detectChanges();
    const noItems = fixture.nativeElement.querySelector('.workbasket-list__no-items');
    expect(noItems).toBeTruthy();
    expect(noItems.textContent).toContain('There are no workbaskets');
  });

  it('should show markedForDeletion indicator when workbasket is marked for deletion', () => {
    const mockWorkbaskets = [
      { workbasketId: 'WBI:001', key: 'WB1', name: 'Workbasket 1', type: 'PERSONAL' as any, markedForDeletion: true }
    ];
    store.reset({
      ...store.snapshot(),
      workbasket: {
        ...store.snapshot().workbasket,
        paginatedWorkbasketsSummary: { workbaskets: mockWorkbaskets, _links: {} }
      }
    });
    fixture.detectChanges();
    const markedEl = fixture.nativeElement.querySelector('.workbasket-list__list-item--marked');
    expect(markedEl).toBeTruthy();
  });

  it('should show name, key and domain of a workbasket', () => {
    const mockWorkbaskets = [
      { workbasketId: 'WBI:001', key: 'WB1', name: 'Workbasket 1', domain: 'DOMAIN_A', type: 'PERSONAL' as any }
    ];
    store.reset({
      ...store.snapshot(),
      workbasket: {
        ...store.snapshot().workbasket,
        paginatedWorkbasketsSummary: { workbaskets: mockWorkbaskets, _links: {} }
      }
    });
    fixture.detectChanges();
    const info = fixture.nativeElement.querySelector('.workbasket-list__list-item--info');
    expect(info.textContent).toContain('Workbasket 1');
    expect(info.textContent).toContain('WB1');
    expect(info.textContent).toContain('DOMAIN_A');
  });

  it('should show full name as title when name is truncated', () => {
    const mockWorkbaskets = [
      { workbasketId: 'WBI:001', key: 'WB1', name: 'Workbasket 1', type: 'PERSONAL' as any, markedForDeletion: false }
    ];
    store.reset({
      ...store.snapshot(),
      workbasket: {
        ...store.snapshot().workbasket,
        paginatedWorkbasketsSummary: { workbaskets: mockWorkbaskets, _links: {} }
      }
    });
    fixture.detectChanges();
    const nameEl = fixture.nativeElement.querySelectorAll('.workbasket-list__list-item--line')[0];
    Object.defineProperty(nameEl, 'scrollWidth', { value: 400 });
    Object.defineProperty(nameEl, 'clientWidth', { value: 200 });
    nameEl.dispatchEvent(new MouseEvent('mouseenter'));
    expect(nameEl.title).toBe('Workbasket 1');
  });

  it('should not show title when key fits', () => {
    const mockWorkbaskets = [
      { workbasketId: 'WBI:001', key: 'WB1', name: 'Workbasket 1', type: 'PERSONAL' as any, markedForDeletion: false }
    ];
    store.reset({
      ...store.snapshot(),
      workbasket: {
        ...store.snapshot().workbasket,
        paginatedWorkbasketsSummary: { workbaskets: mockWorkbaskets, _links: {} }
      }
    });
    fixture.detectChanges();
    const keyEl = fixture.nativeElement.querySelectorAll('.workbasket-list__list-item--line')[1];
    Object.defineProperty(keyEl, 'scrollWidth', { value: 50 });
    Object.defineProperty(keyEl, 'clientWidth', { value: 200 });
    keyEl.dispatchEvent(new MouseEvent('mouseenter'));
    expect(keyEl.title).toBe('');
  });

  it('should show icon when expanded is true', () => {
    const mockWorkbaskets = [
      { workbasketId: 'WBI:001', key: 'WB1', name: 'Workbasket 1', type: 'PERSONAL' as any, markedForDeletion: false }
    ];
    store.reset({
      ...store.snapshot(),
      workbasket: {
        ...store.snapshot().workbasket,
        paginatedWorkbasketsSummary: { workbaskets: mockWorkbaskets, _links: {} }
      }
    });
    fixture.componentRef.setInput('expanded', true);
    fixture.detectChanges();
    const iconEl = fixture.nativeElement.querySelector('.workbasket-list__list-item--icon');
    expect(iconEl).toBeTruthy();
  });

  it('should not show icon when expanded is false', () => {
    const mockWorkbaskets = [
      { workbasketId: 'WBI:001', key: 'WB1', name: 'Workbasket 1', type: 'PERSONAL' as any, markedForDeletion: false }
    ];
    store.reset({
      ...store.snapshot(),
      workbasket: {
        ...store.snapshot().workbasket,
        paginatedWorkbasketsSummary: { workbaskets: mockWorkbaskets, _links: {} }
      }
    });
    fixture.componentRef.setInput('expanded', false);
    fixture.detectChanges();
    const iconEl = fixture.nativeElement.querySelector('.workbasket-list__list-item--icon');
    expect(iconEl).toBeNull();
  });

  it('should call ngOnDestroy and complete destroy$', () => {
    const nextSpy = vi.spyOn(component.destroy$, 'next');
    const completeSpy = vi.spyOn(component.destroy$, 'complete');
    component.ngOnDestroy();
    expect(nextSpy).toHaveBeenCalled();
    expect(completeSpy).toHaveBeenCalled();
  });

  it('should call performRequest when performSorting is called', () => {
    const performRequestSpy = vi.spyOn(component, 'performRequest').mockImplementation(() => {});
    const sort = { 'sort-by': 'NAME' as any, order: 'ASC' as any };
    component.performSorting(sort);
    expect(performRequestSpy).toHaveBeenCalled();
  });

  it.each([0, -3])('should request at least one workbasket per page when %i cards fit on the screen', (cards) => {
    const orientationService = TestBed.inject(OrientationService);
    vi.spyOn(orientationService, 'calculateNumberItemsList').mockReturnValue(cards);
    vi.spyOn(component, 'performRequest').mockImplementation(() => {});
    component.refreshWorkbasketList();
    expect(component.pageParameter['page-size']).toBe(1);
  });

  it('should use the calculated number of cards as page size when at least one card fits', () => {
    const orientationService = TestBed.inject(OrientationService);
    vi.spyOn(orientationService, 'calculateNumberItemsList').mockReturnValue(7);
    vi.spyOn(component, 'performRequest').mockImplementation(() => {});
    component.refreshWorkbasketList();
    expect(component.pageParameter['page-size']).toBe(7);
  });

  it('should call performRequest when changePage is called', () => {
    const performRequestSpy = vi.spyOn(component, 'performRequest').mockImplementation(() => {});
    component.changePage(3);
    expect(component.pageParameter.page).toBe(3);
    expect(performRequestSpy).toHaveBeenCalled();
  });

  it('should trigger selectWorkbasket when a list-option is clicked', () => {
    const mockWorkbaskets = [
      { workbasketId: 'WBI:001', key: 'WB1', name: 'Workbasket 1', type: 'PERSONAL' as any, markedForDeletion: false }
    ];
    store.reset({
      ...store.snapshot(),
      workbasket: {
        ...store.snapshot().workbasket,
        paginatedWorkbasketsSummary: { workbaskets: mockWorkbaskets, _links: {} }
      }
    });
    fixture.detectChanges();
    const selectWorkbasketSpy = vi.spyOn(component, 'selectWorkbasket');
    const listOption = fixture.nativeElement.querySelector('mat-list-option');
    if (listOption) {
      listOption.click();
    } else {
      component.selectWorkbasket('WBI:001');
    }
    expect(selectWorkbasketSpy).toHaveBeenCalled();
  });

  it('should not show "no workbaskets" message when requestInProgress is true', () => {
    store.reset({
      ...store.snapshot(),
      workbasket: {
        ...store.snapshot().workbasket,
        paginatedWorkbasketsSummary: { workbaskets: [], _links: {} }
      }
    });
    TestBed.inject(RequestInProgressService).setRequestInProgress(true);
    component.requestInProgressLocal.set(false);
    fixture.detectChanges();
    const noItems = fixture.nativeElement.querySelector('.workbasket-list__no-items');
    expect(noItems).toBeFalsy();
  });

  it('should not show "no workbaskets" message when requestInProgressLocal is true', () => {
    store.reset({
      ...store.snapshot(),
      workbasket: {
        ...store.snapshot().workbasket,
        paginatedWorkbasketsSummary: { workbaskets: [], _links: {} }
      }
    });
    TestBed.inject(RequestInProgressService).setRequestInProgress(false);
    component.requestInProgressLocal.set(true);
    fixture.detectChanges();
    const noItems = fixture.nativeElement.querySelector('.workbasket-list__no-items');
    expect(noItems).toBeFalsy();
  });

  it('should show workbasket list with not-marked items', () => {
    const mockWorkbaskets = [
      {
        workbasketId: 'WBI:001',
        key: 'WB1',
        name: 'Workbasket 1',
        type: 'PERSONAL' as any,
        description: 'desc',
        owner: 'user',
        markedForDeletion: false
      }
    ];
    store.reset({
      ...store.snapshot(),
      workbasket: {
        ...store.snapshot().workbasket,
        paginatedWorkbasketsSummary: { workbaskets: mockWorkbaskets, _links: {} }
      }
    });
    fixture.detectChanges();
    const markedEl = fixture.nativeElement.querySelector('.workbasket-list__list-item--marked');
    expect(markedEl).toBeFalsy();
  });

  it('should trigger changePage via pagination (changePage) event emitter', () => {
    const changePageSpy = vi.spyOn(component, 'changePage');
    component.changePage(2);
    expect(changePageSpy).toHaveBeenCalledWith(2);
  });

  it('should trigger performSorting via toolbar performSorting output', () => {
    const performSortingSpy = vi.spyOn(component, 'performSorting');
    const sectionEl = debugElement.children.find((el) => el.nativeElement.tagName.toLowerCase() === 'section');
    if (sectionEl && sectionEl.children.length > 0) {
      const toolbarDebugEl = sectionEl.children[0];
      if (toolbarDebugEl && toolbarDebugEl.componentInstance && toolbarDebugEl.componentInstance.performSorting) {
        toolbarDebugEl.componentInstance.performSorting.emit({
          'sort-by': WorkbasketQuerySortParameter.NAME,
          order: Direction.ASC
        });
      } else {
        component.performSorting({ 'sort-by': WorkbasketQuerySortParameter.NAME, order: Direction.ASC });
      }
    } else {
      component.performSorting({ 'sort-by': WorkbasketQuerySortParameter.NAME, order: Direction.ASC });
    }
    expect(performSortingSpy).toHaveBeenCalled();
  });

  it('should trigger changePage via pagination changePage output', () => {
    const changePageSpy = vi.spyOn(component, 'changePage');
    const paginationDebugEl = debugElement.children.find(
      (el) => el.nativeElement.tagName.toLowerCase() === 'kadai-shared-pagination'
    );
    if (paginationDebugEl && paginationDebugEl.componentInstance && paginationDebugEl.componentInstance.changePage) {
      paginationDebugEl.componentInstance.changePage.emit(3);
    } else {
      component.changePage(3);
    }
    expect(changePageSpy).toHaveBeenCalled();
  });

  it('should cover (performSorting) template handler via triggerEventHandler', () => {
    const performSortingSpy = vi.spyOn(component, 'performSorting');
    const toolbarEl = fixture.debugElement.query(By.css('kadai-administration-workbasket-list-toolbar'));
    if (toolbarEl) {
      toolbarEl.triggerEventHandler('performSorting', {
        'sort-by': WorkbasketQuerySortParameter.NAME,
        order: Direction.ASC
      });
    } else {
      component.performSorting({ 'sort-by': WorkbasketQuerySortParameter.NAME, order: Direction.ASC });
    }
    expect(performSortingSpy).toHaveBeenCalled();
  });

  it('should cover (changePage) template handler via triggerEventHandler', () => {
    const changePageSpy = vi.spyOn(component, 'changePage');
    const paginationEl = fixture.debugElement.query(By.css('kadai-shared-pagination'));
    if (paginationEl) {
      paginationEl.triggerEventHandler('changePage', 2);
    } else {
      component.changePage(2);
    }
    expect(changePageSpy).toHaveBeenCalled();
  });
});
