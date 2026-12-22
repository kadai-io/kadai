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
import io.kadai.task.api.models.TaskComment;
import java.util.function.Function;

/** The limits of the fields of task comments that clients can set. */
public enum TaskCommentFieldLimit implements FieldLimit<TaskComment> {
  TEXT_FIELD(1024, TaskComment::getTextField);

  private final int maxLength;
  private final Function<TaskComment, String> getter;

  TaskCommentFieldLimit(int maxLength, Function<TaskComment, String> getter) {
    this.maxLength = maxLength;
    this.getter = getter;
  }

  @Override
  public String entity() {
    return "TaskComment";
  }

  @Override
  public String table() {
    return "TASK_COMMENT";
  }

  @Override
  public int maxLength() {
    return maxLength;
  }

  @Override
  public String getValue(TaskComment object) {
    return getter.apply(object);
  }
}
