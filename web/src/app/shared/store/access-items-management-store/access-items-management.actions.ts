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

import { AccessId } from 'app/shared/models/access-id';
import { Sorting, WorkbasketAccessItemQuerySortParameter } from 'app/shared/models/sorting';

export class SelectAccessId {
  static readonly type = '[Access Items Management] Select access ID';

  constructor(public accessIdDefinition: AccessId) {}
}

export class LoadAccessItemsForAccessId {
  static readonly type = '[Access Items Management] Load access items for access ID';

  constructor(
    public accessId: string,
    public sortParameter?: Sorting<WorkbasketAccessItemQuerySortParameter>
  ) {}
}

export class RemoveAccessItemsPermissions {
  static readonly type = "[Access Items Management] Remove access items' permissions";

  constructor(public accessId: string) {}
}
