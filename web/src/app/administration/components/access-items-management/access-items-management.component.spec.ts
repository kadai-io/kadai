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
import { provideStore, Store } from '@ngxs/store';
import { of, Subject, throwError } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { AccessItemsManagementComponent } from './access-items-management.component';
import { EngineConfigurationState } from 'app/shared/store/engine-configuration-store/engine-configuration.state';
import { AccessItemsManagementState } from 'app/shared/store/access-items-management-store/access-items-management.state';
import { engineConfigurationMock } from 'app/shared/store/mock-data/mock-store';
import { AccessIdsService } from 'app/shared/services/access-ids/access-ids.service';
import { NotificationService } from 'app/shared/services/notifications/notification.service';
import { SvgIconRegistryService } from 'app/shared/components/svg-icon/svg-icon-registry.service';
import { By } from '@angular/platform-browser';
import { SortComponent } from 'app/shared/components/sort/sort.component';
import { TypeAheadComponent } from 'app/shared/components/type-ahead/type-ahead.component';
import { AccessId } from 'app/shared/models/access-id';
import { WorkbasketAccessItems } from 'app/shared/models/workbasket-access-items';
import { Direction, WorkbasketAccessItemQuerySortParameter } from 'app/shared/models/sorting';

const accessItem = (workbasketKey: string, accessName: string, permRead: boolean): WorkbasketAccessItems =>
  ({
    accessItemId: `AI:${workbasketKey}`,
    workbasketId: `WB:${workbasketKey}`,
    workbasketKey,
    accessId: accessName.toLowerCase(),
    accessName,
    permRead,
    permReadTasks: false,
    permOpen: false,
    permEditTasks: false,
    permAppend: false,
    permTransfer: false,
    permDistribute: false,
    permCustom1: false,
    permCustom2: false,
    permCustom3: false,
    permCustom4: false,
    permCustom5: false,
    permCustom6: false,
    permCustom7: false,
    permCustom8: false,
    permCustom9: false,
    permCustom10: false,
    permCustom11: false,
    permCustom12: false
  }) as WorkbasketAccessItems;

const user: AccessId = { accessId: 'user-1-1', name: 'Max Mustermann' };
const group: AccessId = { accessId: 'cn=group1,ou=groups', name: 'Group One' };
const permission: AccessId = { accessId: 'kadai:callcenter:ab:ab/a:callcenter', name: 'Callcenter' };

describe('AccessItemsManagementComponent', () => {
  let fixture: ComponentFixture<AccessItemsManagementComponent>;
  let component: AccessItemsManagementComponent;
  let accessIdsService: {
    getGroupsByAccessId: ReturnType<typeof vi.fn>;
    getPermissionsByAccessId: ReturnType<typeof vi.fn>;
    getAccessItems: ReturnType<typeof vi.fn>;
    removeAccessItemsPermissions: ReturnType<typeof vi.fn>;
  };
  const notificationService = {
    showDialog: vi.fn((key: string, variables: object, callback: () => void) => callback()),
    showSuccess: vi.fn()
  };

  const text = (): string => fixture.nativeElement.textContent;
  const rows = (): HTMLTableRowElement[] =>
    Array.from(fixture.nativeElement.querySelectorAll('.access-items__authorization-expansion-panel__content'));
  const select = (accessId: AccessId | null) =>
    fixture.debugElement.query(By.directive(TypeAheadComponent)).componentInstance.accessIdSelected.emit(accessId);
  const filterBy = async (control: 'workbasketKeyFilter' | 'accessIdFilter', value: string) => {
    const filterInput: HTMLInputElement = fixture.nativeElement.querySelector(`input[formControlName="${control}"]`);
    filterInput.value = value;
    filterInput.dispatchEvent(new Event('input'));
    filterInput.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter' }));
    await fixture.whenStable();
  };

  beforeEach(async () => {
    accessIdsService = {
      getGroupsByAccessId: vi.fn().mockReturnValue(of([group])),
      getPermissionsByAccessId: vi.fn().mockReturnValue(of([permission])),
      getAccessItems: vi.fn().mockReturnValue(
        of({
          accessItems: [accessItem('GPK_KSC', 'Max Mustermann', false), accessItem('TPK_VIP', 'Group One', true)]
        })
      ),
      removeAccessItemsPermissions: vi.fn().mockReturnValue(of(null))
    };
    notificationService.showDialog.mockClear();

    await TestBed.configureTestingModule({
      imports: [AccessItemsManagementComponent],
      providers: [
        provideStore([EngineConfigurationState, AccessItemsManagementState]),
        provideNoopAnimations(),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: SvgIconRegistryService, useValue: { loadSvg: () => of(null) } },
        { provide: AccessIdsService, useValue: accessIdsService },
        { provide: NotificationService, useValue: notificationService }
      ]
    })
      .overrideComponent(TypeAheadComponent, { set: { template: '', imports: [] } })
      .compileComponents();

    TestBed.inject(Store).reset({ ...TestBed.inject(Store).snapshot(), engineConfiguration: engineConfigurationMock });
    fixture = TestBed.createComponent(AccessItemsManagementComponent);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  afterEach(() => {
    fixture.destroy();
  });

  it('should ask for an access id before one is selected', () => {
    expect(text()).toContain('Select an access id');
    expect(fixture.nativeElement.querySelector('mat-expansion-panel')).toBeNull();
  });

  it('should load the access items of a selected access id with one request', async () => {
    select(user);
    await fixture.whenStable();

    expect(accessIdsService.getAccessItems).toHaveBeenCalledTimes(1);
    expect(accessIdsService.getAccessItems).toHaveBeenCalledWith(
      { 'access-id': [user.accessId, group.accessId, permission.accessId] },
      { 'sort-by': WorkbasketAccessItemQuerySortParameter.ACCESS_ID, order: Direction.DESC }
    );
    expect(text()).not.toContain('Select an access id');
    expect(text()).toContain(`Authorizations of ${user.accessId}`);
    expect(rows().map((row) => row.textContent)).toEqual([
      expect.stringContaining('GPK_KSC'),
      expect.stringContaining('TPK_VIP')
    ]);
  });

  it('should show the groups and the permissions of a selected access id', async () => {
    select(user);
    await fixture.whenStable();

    expect(text()).toContain('Group One');
    expect(text()).toContain(group.accessId);
    expect(text()).toContain('Callcenter');
    expect(text()).toContain(permission.accessId);
  });

  it('should tell when an access id has no groups and no permissions', async () => {
    accessIdsService.getGroupsByAccessId.mockReturnValue(of([]));
    accessIdsService.getPermissionsByAccessId.mockReturnValue(of([]));

    select(user);
    await fixture.whenStable();

    expect(text()).toContain('The user is not associated to any groups');
    expect(text()).toContain('The user is not associated to any permissions');
  });

  it('should not load again when the same access id is selected again', async () => {
    select(user);
    select({ ...user });
    await fixture.whenStable();

    expect(accessIdsService.getAccessItems).toHaveBeenCalledTimes(1);
  });

  it('should not show the access items of the previous access id while a newer one loads', async () => {
    select(user);
    await fixture.whenStable();
    accessIdsService.getGroupsByAccessId.mockReturnValue(new Subject<AccessId[]>());

    select(group);
    await fixture.whenStable();

    expect(text()).toContain(`Authorizations of ${group.accessId}`);
    expect(rows()).toHaveLength(0);
  });

  it('should show no rows when the access id has no access items', async () => {
    accessIdsService.getAccessItems.mockReturnValue(of({ accessItems: [] }));

    select(user);
    await fixture.whenStable();

    expect(rows()).toHaveLength(0);
  });

  it('should show no rows when loading the access items fails', async () => {
    accessIdsService.getAccessItems.mockReturnValue(throwError(() => new Error('backend down')));

    select(user);
    await fixture.whenStable();

    expect(text()).toContain(`Authorizations of ${user.accessId}`);
    expect(rows()).toHaveLength(0);
  });

  it('should hide the access items when the selection is cleared', async () => {
    select(user);
    await fixture.whenStable();

    select(null);
    await fixture.whenStable();

    expect(text()).toContain('Select an access id');
  });

  it('should filter the access items by workbasket key', async () => {
    select(user);
    await fixture.whenStable();

    await filterBy('workbasketKeyFilter', 'vip');

    expect(rows().map((row) => row.textContent)).toEqual([expect.stringContaining('TPK_VIP')]);
  });

  it('should filter the access items by name', async () => {
    select(user);
    await fixture.whenStable();

    await filterBy('accessIdFilter', 'muster');

    expect(rows().map((row) => row.textContent)).toEqual([expect.stringContaining('GPK_KSC')]);
  });

  it('should show the permissions of the filtered access item in its row', async () => {
    select(user);
    await fixture.whenStable();

    await filterBy('workbasketKeyFilter', 'TPK_VIP');

    const readCheckbox = rows()[0].querySelector('#checkbox-0-0 input') as HTMLInputElement;
    expect(readCheckbox.checked).toBe(true);
  });

  it('should show all access items again when the filter is cleared', async () => {
    select(user);
    await fixture.whenStable();
    await filterBy('workbasketKeyFilter', 'vip');

    component.clearFilter();
    await fixture.whenStable();

    expect(rows()).toHaveLength(2);
    expect(accessIdsService.getAccessItems).toHaveBeenCalledTimes(1);
  });

  it('should load the access items again in the new order when sorting', async () => {
    select(user);
    await fixture.whenStable();
    const sort = { 'sort-by': WorkbasketAccessItemQuerySortParameter.WORKBASKET_KEY, order: Direction.ASC };

    fixture.debugElement.query(By.directive(SortComponent)).componentInstance.performSorting.emit(sort);
    await fixture.whenStable();

    expect(accessIdsService.getAccessItems).toHaveBeenCalledTimes(2);
    expect(accessIdsService.getAccessItems).toHaveBeenLastCalledWith(expect.anything(), sort);
  });

  it('should not load anything when sorting without a selected access id', () => {
    component.sorting({ 'sort-by': WorkbasketAccessItemQuerySortParameter.WORKBASKET_KEY, order: Direction.ASC });

    expect(accessIdsService.getAccessItems).not.toHaveBeenCalled();
  });

  it('should revoke the access of the selected access id and load its access items again', async () => {
    select(user);
    await fixture.whenStable();

    (fixture.nativeElement.querySelector('.access-items__revoke-button') as HTMLButtonElement).click();
    await fixture.whenStable();

    expect(notificationService.showDialog).toHaveBeenCalledWith(
      'ACCESS_ITEM_MANAGEMENT_REVOKE_ACCESS',
      { accessId: user.accessId },
      expect.any(Function)
    );
    expect(accessIdsService.removeAccessItemsPermissions).toHaveBeenCalledWith(user.accessId);
    expect(accessIdsService.getAccessItems).toHaveBeenCalledTimes(2);
  });

  it('should not revoke anything without a selected access id', () => {
    component.revokeAccess();

    expect(accessIdsService.removeAccessItemsPermissions).not.toHaveBeenCalled();
  });
});
