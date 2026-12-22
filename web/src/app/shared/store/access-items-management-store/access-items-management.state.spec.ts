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
import { NgxsModule, Store } from '@ngxs/store';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { firstValueFrom, Observable, of, Subject, throwError } from 'rxjs';
import { AccessItemsManagementState } from './access-items-management.state';
import {
  LoadAccessItemsForAccessId,
  RemoveAccessItemsPermissions,
  SelectAccessId
} from './access-items-management.actions';
import { AccessItemsManagementSelector } from './access-items-management.selector';
import { AccessIdsService } from 'app/shared/services/access-ids/access-ids.service';
import { NotificationService } from 'app/shared/services/notifications/notification.service';
import { RequestInProgressService } from 'app/shared/services/request-in-progress/request-in-progress.service';
import { AccessId } from 'app/shared/models/access-id';
import { WorkbasketAccessItemsRepresentation } from 'app/shared/models/workbasket-access-items-representation';
import { Direction, WorkbasketAccessItemQuerySortParameter } from 'app/shared/models/sorting';

describe('AccessItemsManagementState', () => {
  let store: Store;
  let accessIdsServiceMock: {
    getGroupsByAccessId: ReturnType<typeof vi.fn>;
    getPermissionsByAccessId: ReturnType<typeof vi.fn>;
    getAccessItems: ReturnType<typeof vi.fn>;
    removeAccessItemsPermissions: ReturnType<typeof vi.fn>;
  };
  let notificationServiceMock: {
    showError: ReturnType<typeof vi.fn>;
    showSuccess: ReturnType<typeof vi.fn>;
  };
  let requestInProgressServiceMock: {
    setRequestInProgress: ReturnType<typeof vi.fn>;
  };

  const mockGroups: AccessId[] = [
    { accessId: 'group1', name: 'Group One' },
    { accessId: 'group2', name: 'Group Two' }
  ];

  const mockPermissions: AccessId[] = [{ accessId: 'perm1', name: 'Permission One' }];

  const mockAccessItemsResource: WorkbasketAccessItemsRepresentation = {
    accessItems: [
      {
        accessId: 'user1',
        workbasketId: 'wb1',
        accessItemId: 'ai1',
        workbasketKey: 'key1',
        accessName: 'User One',
        permRead: true,
        permReadTasks: false,
        permEditTasks: false,
        permOpen: true,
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
      }
    ]
  };

  beforeEach(async () => {
    accessIdsServiceMock = {
      getGroupsByAccessId: vi.fn().mockReturnValue(of(mockGroups)),
      getPermissionsByAccessId: vi.fn().mockReturnValue(of(mockPermissions)),
      getAccessItems: vi.fn().mockReturnValue(of(mockAccessItemsResource)),
      removeAccessItemsPermissions: vi.fn().mockReturnValue(of(null))
    };

    notificationServiceMock = {
      showError: vi.fn(),
      showSuccess: vi.fn()
    };

    requestInProgressServiceMock = {
      setRequestInProgress: vi.fn()
    };

    await TestBed.configureTestingModule({
      imports: [NgxsModule.forRoot([AccessItemsManagementState])],
      providers: [
        { provide: AccessIdsService, useValue: accessIdsServiceMock },
        { provide: NotificationService, useValue: notificationServiceMock },
        { provide: RequestInProgressService, useValue: requestInProgressServiceMock }
      ]
    }).compileComponents();

    store = TestBed.inject(Store);
  });

  it('should initialize the state', () => {
    const state = store.snapshot().accessItemsManagement;
    expect(state).toBeDefined();
  });

  describe('SelectAccessId', () => {
    it('should set selectedAccessId in state', async () => {
      const accessId: AccessId = { accessId: 'user123', name: 'User 123' };

      await store.dispatch(new SelectAccessId(accessId)).toPromise();

      const state = store.snapshot().accessItemsManagement;
      expect(state.selectedAccessId).toEqual(accessId);
    });

    it('should replace existing selectedAccessId', async () => {
      const firstAccessId: AccessId = { accessId: 'user1', name: 'User 1' };
      const secondAccessId: AccessId = { accessId: 'user2', name: 'User 2' };

      await store.dispatch(new SelectAccessId(firstAccessId)).toPromise();
      await store.dispatch(new SelectAccessId(secondAccessId)).toPromise();

      const state = store.snapshot().accessItemsManagement;
      expect(state.selectedAccessId).toEqual(secondAccessId);
    });
  });

  describe('LoadAccessItemsForAccessId', () => {
    it('should query the access items of the access ID, its groups and its permissions in one request', async () => {
      const sort = { 'sort-by': WorkbasketAccessItemQuerySortParameter.ACCESS_ID, order: Direction.DESC };

      await firstValueFrom(store.dispatch(new LoadAccessItemsForAccessId('user1', sort)));

      expect(accessIdsServiceMock.getGroupsByAccessId).toHaveBeenCalledWith('user1');
      expect(accessIdsServiceMock.getPermissionsByAccessId).toHaveBeenCalledWith('user1');
      expect(accessIdsServiceMock.getAccessItems).toHaveBeenCalledTimes(1);
      expect(accessIdsServiceMock.getAccessItems).toHaveBeenCalledWith(
        { 'access-id': ['user1', 'group1', 'group2', 'perm1'] },
        sort
      );
    });

    it('should store the groups, the permissions and the access items', async () => {
      await firstValueFrom(store.dispatch(new LoadAccessItemsForAccessId('user1')));

      expect(store.selectSnapshot(AccessItemsManagementSelector.groups)).toEqual(mockGroups);
      expect(store.selectSnapshot(AccessItemsManagementSelector.permissions)).toEqual(mockPermissions);
      expect(store.selectSnapshot(AccessItemsManagementSelector.accessItems)).toEqual(
        mockAccessItemsResource.accessItems
      );
    });

    it('should leave out groups and permissions without an access ID', async () => {
      accessIdsServiceMock.getGroupsByAccessId.mockReturnValue(of([{ name: 'Group Without Id' }]));
      accessIdsServiceMock.getPermissionsByAccessId.mockReturnValue(of([]));

      await firstValueFrom(store.dispatch(new LoadAccessItemsForAccessId('user1')));

      expect(accessIdsServiceMock.getAccessItems).toHaveBeenCalledWith({ 'access-id': ['user1'] }, undefined);
    });

    it('should not show the results of a selection that was replaced by a newer one', async () => {
      const olderGroups = new Subject<AccessId[]>();
      accessIdsServiceMock.getGroupsByAccessId.mockReturnValueOnce(olderGroups);
      store.dispatch(new LoadAccessItemsForAccessId('older'));

      await firstValueFrom(store.dispatch(new LoadAccessItemsForAccessId('newer')));
      olderGroups.next([{ accessId: 'older-group', name: 'Older Group' }]);
      olderGroups.complete();

      expect(accessIdsServiceMock.getAccessItems).toHaveBeenCalledTimes(1);
      expect(accessIdsServiceMock.getAccessItems.mock.calls[0][0]['access-id'][0]).toBe('newer');
      expect(store.selectSnapshot(AccessItemsManagementSelector.groups)).toEqual(mockGroups);
    });

    it('should not query the access items when a lookup fails', async () => {
      accessIdsServiceMock.getPermissionsByAccessId.mockReturnValue(throwError(() => new Error('ldap down')));

      await expect(firstValueFrom(store.dispatch(new LoadAccessItemsForAccessId('user1')))).rejects.toThrow(
        'ldap down'
      );

      expect(accessIdsServiceMock.getAccessItems).not.toHaveBeenCalled();
    });
  });

  it('should have no access items before anything is loaded', () => {
    expect(store.selectSnapshot(AccessItemsManagementSelector.accessItems)).toEqual([]);
  });

  describe('RemoveAccessItemsPermissions', () => {
    it('should call accessIdsService.removeAccessItemsPermissions with the given accessId', async () => {
      await store.dispatch(new RemoveAccessItemsPermissions('user123')).toPromise();

      expect(accessIdsServiceMock.removeAccessItemsPermissions).toHaveBeenCalledWith('user123');
      expect(notificationServiceMock.showSuccess).toHaveBeenCalledWith('WORKBASKET_ACCESS_ITEM_REMOVE_PERMISSION', {
        accessId: 'user123'
      });
      expect(requestInProgressServiceMock.setRequestInProgress).toHaveBeenCalledWith(true);
      expect(requestInProgressServiceMock.setRequestInProgress).toHaveBeenCalledWith(false);
    });
  });

  describe('RemoveAccessItemsPermissions - error path', () => {
    it('should call setRequestInProgress(false) on error', async () => {
      accessIdsServiceMock.removeAccessItemsPermissions.mockReturnValue(
        new Observable((subscriber) => {
          subscriber.error(new Error('test error'));
        })
      );

      try {
        await store.dispatch(new RemoveAccessItemsPermissions('user123')).toPromise();
      } catch (e) {
        // error expected
      }

      expect(requestInProgressServiceMock.setRequestInProgress).toHaveBeenCalledWith(false);
    });
  });
});
