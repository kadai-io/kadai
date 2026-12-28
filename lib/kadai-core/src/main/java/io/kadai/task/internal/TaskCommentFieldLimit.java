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
import io.kadai.common.internal.FieldLimitSpec;
import io.kadai.task.api.models.TaskComment;
import java.util.function.Function;

/** The limits of the fields of task comments that clients can set. */
public enum TaskCommentFieldLimit implements FieldLimit<TaskComment> {
  TEXT_FIELD(1024, TaskComment::getTextField);

  private final FieldLimitSpec<TaskComment> spec;

  TaskCommentFieldLimit(int maxLength, Function<TaskComment, String> getter) {
    this.spec = new FieldLimitSpec<>("TaskComment", "TASK_COMMENT", null, maxLength, getter);
  }

  @Override
  public FieldLimitSpec<TaskComment> spec() {
    return spec;
  }
}
