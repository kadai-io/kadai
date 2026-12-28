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

import { Action, NgxsAfterBootstrap, State, StateContext } from '@ngxs/store';
import {
  LoadAccessItemsForAccessId,
  RemoveAccessItemsPermissions,
  SelectAccessId
} from './access-items-management.actions';
import { forkJoin, Observable, of } from 'rxjs';
import { AccessIdsService } from 'app/shared/services/access-ids/access-ids.service';
import { switchMap, take, tap } from 'rxjs/operators';
import { AccessId } from 'app/shared/models/access-id';
import { NotificationService } from 'app/shared/services/notifications/notification.service';
import { WorkbasketAccessItemsRepresentation } from 'app/shared/models/workbasket-access-items-representation';
import { RequestInProgressService } from 'app/shared/services/request-in-progress/request-in-progress.service';
import { inject, Injectable } from '@angular/core';

class InitializeStore {
  static readonly type = '[Access Items Management] Initializing state';
}

@Injectable({
  providedIn: 'root'
})
@State<AccessItemsManagementStateModel>({ name: 'accessItemsManagement' })
export class AccessItemsManagementState implements NgxsAfterBootstrap {
  private accessIdsService = inject(AccessIdsService);
  private notificationService = inject(NotificationService);
  private requestInProgressService = inject(RequestInProgressService);

  @Action(SelectAccessId)
  selectAccessId(ctx: StateContext<AccessItemsManagementStateModel>, action: SelectAccessId): Observable<null> {
    const selectedAccessId = action.accessIdDefinition;
    ctx.patchState({
      selectedAccessId
    });
    return of(null);
  }

  // a newer selection cancels the running one, so its results never replace the newer ones
  @Action(LoadAccessItemsForAccessId, { cancelUncompleted: true })
  loadAccessItemsForAccessId(
    ctx: StateContext<AccessItemsManagementStateModel>,
    action: LoadAccessItemsForAccessId
  ): Observable<WorkbasketAccessItemsRepresentation> {
    return forkJoin([
      this.accessIdsService.getGroupsByAccessId(action.accessId).pipe(take(1)),
      this.accessIdsService.getPermissionsByAccessId(action.accessId).pipe(take(1))
    ]).pipe(
      tap(([groups, permissions]) => ctx.patchState({ groups, permissions })),
      switchMap(([groups, permissions]) =>
        this.accessIdsService.getAccessItems(
          { 'access-id': [action.accessId, ...accessIdsOf(groups), ...accessIdsOf(permissions)] },
          action.sortParameter
        )
      ),
      take(1),
      tap((accessItemsResource) => ctx.patchState({ accessItemsResource }))
    );
  }

  @Action(RemoveAccessItemsPermissions)
  removeAccessItemsPermissions(
    ctx: StateContext<AccessItemsManagementStateModel>,
    action: RemoveAccessItemsPermissions
  ): Observable<WorkbasketAccessItemsRepresentation> {
    this.requestInProgressService.setRequestInProgress(true);
    return this.accessIdsService.removeAccessItemsPermissions(action.accessId).pipe(
      take(1),
      tap(
        () => {
          this.requestInProgressService.setRequestInProgress(false);
          this.notificationService.showSuccess('WORKBASKET_ACCESS_ITEM_REMOVE_PERMISSION', {
            accessId: action.accessId
          });
        },
        () => {
          this.requestInProgressService.setRequestInProgress(false);
        }
      )
    );
  }

  ngxsAfterBootstrap(ctx?: StateContext<AccessItemsManagementStateModel>): void {
    ctx?.dispatch(new InitializeStore());
  }
}

function accessIdsOf(accessIds: AccessId[]): string[] {
  return accessIds.map((accessId) => accessId.accessId).filter((id): id is string => !!id);
}

export interface AccessItemsManagementStateModel {
  accessItemsResource: WorkbasketAccessItemsRepresentation;
  selectedAccessId: AccessId;
  groups: AccessId[];
  permissions: AccessId[];
}
