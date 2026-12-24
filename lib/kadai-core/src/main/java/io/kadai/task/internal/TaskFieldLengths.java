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
import io.kadai.task.api.TaskCustomField;
import io.kadai.task.api.models.Attachment;
import io.kadai.task.api.models.ObjectReference;
import io.kadai.task.api.models.Task;
import io.kadai.task.api.models.TaskSummary;
import java.util.Map;

/** Checks the lengths of the fields of a task and of the objects stored with it. */
final class TaskFieldLengths {

  private TaskFieldLengths() {}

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
          validator.validate(objectReference, ObjectReferenceFieldLimit.values());
        }
      }
    }
    if (task.getAttachments() != null) {
      for (Attachment attachment : task.getAttachments()) {
        if (attachment != null) {
          validator.validate(attachment, AttachmentFieldLimit.values());
        }
      }
    }
  }

  /**
   * Checks only the fields stored in the task's own row, for updates that write only that row.
   *
   * @param validator the validator
   * @param task the task to check
   */
  static void validateTaskRow(FieldLengthValidator validator, TaskSummary task) {
    validator.validate(task, TaskFieldLimit.values());
  }

  /**
   * Checks the values of a bulk update of custom fields.
   *
   * @param validator the validator
   * @param customFields the new values of the custom fields
   */
  static void validateCustomFields(
      FieldLengthValidator validator, Map<TaskCustomField, String> customFields) {
    customFields.forEach(
        (customField, value) -> validator.validateValue(TaskFieldLimit.of(customField), value));
  }
}
