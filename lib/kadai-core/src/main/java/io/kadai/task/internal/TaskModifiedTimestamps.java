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

import io.kadai.common.api.exceptions.ConcurrencyException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The {@linkplain io.kadai.task.api.models.TaskSummary#getModified() modified} timestamp of a Task
 * is used as optimistic lock: a write which depends on what was read before is only applied if the
 * Task has not been modified since it was read (a guarded write, see {@link
 * ExpectedTaskModification}). If it has been modified, the operation reads the Task again and
 * retries, up to {@link #MAX_UPDATE_ATTEMPTS} times.
 *
 * <p>Tasks hold their timestamps with millisecond precision, while the database may store values
 * with a higher precision. Therefore, a Task counts as unmodified as long as its persisted
 * timestamp lies within the same millisecond as the timestamp which was read, see {@link
 * #lowerBound(Instant)} and {@link #upperBound(Instant)}. To ensure that every write is detected by
 * guarded writes, every write of a Task sets a modified timestamp which is at least one millisecond
 * after the timestamp it replaces:
 *
 * <ul>
 *   <li>guarded writes use {@link #next(Instant, Instant)} with the timestamp which was read
 *   <li>writes which do not read the Task before let the database compute the timestamp, see
 *       {@link TaskMapper#SET_NEXT_MODIFIED}
 * </ul>
 *
 * <p>Some writers change single columns without changing the modified timestamp (e.g. the
 * priority job or the propagation of a changed classification category). Guarded writes do not
 * write these columns unless they change them, see {@link TaskMapper#updateIfUnmodified}.
 */
final class TaskModifiedTimestamps {

  /** The number of attempts of an operation before it gives up on concurrent modifications. */
  static final int MAX_UPDATE_ATTEMPTS = 3;

  /** The number of guarded updates which are sent to the database in one JDBC batch. */
  static final int GUARDED_UPDATE_BATCH_SIZE = 500;

  private static final Logger LOGGER = LoggerFactory.getLogger(TaskModifiedTimestamps.class);

  private TaskModifiedTimestamps() {}

  /**
   * Returns the modified timestamp to persist when replacing the given modified timestamp.
   *
   * @param now the current time
   * @param previousModified the modified timestamp which is replaced, may be null
   * @return the current time with millisecond precision, but at least one millisecond after the
   *     given modified timestamp
   */
  static Instant next(Instant now, Instant previousModified) {
    Instant next = now.truncatedTo(ChronoUnit.MILLIS);
    if (previousModified != null) {
      Instant earliest = upperBound(previousModified);
      if (next.isBefore(earliest)) {
        next = earliest;
      }
    }
    return next;
  }

  /**
   * Returns the inclusive lower bound of persisted timestamps which are considered equal to the
   * given modified timestamp.
   *
   * @param modified the modified timestamp which was read
   * @return the inclusive lower bound
   */
  static Instant lowerBound(Instant modified) {
    return modified.truncatedTo(ChronoUnit.MILLIS);
  }

  /**
   * Returns the exclusive upper bound of persisted timestamps which are considered equal to the
   * given modified timestamp.
   *
   * @param modified the modified timestamp which was read
   * @return the exclusive upper bound
   */
  static Instant upperBound(Instant modified) {
    return lowerBound(modified).plus(1, ChronoUnit.MILLIS);
  }

  /**
   * Called after a guarded write of a single Task failed because the Task was modified
   * concurrently. Gives up if this was the last attempt.
   *
   * @param taskId the id of the Task
   * @param attempt the number of the failed attempt, starting with 1
   * @param operation the operation which is retried, for logging
   * @throws ConcurrencyException if this was the last attempt
   */
  static void checkRetry(String taskId, int attempt, String operation)
      throws ConcurrencyException {
    if (attempt >= MAX_UPDATE_ATTEMPTS) {
      throw new ConcurrencyException(taskId);
    }
    LOGGER.debug("Task '{}' was modified concurrently. Retrying to {} it.", taskId, operation);
  }
}
