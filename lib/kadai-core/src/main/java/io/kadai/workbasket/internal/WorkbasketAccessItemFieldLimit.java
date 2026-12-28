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

package io.kadai.workbasket.internal;

import io.kadai.common.internal.FieldLimit;
import io.kadai.common.internal.FieldLimitSpec;
import io.kadai.workbasket.api.models.WorkbasketAccessItem;
import java.util.function.Function;

/** The limits of the fields of workbasket access items that clients can set. */
public enum WorkbasketAccessItemFieldLimit implements FieldLimit<WorkbasketAccessItem> {
  ACCESS_ID(255, WorkbasketAccessItem::getAccessId),
  ACCESS_NAME(255, WorkbasketAccessItem::getAccessName);

  private final FieldLimitSpec<WorkbasketAccessItem> spec;

  WorkbasketAccessItemFieldLimit(int maxLength, Function<WorkbasketAccessItem, String> getter) {
    this.spec =
        new FieldLimitSpec<>(
            "WorkbasketAccessItem", "WORKBASKET_ACCESS_LIST", null, maxLength, getter);
  }

  @Override
  public FieldLimitSpec<WorkbasketAccessItem> spec() {
    return spec;
  }
}
