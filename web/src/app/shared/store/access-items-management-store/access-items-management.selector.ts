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

import { Selector } from '@ngxs/store';
import { AccessItemsManagementState, AccessItemsManagementStateModel } from './access-items-management.state';
import { AccessId } from 'app/shared/models/access-id';
import { WorkbasketAccessItems } from 'app/shared/models/workbasket-access-items';

export class AccessItemsManagementSelector {
  @Selector([AccessItemsManagementState])
  static groups(state: AccessItemsManagementStateModel): AccessId[] {
    return state.groups;
  }

  @Selector([AccessItemsManagementState])
  static permissions(state: AccessItemsManagementStateModel): AccessId[] {
    return state.permissions;
  }

  @Selector([AccessItemsManagementState])
  static accessItems(state: AccessItemsManagementStateModel): WorkbasketAccessItems[] {
    return state.accessItemsResource?.accessItems ?? [];
  }
}
