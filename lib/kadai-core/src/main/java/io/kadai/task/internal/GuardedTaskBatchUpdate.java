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

import io.kadai.common.api.exceptions.SystemException;
import io.kadai.common.internal.InternalKadaiEngine;
import io.kadai.common.internal.util.CollectionUtil;
import java.sql.Statement;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import org.apache.ibatis.executor.BatchResult;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.ExecutorType;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.defaults.DefaultSqlSession;
import org.apache.ibatis.transaction.managed.ManagedTransaction;

/**
 * Executes guarded updates of many single Tasks and reports which Tasks have actually been
 * updated.
 *
 * <p>Each Task is updated by its own statement, guarded by its own {@link
 * ExpectedTaskModification}. The statements are sent as JDBC batches on the connection (and
 * therefore in the transaction) of the current operation. The update count of each statement tells
 * whether the Task has been updated or whether it has been modified concurrently. Unlike reading
 * the Tasks again after a bulk update, this cannot be confused by later modifications.
 */
final class GuardedTaskBatchUpdate {

  private GuardedTaskBatchUpdate() {}

  /**
   * Executes one guarded update per item.
   *
   * @param kadaiEngine the engine whose connection is used
   * @param items the items to update, e.g. Tasks
   * @param guardedUpdate executes the guarded update of one item with the given mapper, the
   *     mapper method must take the {@link ExpectedTaskModification} as parameter "expected"
   * @param <T> the type of the items
   * @return the ids of the Tasks which were updated
   * @throws SystemException if the JDBC driver does not report update counts
   */
  static <T> Set<String> execute(
      InternalKadaiEngine kadaiEngine,
      List<T> items,
      BiConsumer<TaskMapper, T> guardedUpdate) {
    Set<String> updatedTaskIds = new HashSet<>();
    if (items.isEmpty()) {
      return updatedTaskIds;
    }
    Configuration configuration = kadaiEngine.getSqlSession().getConfiguration();
    // the connection of the current operation is used, but must neither be committed nor closed
    Executor executor =
        configuration.newExecutor(
            new ManagedTransaction(kadaiEngine.getConnection(), false), ExecutorType.BATCH);
    try (SqlSession batchSession = new DefaultSqlSession(configuration, executor, false)) {
      TaskMapper taskMapper = batchSession.getMapper(TaskMapper.class);
      for (List<T> batch :
          CollectionUtil.partitionBasedOnSize(
              items, TaskModifiedTimestamps.GUARDED_UPDATE_BATCH_SIZE)) {
        batch.forEach(item -> guardedUpdate.accept(taskMapper, item));
        for (BatchResult result : batchSession.flushStatements()) {
          collectUpdatedTaskIds(result, updatedTaskIds);
        }
      }
    } finally {
      // the regular session must not serve Tasks from its cache which were read before the update
      kadaiEngine.getSqlSession().clearCache();
    }
    return updatedTaskIds;
  }

  private static void collectUpdatedTaskIds(BatchResult result, Set<String> updatedTaskIds) {
    int[] updateCounts = result.getUpdateCounts();
    List<Object> parameters = result.getParameterObjects();
    for (int i = 0; i < updateCounts.length; i++) {
      if (updateCounts[i] == Statement.SUCCESS_NO_INFO) {
        throw new SystemException(
            "The JDBC driver did not report the update count of a guarded Task update");
      }
      if (updateCounts[i] > 0) {
        Map<?, ?> parameter = (Map<?, ?>) parameters.get(i);
        updatedTaskIds.add(((ExpectedTaskModification) parameter.get("expected")).getTaskId());
      }
    }
  }
}
