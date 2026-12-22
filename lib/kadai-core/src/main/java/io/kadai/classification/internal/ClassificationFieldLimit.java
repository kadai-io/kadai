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
import java.util.function.Function;

/** The limits of the fields of classifications that clients can set. */
public enum ClassificationFieldLimit implements FieldLimit<Classification> {
  KEY(32, Classification::getKey),
  PARENT_ID(40, Classification::getParentId),
  PARENT_KEY(32, Classification::getParentKey),
  CATEGORY(32, Classification::getCategory),
  TYPE(32, Classification::getType),
  DOMAIN(32, Classification::getDomain),
  NAME(255, Classification::getName),
  DESCRIPTION(255, Classification::getDescription),
  SERVICE_LEVEL(255, Classification::getServiceLevel),
  APPLICATION_ENTRY_POINT(511, Classification::getApplicationEntryPoint),
  CUSTOM_1(ClassificationCustomField.CUSTOM_1),
  CUSTOM_2(ClassificationCustomField.CUSTOM_2),
  CUSTOM_3(ClassificationCustomField.CUSTOM_3),
  CUSTOM_4(ClassificationCustomField.CUSTOM_4),
  CUSTOM_5(ClassificationCustomField.CUSTOM_5),
  CUSTOM_6(ClassificationCustomField.CUSTOM_6),
  CUSTOM_7(ClassificationCustomField.CUSTOM_7),
  CUSTOM_8(ClassificationCustomField.CUSTOM_8);

  private final int maxLength;
  private final Function<Classification, String> getter;

  ClassificationFieldLimit(int maxLength, Function<Classification, String> getter) {
    this.maxLength = maxLength;
    this.getter = getter;
  }

  ClassificationFieldLimit(ClassificationCustomField customField) {
    this(255, object -> object.getCustomField(customField));
  }

  @Override
  public String entity() {
    return "Classification";
  }

  @Override
  public String table() {
    return "CLASSIFICATION";
  }

  @Override
  public int maxLength() {
    return maxLength;
  }

  @Override
  public String getValue(Classification object) {
    return getter.apply(object);
  }
}
