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

import io.kadai.common.internal.FieldLengthValidator;
import io.kadai.common.internal.FieldLimit;
import io.kadai.task.api.TaskCustomField;
import io.kadai.task.api.models.Attachment;
import io.kadai.task.api.models.AttachmentSummary;
import io.kadai.task.api.models.ObjectReference;
import io.kadai.task.api.models.Task;
import io.kadai.task.api.models.TaskComment;
import io.kadai.task.api.models.TaskSummary;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The maximum lengths of the fields of tasks, their object references and attachments, and task
 * comments that clients can set. They have to match the columns of the database schemas.
 */
public final class TaskFieldLimits {

  public static final String TASK_ENTITY = "Task";
  public static final String OBJECT_REFERENCE_ENTITY = "ObjectReference";
  public static final String ATTACHMENT_ENTITY = "Attachment";
  public static final String TASK_COMMENT_ENTITY = "TaskComment";

  public static final FieldLimit<String> OWNER = FieldLimit.ofValue("owner", "TASK.OWNER", 32);

  public static final Map<TaskCustomField, FieldLimit<TaskSummary>> CUSTOM_FIELDS =
      Collections.unmodifiableMap(customFieldLimits());

  public static final List<FieldLimit<TaskSummary>> TASK =
      Stream.concat(
              Stream.of(
                  FieldLimit.of("externalId", "TASK.EXTERNAL_ID", 64, TaskSummary::getExternalId),
                  FieldLimit.of("name", "TASK.NAME", 255, TaskSummary::getName),
                  FieldLimit.of(
                      "description", "TASK.DESCRIPTION", 1024, TaskSummary::getDescription),
                  FieldLimit.of("note", "TASK.NOTE", 4096, TaskSummary::getNote),
                  FieldLimit.of(
                      OWNER.field(), OWNER.column(), OWNER.maxLength(), TaskSummary::getOwner),
                  FieldLimit.of(
                      "businessProcessId",
                      "TASK.BUSINESS_PROCESS_ID",
                      128,
                      TaskSummary::getBusinessProcessId),
                  FieldLimit.of(
                      "parentBusinessProcessId",
                      "TASK.PARENT_BUSINESS_PROCESS_ID",
                      128,
                      TaskSummary::getParentBusinessProcessId)),
              CUSTOM_FIELDS.values().stream())
          .toList();

  public static final List<FieldLimit<ObjectReference>> PRIMARY_OBJECT_REFERENCE =
      List.of(
          FieldLimit.of(
              "primaryObjRef.company", "TASK.POR_COMPANY", 32, ObjectReference::getCompany),
          FieldLimit.of("primaryObjRef.system", "TASK.POR_SYSTEM", 32, ObjectReference::getSystem),
          FieldLimit.of(
              "primaryObjRef.systemInstance",
              "TASK.POR_INSTANCE",
              32,
              ObjectReference::getSystemInstance),
          FieldLimit.of("primaryObjRef.type", "TASK.POR_TYPE", 32, ObjectReference::getType),
          FieldLimit.of("primaryObjRef.value", "TASK.POR_VALUE", 128, ObjectReference::getValue));

  public static final List<FieldLimit<ObjectReference>> SECONDARY_OBJECT_REFERENCE =
      List.of(
          FieldLimit.of("id", "OBJECT_REFERENCE.ID", 40, ObjectReference::getId),
          FieldLimit.of("company", "OBJECT_REFERENCE.COMPANY", 32, ObjectReference::getCompany),
          FieldLimit.of("system", "OBJECT_REFERENCE.SYSTEM", 32, ObjectReference::getSystem),
          FieldLimit.of(
              "systemInstance",
              "OBJECT_REFERENCE.SYSTEM_INSTANCE",
              32,
              ObjectReference::getSystemInstance),
          FieldLimit.of("type", "OBJECT_REFERENCE.TYPE", 32, ObjectReference::getType),
          FieldLimit.of("value", "OBJECT_REFERENCE.VALUE", 128, ObjectReference::getValue));

  public static final List<FieldLimit<AttachmentSummary>> ATTACHMENT =
      List.of(
          FieldLimit.of("id", "ATTACHMENT.ID", 40, AttachmentSummary::getId),
          FieldLimit.of("channel", "ATTACHMENT.CHANNEL", 64, AttachmentSummary::getChannel));

  public static final List<FieldLimit<ObjectReference>> ATTACHMENT_OBJECT_REFERENCE =
      List.of(
          FieldLimit.of(
              "objectReference.company", "ATTACHMENT.REF_COMPANY", 32, ObjectReference::getCompany),
          FieldLimit.of(
              "objectReference.system", "ATTACHMENT.REF_SYSTEM", 32, ObjectReference::getSystem),
          FieldLimit.of(
              "objectReference.systemInstance",
              "ATTACHMENT.REF_INSTANCE",
              32,
              ObjectReference::getSystemInstance),
          FieldLimit.of(
              "objectReference.type", "ATTACHMENT.REF_TYPE", 32, ObjectReference::getType),
          FieldLimit.of(
              "objectReference.value", "ATTACHMENT.REF_VALUE", 128, ObjectReference::getValue));

  public static final FieldLimit<TaskComment> TASK_COMMENT_TEXT_FIELD =
      FieldLimit.of("textField", "TASK_COMMENT.TEXT_FIELD", 1024, TaskComment::getTextField);

  public static final List<FieldLimit<TaskComment>> TASK_COMMENT = List.of(TASK_COMMENT_TEXT_FIELD);

  private TaskFieldLimits() {}

  /**
   * Checks a task with its primary and secondary object references and its attachments.
   *
   * @param validator the validator
   * @param task the task to check
   */
  static void validate(FieldLengthValidator validator, Task task) {
    validateTaskRow(validator, task);
    if (task.getSecondaryObjectReferences() != null) {
      for (ObjectReference objectReference : task.getSecondaryObjectReferences()) {
        if (objectReference != null) {
          validator.validate(OBJECT_REFERENCE_ENTITY, objectReference, SECONDARY_OBJECT_REFERENCE);
        }
      }
    }
    if (task.getAttachments() != null) {
      for (Attachment attachment : task.getAttachments()) {
        if (attachment != null) {
          validateAttachment(validator, attachment);
        }
      }
    }
  }

  private static void validateAttachment(FieldLengthValidator validator, Attachment attachment) {
    validator.validate(ATTACHMENT_ENTITY, attachment, ATTACHMENT);
    ObjectReference objectReference = attachment.getObjectReference();
    if (objectReference != null) {
      validator.validate(ATTACHMENT_ENTITY, objectReference, ATTACHMENT_OBJECT_REFERENCE);
    }
  }

  /**
   * Checks only the fields stored in the task's own row, for updates that write only that row.
   *
   * @param validator the validator
   * @param task the task to check
   */
  static void validateTaskRow(FieldLengthValidator validator, TaskSummary task) {
    validator.validate(TASK_ENTITY, task, TASK);
    ObjectReference primaryObjRef = task.getPrimaryObjRef();
    if (primaryObjRef != null) {
      validator.validate(TASK_ENTITY, primaryObjRef, PRIMARY_OBJECT_REFERENCE);
    }
  }

  /**
   * Checks the values of a bulk update of custom fields.
   *
   * @param validator the validator
   * @param customFields the new values of the custom fields
   */
  static void validateCustomFields(
      FieldLengthValidator validator, Map<TaskCustomField, String> customFields) {
    customFields.forEach((customField, value) ->
        validator.validateValue(TASK_ENTITY, CUSTOM_FIELDS.get(customField), value));
  }

  private static Map<TaskCustomField, FieldLimit<TaskSummary>> customFieldLimits() {
    Map<TaskCustomField, FieldLimit<TaskSummary>> limits = new EnumMap<>(TaskCustomField.class);
    for (TaskCustomField customField : TaskCustomField.values()) {
      limits.put(
          customField,
          FieldLimit.of(
              customField.name().toLowerCase(Locale.ROOT).replace("_", ""),
              "TASK." + customField.name(),
              1023,
              task -> task.getCustomField(customField)));
    }
    return Collections.unmodifiableMap(limits);
  }
}
