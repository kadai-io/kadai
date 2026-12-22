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
import io.kadai.workbasket.api.WorkbasketCustomField;
import io.kadai.workbasket.api.models.Workbasket;
import java.util.function.Function;

/** The limits of the fields of workbaskets that clients can set. */
public enum WorkbasketFieldLimit implements FieldLimit<Workbasket> {
  ID(40, Workbasket::getId),
  KEY(64, Workbasket::getKey),
  NAME(255, Workbasket::getName),
  DOMAIN(32, Workbasket::getDomain),
  DESCRIPTION(255, Workbasket::getDescription),
  OWNER(128, Workbasket::getOwner),
  ORG_LEVEL_1(255, Workbasket::getOrgLevel1),
  ORG_LEVEL_2(255, Workbasket::getOrgLevel2),
  ORG_LEVEL_3(255, Workbasket::getOrgLevel3),
  ORG_LEVEL_4(255, Workbasket::getOrgLevel4),
  CUSTOM_1(WorkbasketCustomField.CUSTOM_1),
  CUSTOM_2(WorkbasketCustomField.CUSTOM_2),
  CUSTOM_3(WorkbasketCustomField.CUSTOM_3),
  CUSTOM_4(WorkbasketCustomField.CUSTOM_4),
  CUSTOM_5(WorkbasketCustomField.CUSTOM_5),
  CUSTOM_6(WorkbasketCustomField.CUSTOM_6),
  CUSTOM_7(WorkbasketCustomField.CUSTOM_7),
  CUSTOM_8(WorkbasketCustomField.CUSTOM_8);

  private final int maxLength;
  private final Function<Workbasket, String> getter;

  WorkbasketFieldLimit(int maxLength, Function<Workbasket, String> getter) {
    this.maxLength = maxLength;
    this.getter = getter;
  }

  WorkbasketFieldLimit(WorkbasketCustomField customField) {
    this(255, object -> object.getCustomField(customField));
  }

  @Override
  public String entity() {
    return "Workbasket";
  }

  @Override
  public String table() {
    return "WORKBASKET";
  }

  @Override
  public int maxLength() {
    return maxLength;
  }

  @Override
  public String getValue(Workbasket object) {
    return getter.apply(object);
  }
}
