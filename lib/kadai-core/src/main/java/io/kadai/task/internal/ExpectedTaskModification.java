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

import io.kadai.classification.api.models.ClassificationSummary;
import io.kadai.task.api.models.TaskSummary;
import java.time.Instant;
import java.util.Objects;

/**
 * The condition under which a guarded update may modify a Task: the Task must still have the
 * modified timestamp which was read before, see {@link TaskModifiedTimestamps}.
 *
 * <p>Additionally, it holds the values of the columns which some writers change without changing
 * the modified timestamp. A guarded update must only write them if it changes them, see {@link
 * TaskMapper#updateIfUnmodified}.
 */
public final class ExpectedTaskModification {

  private final String taskId;
  private final Instant modifiedFrom;
  private final Instant modifiedUntil;
  private final int priority;
  private final String classificationCategory;

  private ExpectedTaskModification(
      String taskId, Instant expectedModified, int priority, String classificationCategory) {
    this.taskId = taskId;
    if (expectedModified == null) {
      this.modifiedFrom = null;
      this.modifiedUntil = null;
    } else {
      this.modifiedFrom = TaskModifiedTimestamps.lowerBound(expectedModified);
      this.modifiedUntil = TaskModifiedTimestamps.upperBound(expectedModified);
    }
    this.priority = priority;
    this.classificationCategory = classificationCategory;
  }

  /**
   * Expects the given Task to be persisted as it was read.
   *
   * @param readTask the Task as it was read, before it is changed
   * @return the expected modification state of the Task
   */
  static ExpectedTaskModification of(TaskSummary readTask) {
    return new ExpectedTaskModification(
        readTask.getId(),
        readTask.getModified(),
        readTask.getPriority(),
        classificationCategory(readTask));
  }

  /**
   * Expects the Task with the given id to have the given modified timestamp.
   *
   * @param taskId the id of the Task
   * @param expectedModified the modified timestamp which was read, may be null
   * @return the expected modification state of the Task
   */
  static ExpectedTaskModification of(String taskId, Instant expectedModified) {
    return new ExpectedTaskModification(taskId, expectedModified, 0, null);
  }

  public String getTaskId() {
    return taskId;
  }

  /**
   * Returns the inclusive lower bound of the expected modified timestamp.
   *
   * @return the lower bound or null, if the Task is expected to have no modified timestamp
   */
  public Instant getModifiedFrom() {
    return modifiedFrom;
  }

  /**
   * Returns the exclusive upper bound of the expected modified timestamp.
   *
   * @return the upper bound or null, if the Task is expected to have no modified timestamp
   */
  public Instant getModifiedUntil() {
    return modifiedUntil;
  }

  boolean isPriorityChangedIn(TaskSummary task) {
    return task.getPriority() != priority;
  }

  boolean isClassificationCategoryChangedIn(TaskSummary task) {
    return !Objects.equals(classificationCategory(task), classificationCategory);
  }

  private static String classificationCategory(TaskSummary task) {
    ClassificationSummary classification = task.getClassificationSummary();
    return classification == null ? null : classification.getCategory();
  }

  @Override
  public String toString() {
    return "ExpectedTaskModification [taskId="
        + taskId
        + ", modifiedFrom="
        + modifiedFrom
        + ", modifiedUntil="
        + modifiedUntil
        + ", priority="
        + priority
        + ", classificationCategory="
        + classificationCategory
        + "]";
  }
}
