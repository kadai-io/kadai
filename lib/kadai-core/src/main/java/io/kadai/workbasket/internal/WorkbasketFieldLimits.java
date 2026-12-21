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
import io.kadai.workbasket.api.models.WorkbasketAccessItem;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * The maximum lengths of the fields of workbaskets and workbasket access items that clients can
 * set. They have to match the columns of the database schemas.
 */
public final class WorkbasketFieldLimits {

  public static final String WORKBASKET_ENTITY = "Workbasket";
  public static final String WORKBASKET_ACCESS_ITEM_ENTITY = "WorkbasketAccessItem";

  public static final List<FieldLimit<Workbasket>> WORKBASKET =
      Stream.concat(
              Stream.of(
                  FieldLimit.of("id", "WORKBASKET.ID", 40, Workbasket::getId),
                  FieldLimit.of("key", "WORKBASKET.KEY", 64, Workbasket::getKey),
                  FieldLimit.of("name", "WORKBASKET.NAME", 255, Workbasket::getName),
                  FieldLimit.of("domain", "WORKBASKET.DOMAIN", 32, Workbasket::getDomain),
                  FieldLimit.of(
                      "description", "WORKBASKET.DESCRIPTION", 255, Workbasket::getDescription),
                  FieldLimit.of("owner", "WORKBASKET.OWNER", 128, Workbasket::getOwner),
                  FieldLimit.of(
                      "orgLevel1", "WORKBASKET.ORG_LEVEL_1", 255, Workbasket::getOrgLevel1),
                  FieldLimit.of(
                      "orgLevel2", "WORKBASKET.ORG_LEVEL_2", 255, Workbasket::getOrgLevel2),
                  FieldLimit.of(
                      "orgLevel3", "WORKBASKET.ORG_LEVEL_3", 255, Workbasket::getOrgLevel3),
                  FieldLimit.of(
                      "orgLevel4", "WORKBASKET.ORG_LEVEL_4", 255, Workbasket::getOrgLevel4)),
              Arrays.stream(WorkbasketCustomField.values())
                  .map(customField ->
                      FieldLimit.<Workbasket>of(
                          customField.name().toLowerCase(Locale.ROOT).replace("_", ""),
                          "WORKBASKET." + customField.name(),
                          255,
                          workbasket -> workbasket.getCustomField(customField))))
          .toList();

  public static final List<FieldLimit<WorkbasketAccessItem>> WORKBASKET_ACCESS_ITEM =
      List.of(
          FieldLimit.of(
              "accessId",
              "WORKBASKET_ACCESS_LIST.ACCESS_ID",
              255,
              WorkbasketAccessItem::getAccessId),
          FieldLimit.of(
              "accessName",
              "WORKBASKET_ACCESS_LIST.ACCESS_NAME",
              255,
              WorkbasketAccessItem::getAccessName));

  private WorkbasketFieldLimits() {}
}
