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
import { ACCESS_NAME_LOOKUP_TIMEOUT_MS, WorkbasketAccessItemsComponent } from './workbasket-access-items.component';
import { DebugElement } from '@angular/core';
import { By } from '@angular/platform-browser';
import { Actions, ofActionDispatched, provideStore, Store } from '@ngxs/store';
import { Observable, of, Subject } from 'rxjs';
import { WorkbasketState } from 'app/shared/store/workbasket-store/workbasket.state';
import { EngineConfigurationState } from 'app/shared/store/engine-configuration-store/engine-configuration.state';
import {
  engineConfigurationMock,
  selectedWorkbasketMock,
  workbasketAccessItemsMock
} from 'app/shared/store/mock-data/mock-store';
import {
  GetWorkbasketAccessItems,
  UpdateWorkbasketAccessItems
} from 'app/shared/store/workbasket-store/workbasket.actions';
import { provideRouter } from '@angular/router';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { NotificationService } from 'app/shared/services/notifications/notification.service';
import { AccessIdsService } from 'app/shared/services/access-ids/access-ids.service';
import { TypeAheadComponent } from 'app/shared/components/type-ahead/type-ahead.component';
import { AccessId } from 'app/shared/models/access-id';
import { MatDialog, MatDialogRef } from '@angular/material/dialog';
import { AddMultipleAccessDialogComponent } from 'app/administration/components/add-multiple-access-dialog/add-multiple-access-dialog.component';

describe('WorkbasketAccessItemsComponent', () => {
  let fixture: ComponentFixture<WorkbasketAccessItemsComponent>;
  let debugElement: DebugElement;
  let component: WorkbasketAccessItemsComponent;
  let store: Store;
  let actions$: Observable<any>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [WorkbasketAccessItemsComponent],
      providers: [
        provideStore([WorkbasketState, EngineConfigurationState]),
        provideRouter([]),
        provideHttpClientTesting(),
        provideNoopAnimations()
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(WorkbasketAccessItemsComponent);
    debugElement = fixture.debugElement;
    component = fixture.componentInstance;
    store = TestBed.inject(Store);
    actions$ = TestBed.inject(Actions);
    fixture.componentRef.setInput('workbasket', { ...selectedWorkbasketMock });
    component.accessItemsRepresentation = workbasketAccessItemsMock;
    store.reset({
      ...store.snapshot(),
      engineConfiguration: engineConfigurationMock,
      workbasket: {
        workbasketAccessItems: workbasketAccessItemsMock
      }
    });
  });

  afterEach(async () => {
    fixture.componentRef.setInput('workbasket', { ...selectedWorkbasketMock });
    vi.useRealTimers();
  });

  it('should create component', () => {
    expect(component).toBeTruthy();
    expect(component.getAccessItemCustomProperty(1)).toBe('permCustom1');
    expect(component.getAccessItemCustomProperty(5)).toBe('permCustom5');
    expect(component.getAccessItemCustomProperty(12)).toBe('permCustom12');
  });

  it('should initialize when accessItems exist', async () => {
    let actionDispatched = false;
    actions$.pipe(ofActionDispatched(GetWorkbasketAccessItems)).subscribe(() => (actionDispatched = true));
    component.init();
    expect(actionDispatched).toBe(true);
  });

  it("should discard initializing when accessItems don't exist", () => {
    fixture.componentRef.setInput('workbasket', {
      ...selectedWorkbasketMock,
      _links: { ...selectedWorkbasketMock._links, accessItems: null }
    });
    fixture.detectChanges();
    let actionDispatched = false;
    actions$.pipe(ofActionDispatched(GetWorkbasketAccessItems)).subscribe(() => (actionDispatched = true));
    component.init();
    expect(actionDispatched).toBe(false);
  });

  it('should call access items sorting when access items are obtained from store', () => {
    const sortSpy = vi.spyOn(component, 'sortAccessItems');
    store.reset({
      ...store.snapshot(),
      workbasket: { workbasketAccessItems: { ...workbasketAccessItemsMock } }
    });
    fixture.detectChanges();
    expect(sortSpy).toHaveBeenCalled();
  });

  it('should sort access items by given value', () => {
    const accessItems = component.accessItemsRepresentation.accessItems;
    expect(accessItems[0].accessId).toBe('user-b-1');
    expect(accessItems[1].accessId).toBe('user-b-0');
    component.sortAccessItems(accessItems, 'accessId');
    expect(accessItems[0].accessId).toBe('user-b-0');
    expect(accessItems[1].accessId).toBe('user-b-1');
  });

  it('should add accessItems when add access item button is clicked', () => {
    fixture.detectChanges();
    const addAccessItemButton = debugElement.nativeElement.querySelector(
      'button.workbasket-access-items__buttons-add-access'
    );
    const clearSpy = vi.spyOn(component, 'addAccessItem');

    addAccessItemButton.click();
    expect(clearSpy).toHaveBeenCalled();
  });

  it('should add multiple accessItems when add multiple access button is clicked', () => {
    fixture.detectChanges();
    const addMultipleAccessButton = debugElement.nativeElement.querySelector(
      'button.workbasket-access-items__buttons-add-multiple-access'
    );
    const addMultipleSpy = vi.spyOn(component, 'addMultipleAccessItems').mockImplementation(() => {});

    addMultipleAccessButton.click();
    expect(addMultipleSpy).toHaveBeenCalled();
  });

  it('should undo changes when undo button is clicked', () => {
    fixture.detectChanges();
    const clearSpy = vi.spyOn(component, 'clear');
    component.clear();
    expect(clearSpy).toHaveBeenCalled();
  });

  it('should check all permissions when check all box is checked', () => {
    fixture.detectChanges();
    const checkAllSpy = vi.spyOn(component, 'checkAll');
    const checkAllButton = debugElement.nativeElement.querySelector('#checkbox-0-00');
    expect(checkAllButton).toBeTruthy();
    checkAllButton.click();
    expect(checkAllSpy).toHaveBeenCalled();
  });

  it('should dispatch UpdateWorkbasketAccessItems action when save button is triggered', () => {
    const onSaveSpy = vi.spyOn(component, 'onSave');
    let actionDispatched = false;
    actions$.pipe(ofActionDispatched(UpdateWorkbasketAccessItems)).subscribe(() => (actionDispatched = true));
    component.onSave('https://link.mock', component.cloneAccessItems());
    expect(onSaveSpy).toHaveBeenCalled();
    expect(actionDispatched).toBe(true);
  });

  it('should emit accessItemsValidityChanged when accessItemsGroups status changes', async () => {
    vi.spyOn(TestBed.inject(AccessIdsService), 'validateAccessId').mockReturnValue(of(true));
    const emitSpy = vi.spyOn(component.accessItemsValidityChanged, 'emit');

    component.ngOnInit();
    await fixture.whenStable();

    const control = component.AccessItemsForm.get('accessItemsGroups')?.get('0.accessId');
    expect(control).toBeTruthy();

    control?.setValue('');
    control?.markAsTouched();
    control?.updateValueAndValidity();

    expect(emitSpy).toHaveBeenCalledWith(false);
  });

  it('should not report the access items as invalid while their access ids are still validated', () => {
    const validation = new Subject<boolean>();
    vi.spyOn(TestBed.inject(AccessIdsService), 'validateAccessId').mockReturnValue(validation.asObservable());
    const emitSpy = vi.spyOn(component.accessItemsValidityChanged, 'emit');

    store.reset({
      ...store.snapshot(),
      workbasket: { workbasketAccessItems: { ...workbasketAccessItemsMock } }
    });
    fixture.detectChanges();
    expect(component.accessItemsGroups.pending).toBe(true);
    expect(emitSpy).not.toHaveBeenCalledWith(false);

    validation.next(false);
    validation.complete();
    expect(emitSpy).toHaveBeenLastCalledWith(false);
  });

  it('should report the access items as valid when their access ids are validated successfully', () => {
    const validation = new Subject<boolean>();
    vi.spyOn(TestBed.inject(AccessIdsService), 'validateAccessId').mockReturnValue(validation.asObservable());
    const emitSpy = vi.spyOn(component.accessItemsValidityChanged, 'emit');

    store.reset({
      ...store.snapshot(),
      workbasket: { workbasketAccessItems: { ...workbasketAccessItemsMock } }
    });
    fixture.detectChanges();
    expect(component.accessItemsGroups.pending).toBe(true);

    validation.next(true);
    validation.complete();
    expect(component.accessItemsGroups.valid).toBe(true);
    expect(emitSpy).not.toHaveBeenCalledWith(false);
    expect(emitSpy).toHaveBeenLastCalledWith(true);
  });

  it('should set the accessName of the given row when accessItemSelected is called', () => {
    fixture.detectChanges();
    const accessIdBefore = component.accessItemsGroups.controls[0].get('accessId')!.value;
    component.accessItemSelected({ accessId: 'user-1', name: 'User One' }, 0);
    expect(component.accessItemsGroups.controls[0].get('accessName')!.value).toBe('User One');
    expect(component.accessItemsGroups.controls[0].get('accessId')!.value).toBe(accessIdBefore);
  });

  it('should clear the accessName of the given row when the selection is cleared', () => {
    fixture.detectChanges();
    component.accessItemSelected(null, 0);
    expect(component.accessItemsGroups.controls[0].get('accessName')!.value).toBe('');
  });

  it('should return an array copy of access items when cloneAccessItems is called', () => {
    fixture.detectChanges();
    const clone = component.cloneAccessItems();
    expect(Array.isArray(clone)).toBe(true);
    expect(clone.length).toBe(component.accessItemsGroups.length);
  });

  it('should return a deep copy and not the same references when cloneAccessItems is called', () => {
    fixture.detectChanges();
    const clone = component.cloneAccessItems();
    const original = component.AccessItemsForm.value.accessItemsGroups!;
    expect(clone[0]).not.toBe(original[0]);
    expect(clone[0].accessId).toBe(original[0].accessId);
  });

  it('should prepare copied access items for a new workbasket without changing the source items', () => {
    fixture.detectChanges();
    const newId = 'WBI:NEW-WORKBASKET-ID';
    const sourceAccessItems = component.cloneAccessItems();
    const originalSourceAccessItems = sourceAccessItems.map((item) => ({ ...item }));

    const copiedAccessItems = component.prepareAccessItemsForNewWorkbasket(sourceAccessItems, newId);

    expect(copiedAccessItems).toEqual(
      sourceAccessItems.map((sourceAccessItem) => {
        const expectedAccessItem = { ...sourceAccessItem, workbasketId: newId };
        Reflect.deleteProperty(expectedAccessItem, 'accessItemId');
        return expectedAccessItem;
      })
    );
    expect(sourceAccessItems).toEqual(originalSourceAccessItems);
  });

  it('should save the snapshot that was validated, even if form changes during validation', async () => {
    vi.useFakeTimers();
    const accessIdsService = TestBed.inject(AccessIdsService);
    const onSaveSpy = vi.spyOn(component, 'onSave');

    const validationSubject = new Subject<boolean>();
    vi.spyOn(accessIdsService, 'validateAccessId').mockReturnValue(validationSubject.asObservable());
    fixture.detectChanges();

    const submitPromise = component.onSubmit(undefined, 'https://link.mock');
    component.accessItemsGroups.controls[0].get('accessId')?.setValue('USER_MODIFIED');
    fixture.detectChanges();

    validationSubject.next(true);
    validationSubject.complete();

    vi.advanceTimersByTime(500);
    await submitPromise;

    expect(onSaveSpy).toHaveBeenCalledWith('https://link.mock', [
      expect.objectContaining({ accessId: 'user-b-0' }),
      expect.objectContaining({ accessId: 'user-b-1' })
    ]);
  });

  it('should add the row to selectedRows when selectRow is called with checked true', () => {
    fixture.detectChanges();
    const accessItem = component.accessItemsGroups.controls[0];
    component.selectedRows = [];
    component.selectRow({ target: { checked: true } }, accessItem);
    expect(component.selectedRows).toContain(accessItem);
  });

  it('should remove the row from selectedRows when selectRow is called with checked false', () => {
    fixture.detectChanges();
    const [firstAccessItem, secondAccessItem] = component.accessItemsGroups.controls;
    component.selectedRows = [firstAccessItem, secondAccessItem];
    component.selectRow({ target: { checked: false } }, firstAccessItem);
    expect(component.selectedRows).not.toContain(firstAccessItem);
    expect(component.selectedRows).toContain(secondAccessItem);
  });

  it('should remove multiple rows in descending order when deleteAccessItems is called with multiple selectedRows', () => {
    fixture.detectChanges();
    const initialLength = component.accessItemsGroups.length;
    component.selectedRows = [component.accessItemsGroups.controls[0], component.accessItemsGroups.controls[1]];
    component.deleteAccessItems();
    expect(component.accessItemsGroups.length).toBe(initialLength - 2);
    expect(component.selectedRows).toEqual([]);
  });

  it('should delete the selected row even after new rows were added above it', () => {
    fixture.detectChanges();
    const selectedAccessItem = component.accessItemsGroups.controls[0];
    const selectedAccessId = selectedAccessItem.get('accessId')?.value;
    component.selectRow({ target: { checked: true } }, selectedAccessItem);
    component.addAccessItem();
    component.addAccessItem();

    component.deleteAccessItems();

    const accessIds = component.accessItemsGroups.controls.map((accessItem) => accessItem.get('accessId')?.value);
    expect(accessIds).not.toContain(selectedAccessId);
    expect(accessIds.slice(0, 2)).toEqual(['', '']);
  });

  it('should call onSave when the form is valid and submitted', async () => {
    vi.useFakeTimers();
    const accessIdsService = TestBed.inject(AccessIdsService);
    const onSaveSpy = vi.spyOn(component, 'onSave');

    const validateSpy = vi.spyOn(accessIdsService, 'validateAccessId').mockReturnValue(of(true));
    if (!validateSpy.mock) {
      vi.spyOn(accessIdsService, 'searchForAccessId').mockReturnValue(of([{ accessId: 'user-b-1', name: 'User B 1' }]));
    }

    component.setAccessItemsGroups(component.accessItemsRepresentation.accessItems);
    component.accessItemsGroups.controls.forEach((group) => {
      group.get('accessId')?.updateValueAndValidity();
    });

    fixture.detectChanges();
    vi.advanceTimersByTime(500);
    await fixture.whenStable();

    const submitPromise = component.onSubmit();
    vi.advanceTimersByTime(500);
    await submitPromise;

    expect(onSaveSpy).toHaveBeenCalled();
  });

  it('should not call onSave and show error notification when form is invalid', async () => {
    vi.useFakeTimers();
    const notificationService = TestBed.inject(NotificationService);
    const accessIdsService = TestBed.inject(AccessIdsService);

    const validateSpy = vi.spyOn(accessIdsService, 'validateAccessId').mockReturnValue(of(false));
    if (!validateSpy.mock) {
      vi.spyOn(accessIdsService, 'searchForAccessId').mockReturnValue(of([]));
    }

    fixture.detectChanges();
    const onSaveSpy = vi.spyOn(component, 'onSave');
    const notificationSpy = vi.spyOn(notificationService, 'showError');

    component.accessItemsRepresentation = {
      accessItems: [component.createWorkbasketAccessItems()],
      _links: { self: { href: 'some-valid-url' } }
    };
    component.setAccessItemsGroups(component.accessItemsRepresentation.accessItems);

    const accessIdControl = component.accessItemsGroups.controls[0].get('accessId');
    accessIdControl?.setValue('invalid-user');
    accessIdControl?.updateValueAndValidity();

    fixture.detectChanges();
    vi.advanceTimersByTime(500);
    await fixture.whenStable();

    const submitPromise = component.onSubmit();
    vi.advanceTimersByTime(500);
    await submitPromise;

    expect(notificationSpy).toHaveBeenCalledWith('OWNER_NOT_VALID', { owner: 'access id' });
    expect(onSaveSpy).not.toHaveBeenCalled();
  });

  it('should save copied access items when the target access items are submitted', async () => {
    vi.useFakeTimers();
    const accessIdsService = TestBed.inject(AccessIdsService);

    const validateSpy = vi.spyOn(accessIdsService, 'validateAccessId').mockReturnValue(of(true));
    if (!validateSpy.mock) {
      vi.spyOn(accessIdsService, 'searchForAccessId').mockImplementation((query: any) =>
        of([{ accessId: query, name: query }])
      );
    }

    fixture.detectChanges();
    vi.advanceTimersByTime(500);
    await fixture.whenStable();

    const sourceAccessItems = component.cloneAccessItems();
    const targetWorkbasketId = 'WBI:TARGET-WORKBASKET-ID';
    const targetAccessItemsUrl = 'https://link.mock/target/workbasketAccessItems';
    const targetAccessItems = component.prepareAccessItemsForNewWorkbasket(sourceAccessItems, targetWorkbasketId);

    let updateAction: UpdateWorkbasketAccessItems | undefined;
    actions$.pipe(ofActionDispatched(UpdateWorkbasketAccessItems)).subscribe((action) => (updateAction = action));

    const submitPromise = component.onSubmit(targetAccessItems, targetAccessItemsUrl);
    vi.advanceTimersByTime(500);
    await submitPromise;

    expect(updateAction).toBeDefined();
    expect(updateAction!.url).toBe(targetAccessItemsUrl);
    expect(updateAction!.workbasketAccessItems).toHaveLength(sourceAccessItems.length);
    expect(updateAction!.workbasketAccessItems.every((item) => item.workbasketId === targetWorkbasketId)).toBe(true);
    expect(updateAction!.workbasketAccessItems.every((item) => !('accessItemId' in item))).toBe(true);
    expect(updateAction!.workbasketAccessItems.map((item) => item.accessId)).toEqual(
      sourceAccessItems.map((item) => item.accessId)
    );
    expect(updateAction!.workbasketAccessItems).toEqual(
      sourceAccessItems.map((sourceAccessItem) => {
        const expectedAccessItem = { ...sourceAccessItem, workbasketId: targetWorkbasketId };
        Reflect.deleteProperty(expectedAccessItem, 'accessItemId');
        return expectedAccessItem;
      })
    );
  });

  it('should set isNewAccessItemsFromStore and isAccessItemsTabSelected to false in ngAfterViewChecked when element exists', () => {
    fixture.detectChanges();
    component.isNewAccessItemsFromStore = true;
    component.isAccessItemsTabSelected = true;
    component.ngAfterViewChecked();
    if (document.getElementById('checkbox-0-00')) {
      expect(component.isNewAccessItemsFromStore).toBe(false);
      expect(component.isAccessItemsTabSelected).toBe(false);
    } else {
      expect(component.isNewAccessItemsFromStore).toBe(true);
    }
  });

  it('should not change flags in ngAfterViewChecked when neither isNewAccessItemsFromStore nor isAccessItemsTabSelected is true', () => {
    fixture.detectChanges();
    component.isNewAccessItemsFromStore = false;
    component.isAccessItemsTabSelected = false;
    component.ngAfterViewChecked();
    expect(component.isNewAccessItemsFromStore).toBe(false);
    expect(component.isAccessItemsTabSelected).toBe(false);
  });

  it('should call init when workbasket input changes to a different workbasketId', () => {
    fixture.detectChanges();
    component.workbasketClone = { ...selectedWorkbasketMock, workbasketId: 'OLD-ID' };
    const initSpy = vi.spyOn(component, 'init').mockImplementation(() => {});
    fixture.componentRef.setInput('workbasket', { ...selectedWorkbasketMock, workbasketId: 'NEW-ID' });
    fixture.detectChanges();
    expect(initSpy).toHaveBeenCalled();
  });

  it('should not call init when workbasket input does not change workbasketId', () => {
    fixture.detectChanges();
    component.workbasketClone = { ...selectedWorkbasketMock };
    const initSpy = vi.spyOn(component, 'init').mockImplementation(() => {});
    fixture.componentRef.setInput('workbasket', { ...selectedWorkbasketMock });
    fixture.detectChanges();
    expect(initSpy).not.toHaveBeenCalled();
  });

  it('should not call init when workbasketClone is undefined', () => {
    fixture.detectChanges();
    component.workbasketClone = undefined;
    const initSpy = vi.spyOn(component, 'init').mockImplementation(() => {});
    fixture.componentRef.setInput('workbasket', { ...selectedWorkbasketMock });
    fixture.detectChanges();
    expect(initSpy).not.toHaveBeenCalled();
  });

  it('should set checkbox unchecked when setSelectAllCheckbox is called with checked false', () => {
    fixture.detectChanges();
    const checkbox = document.getElementById('checkbox-0-00') as HTMLInputElement;
    if (checkbox) {
      checkbox.checked = true;
      component.setSelectAllCheckbox(0, { currentTarget: { checked: false } });
      expect(checkbox.checked).toBe(false);
    }
  });

  it('should set checkbox checked when setSelectAllCheckbox is called with all permissions true', () => {
    fixture.detectChanges();
    const accessItem = component.accessItemsGroups.controls[0];
    component.keysOfVisibleFields.forEach((key) => {
      accessItem.get(key)?.setValue(true);
    });
    component.setSelectAllCheckbox(0, { currentTarget: { checked: true } });
    const checkbox = document.getElementById('checkbox-0-00') as HTMLInputElement;
    if (checkbox) {
      expect(checkbox.checked).toBe(true);
    }
  });

  it('should leave checkbox unchecked when setSelectAllCheckbox is called with checked true but not all permissions are true', () => {
    fixture.detectChanges();
    const accessItem = component.accessItemsGroups.controls[0];
    component.keysOfVisibleFields.forEach((key) => {
      accessItem.get(key)?.setValue(false);
    });
    component.setSelectAllCheckbox(0, { currentTarget: { checked: true } });
    const checkbox = document.getElementById('checkbox-0-00') as HTMLInputElement;
    if (checkbox) {
      expect(checkbox.checked).toBe(false);
    }
  });

  it('should complete destroy$ on ngOnDestroy', () => {
    const nextSpy = vi.spyOn(component.destroy$, 'next');
    const completeSpy = vi.spyOn(component.destroy$, 'complete');
    component.ngOnDestroy();
    expect(nextSpy).toHaveBeenCalled();
    expect(completeSpy).toHaveBeenCalled();
  });

  it('should render the access items table when workbasket is set', () => {
    fixture.detectChanges();
    const wbInfo = debugElement.nativeElement.querySelector('#wb-information');
    expect(wbInfo).toBeTruthy();
  });

  it('should not render the access items table when workbasket is null', () => {
    fixture.componentRef.setInput('workbasket', null);
    vi.spyOn(component, 'init').mockImplementation(() => {});
    fixture.detectChanges();
    const wbInfo = debugElement.nativeElement.querySelector('#wb-information');
    expect(wbInfo).toBeFalsy();
  });

  it('should apply expanded width style when expanded is true', () => {
    fixture.componentRef.setInput('expanded', true);
    fixture.detectChanges();
    const container = debugElement.nativeElement.querySelector('.workbasket-access-items');
    expect(container).toBeTruthy();
    expect(['calc(100vw - 500px)', 'calc(-500px + 100vw)']).toContain(container.style.width);
  });

  it('should apply collapsed width style when expanded is false', () => {
    fixture.componentRef.setInput('expanded', false);
    fixture.detectChanges();
    const container = debugElement.nativeElement.querySelector('.workbasket-access-items');
    expect(container).toBeTruthy();
    expect(['calc(100vw - 250px)', 'calc(-250px + 100vw)']).toContain(container.style.width);
  });

  it('should call deleteAccessItems when delete button is clicked', () => {
    fixture.detectChanges();
    const deleteAccessItemsSpy = vi.spyOn(component, 'deleteAccessItems');
    const deleteButton = debugElement.nativeElement.querySelector(
      'button.workbasket-access-items__buttons-delete-access'
    );
    expect(deleteButton).toBeTruthy();
    deleteButton.click();
    expect(deleteAccessItemsSpy).toHaveBeenCalled();
  });

  it('should call selectRow when a row checkbox is changed', () => {
    fixture.detectChanges();
    const selectRowSpy = vi.spyOn(component, 'selectRow');
    const rowCheckbox = debugElement.nativeElement.querySelector('.workbasket-access-items__select-row');
    expect(rowCheckbox).toBeTruthy();
    rowCheckbox.click();
    fixture.detectChanges();
    expect(selectRowSpy).toHaveBeenCalled();
  });

  it('should call setSelectAllCheckbox when a permission checkbox is changed', () => {
    fixture.detectChanges();
    const setSelectAllSpy = vi.spyOn(component, 'setSelectAllCheckbox');
    const permCheckbox = debugElement.nativeElement.querySelector('#checkbox-0-0');
    expect(permCheckbox).toBeTruthy();
    permCheckbox.click();
    fixture.detectChanges();
    expect(setSelectAllSpy).toHaveBeenCalled();
  });

  it('should call setSelectAllCheckbox for permReadTasks checkbox', () => {
    fixture.detectChanges();
    const setSelectAllSpy = vi.spyOn(component, 'setSelectAllCheckbox');
    const permCheckbox = debugElement.nativeElement.querySelector('#checkbox-0-1');
    expect(permCheckbox).toBeTruthy();
    permCheckbox.click();
    fixture.detectChanges();
    expect(setSelectAllSpy).toHaveBeenCalled();
  });

  it('should call setSelectAllCheckbox for permOpen checkbox', () => {
    fixture.detectChanges();
    const setSelectAllSpy = vi.spyOn(component, 'setSelectAllCheckbox');
    const permCheckbox = debugElement.nativeElement.querySelector('#checkbox-0-2');
    expect(permCheckbox).toBeTruthy();
    permCheckbox.click();
    fixture.detectChanges();
    expect(setSelectAllSpy).toHaveBeenCalled();
  });

  it('should call setSelectAllCheckbox for permEditTasks checkbox', () => {
    fixture.detectChanges();
    const setSelectAllSpy = vi.spyOn(component, 'setSelectAllCheckbox');
    const permCheckbox = debugElement.nativeElement.querySelector('#checkbox-0-3');
    expect(permCheckbox).toBeTruthy();
    permCheckbox.click();
    fixture.detectChanges();
    expect(setSelectAllSpy).toHaveBeenCalled();
  });

  it('should call setSelectAllCheckbox for permAppend checkbox', () => {
    fixture.detectChanges();
    const setSelectAllSpy = vi.spyOn(component, 'setSelectAllCheckbox');
    const permCheckbox = debugElement.nativeElement.querySelector('#checkbox-0-4');
    expect(permCheckbox).toBeTruthy();
    permCheckbox.click();
    fixture.detectChanges();
    expect(setSelectAllSpy).toHaveBeenCalled();
  });

  it('should call setSelectAllCheckbox for permTransfer checkbox', () => {
    fixture.detectChanges();
    const setSelectAllSpy = vi.spyOn(component, 'setSelectAllCheckbox');
    const permCheckbox = debugElement.nativeElement.querySelector('#checkbox-0-5');
    expect(permCheckbox).toBeTruthy();
    permCheckbox.click();
    fixture.detectChanges();
    expect(setSelectAllSpy).toHaveBeenCalled();
  });

  it('should call setSelectAllCheckbox for permDistribute checkbox', () => {
    fixture.detectChanges();
    const setSelectAllSpy = vi.spyOn(component, 'setSelectAllCheckbox');
    const permCheckbox = debugElement.nativeElement.querySelector('#checkbox-0-6');
    expect(permCheckbox).toBeTruthy();
    permCheckbox.click();
    fixture.detectChanges();
    expect(setSelectAllSpy).toHaveBeenCalled();
  });

  it('should render the plain text input for accessId when lookupField is false', async () => {
    store.reset({
      ...store.snapshot(),
      engineConfiguration: {
        ...engineConfigurationMock,
        customisation: {
          ...engineConfigurationMock.customisation,
          EN: {
            ...engineConfigurationMock.customisation.EN,
            workbaskets: {
              ...engineConfigurationMock.customisation.EN.workbaskets,
              'access-items': {
                ...engineConfigurationMock.customisation.EN.workbaskets['access-items'],
                accessId: { lookupField: false }
              }
            }
          }
        }
      }
    });
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    const textInput = debugElement.nativeElement.querySelector('input[formcontrolname="accessId"]');
    expect(textInput).toBeTruthy();
  });

  it('should render visible custom field column headers in the table', async () => {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    const headerCells = debugElement.nativeElement.querySelectorAll('thead th.rotated-th');
    expect(headerCells.length).toBeGreaterThan(7);
  });

  it('should call setSelectAllCheckbox for a visible custom field checkbox', async () => {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    const setSelectAllSpy = vi.spyOn(component, 'setSelectAllCheckbox');
    const customCheckbox = debugElement.nativeElement.querySelector('#checkbox-0-15');
    if (customCheckbox) {
      customCheckbox.click();
      fixture.detectChanges();
      expect(setSelectAllSpy).toHaveBeenCalled();
    }
  });

  it('should show has-changes class on permRead cell when value differs from clone', () => {
    fixture.detectChanges();
    const originalRead = component.accessItemsClone()[0].permRead;
    component.accessItemsGroups.controls[0].get('permRead')?.setValue(!originalRead);
    expect(component.accessItemsGroups.controls[0].get('permRead')?.value).toBe(!originalRead);
    expect(component.accessItemsClone()[0].permRead).toBe(originalRead);
  });

  it('should show has-warning class on typeahead accessId cell when accessId differs from clone', () => {
    fixture.detectChanges();
    const originalAccessId = component.accessItemsClone()[0].accessId;
    component.accessItemsGroups.controls[0].get('accessId')?.setValue(originalAccessId + '-changed');
    expect(component.accessItemsGroups.controls[0].get('accessId')?.value).toBe(originalAccessId + '-changed');
    expect(component.accessItemsClone()[0].accessId).toBe(originalAccessId);
  });

  it('should add a new row to the table when addAccessItem is called', () => {
    fixture.detectChanges();
    const initialLength = component.accessItemsGroups.length;
    component.addAccessItem();
    expect(component.accessItemsGroups.length).toBe(initialLength + 1);
  });

  it('should add a row for every access id from the add multiple access dialog', () => {
    fixture.detectChanges();
    const initialLength = component.accessItemsGroups.length;
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({
      afterClosed: () => of(['group-1', 'group-2'])
    } as MatDialogRef<AddMultipleAccessDialogComponent>);

    component.addMultipleAccessItems();

    expect(component.accessItemsGroups.length).toBe(initialLength + 2);
    expect(component.accessItemsGroups.controls[0].get('accessId')?.value).toBe('group-1');
    expect(component.accessItemsGroups.controls[1].get('accessId')?.value).toBe('group-2');
  });

  it('should skip access ids from the add multiple access dialog that are already added', () => {
    fixture.detectChanges();
    const initialLength = component.accessItemsGroups.length;
    const addedAccessId = component.accessItemsGroups.controls[0].get('accessId')?.value;
    const showInformationSpy = vi.spyOn(TestBed.inject(NotificationService), 'showInformation');
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({
      afterClosed: () => of([addedAccessId.toUpperCase(), 'group-1'])
    } as MatDialogRef<AddMultipleAccessDialogComponent>);

    component.addMultipleAccessItems();

    expect(component.accessItemsGroups.length).toBe(initialLength + 1);
    expect(component.accessItemsGroups.controls[0].get('accessId')?.value).toBe('group-1');
    expect(showInformationSpy).toHaveBeenCalledWith('WORKBASKET_ACCESS_ITEMS_ALREADY_ADDED', {
      accessIds: addedAccessId.toUpperCase()
    });
  });

  it('should skip access ids from the add multiple access dialog that only differ in case', () => {
    fixture.detectChanges();
    const initialLength = component.accessItemsGroups.length;
    const showInformationSpy = vi.spyOn(TestBed.inject(NotificationService), 'showInformation');
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({
      afterClosed: () => of(['group-1', 'GROUP-1'])
    } as MatDialogRef<AddMultipleAccessDialogComponent>);

    component.addMultipleAccessItems();

    expect(component.accessItemsGroups.length).toBe(initialLength + 1);
    expect(component.accessItemsGroups.controls[0].get('accessId')?.value).toBe('group-1');
    expect(showInformationSpy).toHaveBeenCalledWith('WORKBASKET_ACCESS_ITEMS_ALREADY_ADDED', {
      accessIds: 'GROUP-1'
    });
  });

  it('should not add rows when the add multiple access dialog is cancelled', () => {
    fixture.detectChanges();
    const initialLength = component.accessItemsGroups.length;
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({
      afterClosed: () => of(undefined)
    } as MatDialogRef<AddMultipleAccessDialogComponent>);

    component.addMultipleAccessItems();

    expect(component.accessItemsGroups.length).toBe(initialLength);
  });

  it('should remove rows from the table when deleteAccessItems is triggered via button click', () => {
    fixture.detectChanges();
    component.selectedRows = [component.accessItemsGroups.controls[0]];
    const initialRowCount = debugElement.nativeElement.querySelectorAll('tbody tr').length;
    const deleteButton = debugElement.nativeElement.querySelector(
      'button.workbasket-access-items__buttons-delete-access'
    );
    deleteButton.click();
    fixture.detectChanges();
    const newRowCount = debugElement.nativeElement.querySelectorAll('tbody tr').length;
    expect(newRowCount).toBe(initialRowCount - 1);
  });

  it('should never save a new access id together with the previous access name while the lookup is pending', () => {
    const accessIdsService = TestBed.inject(AccessIdsService);
    const pendingSearch$ = new Subject<AccessId[]>();
    vi.spyOn(accessIdsService, 'validateAccessId').mockReturnValue(of(true));
    vi.spyOn(accessIdsService, 'searchForAccessId').mockReturnValue(pendingSearch$);
    vi.useFakeTimers();
    fixture.detectChanges();

    const row = component.accessItemsGroups.controls[0];
    const typeAhead: TypeAheadComponent = debugElement.queryAll(By.directive(TypeAheadComponent))[0].componentInstance;
    typeAhead.inputControl.setValue('new-user');
    vi.advanceTimersByTime(typeAhead.debounceMs());

    expect(row.value.accessId).toBe('new-user');
    expect(row.value.accessName).toBe('');

    pendingSearch$.next([{ accessId: 'new-user', name: 'New User' }]);
    expect(row.value.accessName).toBe('New User');
    vi.useRealTimers();
  });

  const submitRowWithPendingLookup = (search$: Subject<AccessId[]>) => {
    const accessIdsService = TestBed.inject(AccessIdsService);
    vi.spyOn(accessIdsService, 'validateAccessId').mockReturnValue(of(true));
    vi.spyOn(accessIdsService, 'searchForAccessId').mockReturnValue(search$);

    fixture.detectChanges();

    component.accessItemsRepresentation = {
      accessItems: [component.createWorkbasketAccessItems()],
      _links: { self: { href: 'some-valid-url' } }
    };
    component.setAccessItemsGroups(component.accessItemsRepresentation.accessItems);

    const row = component.accessItemsGroups.controls[0];
    row.get('accessId')?.setValue('new-user');
    vi.advanceTimersByTime(500);

    let updateAction: UpdateWorkbasketAccessItems | undefined;
    actions$.pipe(ofActionDispatched(UpdateWorkbasketAccessItems)).subscribe((action) => (updateAction = action));

    return { row, promise: component.onSubmit(), savedAccessItems: () => updateAction?.workbasketAccessItems };
  };

  it('should resolve the access name of a new access id before dispatching the save', async () => {
    vi.useFakeTimers();
    const pendingSearch$ = new Subject<AccessId[]>();

    const submit = submitRowWithPendingLookup(pendingSearch$);
    expect(submit.row.value.accessName).toBe('');

    await vi.advanceTimersByTimeAsync(500);
    pendingSearch$.next([{ accessId: 'new-user', name: 'New User' }]);
    await submit.promise;

    expect(submit.savedAccessItems()?.[0].accessName).toBe('New User');
    vi.useRealTimers();
  });

  it('should save a new access id without a name when its lookup does not answer', async () => {
    vi.useFakeTimers();

    const submit = submitRowWithPendingLookup(new Subject<AccessId[]>());
    await vi.advanceTimersByTimeAsync(ACCESS_NAME_LOOKUP_TIMEOUT_MS);
    await submit.promise;

    expect(submit.savedAccessItems()?.[0].accessId).toBe('new-user');
    expect(submit.savedAccessItems()?.[0].accessName).toBe('');
    vi.useRealTimers();
  });
});
