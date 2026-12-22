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

package io.kadai.task.internal;

import io.kadai.common.internal.FieldLimit;
import io.kadai.task.api.TaskCustomField;
import io.kadai.task.api.models.ObjectReference;
import io.kadai.task.api.models.TaskSummary;
import java.util.Optional;
import java.util.function.Function;

/**
 * The limits of the fields of tasks that clients can set, including the primary object reference.
 */
public enum TaskFieldLimit implements FieldLimit<TaskSummary> {
  EXTERNAL_ID(64, TaskSummary::getExternalId),
  NAME(255, TaskSummary::getName),
  DESCRIPTION(1024, TaskSummary::getDescription),
  NOTE(4096, TaskSummary::getNote),
  OWNER(32, TaskSummary::getOwner),
  BUSINESS_PROCESS_ID(128, TaskSummary::getBusinessProcessId),
  PARENT_BUSINESS_PROCESS_ID(128, TaskSummary::getParentBusinessProcessId),
  POR_COMPANY("primaryObjRef.company", 32, primaryObjRef(ObjectReference::getCompany)),
  POR_SYSTEM("primaryObjRef.system", 32, primaryObjRef(ObjectReference::getSystem)),
  POR_INSTANCE(
      "primaryObjRef.systemInstance", 32, primaryObjRef(ObjectReference::getSystemInstance)),
  POR_TYPE("primaryObjRef.type", 32, primaryObjRef(ObjectReference::getType)),
  POR_VALUE("primaryObjRef.value", 128, primaryObjRef(ObjectReference::getValue)),
  CUSTOM_1(TaskCustomField.CUSTOM_1),
  CUSTOM_2(TaskCustomField.CUSTOM_2),
  CUSTOM_3(TaskCustomField.CUSTOM_3),
  CUSTOM_4(TaskCustomField.CUSTOM_4),
  CUSTOM_5(TaskCustomField.CUSTOM_5),
  CUSTOM_6(TaskCustomField.CUSTOM_6),
  CUSTOM_7(TaskCustomField.CUSTOM_7),
  CUSTOM_8(TaskCustomField.CUSTOM_8),
  CUSTOM_9(TaskCustomField.CUSTOM_9),
  CUSTOM_10(TaskCustomField.CUSTOM_10),
  CUSTOM_11(TaskCustomField.CUSTOM_11),
  CUSTOM_12(TaskCustomField.CUSTOM_12),
  CUSTOM_13(TaskCustomField.CUSTOM_13),
  CUSTOM_14(TaskCustomField.CUSTOM_14),
  CUSTOM_15(TaskCustomField.CUSTOM_15),
  CUSTOM_16(TaskCustomField.CUSTOM_16);

  private final String field;
  private final int maxLength;
  private final Function<TaskSummary, String> getter;

  TaskFieldLimit(int maxLength, Function<TaskSummary, String> getter) {
    this(null, maxLength, getter);
  }

  TaskFieldLimit(String field, int maxLength, Function<TaskSummary, String> getter) {
    this.field = field;
    this.maxLength = maxLength;
    this.getter = getter;
  }

  TaskFieldLimit(TaskCustomField customField) {
    this(1023, object -> object.getCustomField(customField));
  }

  static TaskFieldLimit of(TaskCustomField customField) {
    return valueOf(customField.name());
  }

  @Override
  public String entity() {
    return "Task";
  }

  @Override
  public String table() {
    return "TASK";
  }

  @Override
  public String field() {
    return field != null ? field : FieldLimit.super.field();
  }

  @Override
  public int maxLength() {
    return maxLength;
  }

  @Override
  public String getValue(TaskSummary object) {
    return getter.apply(object);
  }

  private static Function<TaskSummary, String> primaryObjRef(
      Function<ObjectReference, String> getter) {
    return task -> Optional.ofNullable(task.getPrimaryObjRef()).map(getter).orElse(null);
  }
}
