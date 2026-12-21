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

package io.kadai.classification.internal;

import io.kadai.classification.api.ClassificationCustomField;
import io.kadai.classification.api.models.Classification;
import io.kadai.common.internal.FieldLimit;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * The maximum lengths of the fields of classifications that clients can set. They have to match the
 * columns of the database schemas.
 */
public final class ClassificationFieldLimits {

  public static final String CLASSIFICATION_ENTITY = "Classification";

  public static final List<FieldLimit<Classification>> CLASSIFICATION =
      Stream.concat(
              Stream.of(
                  FieldLimit.of("key", "CLASSIFICATION.KEY", 32, Classification::getKey),
                  FieldLimit.of(
                      "parentId", "CLASSIFICATION.PARENT_ID", 40, Classification::getParentId),
                  FieldLimit.of(
                      "parentKey", "CLASSIFICATION.PARENT_KEY", 32, Classification::getParentKey),
                  FieldLimit.of(
                      "category", "CLASSIFICATION.CATEGORY", 32, Classification::getCategory),
                  FieldLimit.of("type", "CLASSIFICATION.TYPE", 32, Classification::getType),
                  FieldLimit.of("domain", "CLASSIFICATION.DOMAIN", 32, Classification::getDomain),
                  FieldLimit.of("name", "CLASSIFICATION.NAME", 255, Classification::getName),
                  FieldLimit.of(
                      "description",
                      "CLASSIFICATION.DESCRIPTION",
                      255,
                      Classification::getDescription),
                  FieldLimit.of(
                      "serviceLevel",
                      "CLASSIFICATION.SERVICE_LEVEL",
                      255,
                      Classification::getServiceLevel),
                  FieldLimit.of(
                      "applicationEntryPoint",
                      "CLASSIFICATION.APPLICATION_ENTRY_POINT",
                      511,
                      Classification::getApplicationEntryPoint)),
              Arrays.stream(ClassificationCustomField.values())
                  .map(customField ->
                      FieldLimit.<Classification>of(
                          customField.name().toLowerCase(Locale.ROOT).replace("_", ""),
                          "CLASSIFICATION." + customField.name(),
                          255,
                          classification -> classification.getCustomField(customField))))
          .toList();

  private ClassificationFieldLimits() {}
}
