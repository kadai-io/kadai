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

package acceptance.task.concurrency;

import io.kadai.common.api.KadaiEngine;
import io.kadai.common.internal.KadaiEngineImpl;
import java.lang.reflect.Field;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.apache.ibatis.session.SqlSessionManager;

/**
 * Simulates someone else who changes a Task while another operation is in flight.
 *
 * <p>The given interference is executed once, by another user in a separate thread and therefore in
 * a separate transaction, right before the calling thread executes a certain statement of the
 * TaskMapper. This deterministically reproduces the race between two parallel operations.
 */
@Intercepts({
  @Signature(
      type = Executor.class,
      method = "update",
      args = {MappedStatement.class, Object.class}),
  @Signature(
      type = Executor.class,
      method = "query",
      args = {MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class})
})
class ConcurrentTaskUpdateInterferer implements Interceptor {

  static final String CONCURRENT_USER = "user-1-2";

  private static final String TASK_MAPPER_PREFIX = "io.kadai.task.internal.TaskMapper.";
  private static final String LOCK_STATEMENT = TASK_MAPPER_PREFIX + "lockTasks";
  private static final long BLOCKED_AFTER_MILLIS = 300;

  private final KadaiEngine kadaiEngine;
  private volatile Interference interference;
  private volatile Thread interferedThread;
  private volatile boolean tasksAreLocked;
  private volatile CompletableFuture<Void> result;

  private ConcurrentTaskUpdateInterferer(KadaiEngine kadaiEngine) {
    this.kadaiEngine = kadaiEngine;
  }

  static ConcurrentTaskUpdateInterferer registerOn(KadaiEngine kadaiEngine)
      throws ReflectiveOperationException {
    ConcurrentTaskUpdateInterferer interferer = new ConcurrentTaskUpdateInterferer(kadaiEngine);
    Field sessionManagerField = KadaiEngineImpl.class.getDeclaredField("sessionManager");
    sessionManagerField.setAccessible(true);
    SqlSessionManager sessionManager = (SqlSessionManager) sessionManagerField.get(kadaiEngine);
    sessionManager.getConfiguration().addInterceptor(interferer);
    return interferer;
  }

  /**
   * Executes and commits the interference before the calling thread writes (or locks) Tasks for the
   * first time. An operation which reads the Tasks before that has an outdated view of them then.
   *
   * @param interference the concurrent change
   */
  void interfereBeforeWrite(Interference interference) {
    arm(interference, false);
  }

  /**
   * Starts the interference before the calling thread writes Tasks for the first time, i.e. after
   * it has locked them. Thus, the interference is expected to wait for the operation under test.
   *
   * @param interference the concurrent change
   */
  void interfereWhileTasksAreLocked(Interference interference) {
    arm(interference, true);
  }

  void disarm() {
    interferedThread = null;
    result = null;
  }

  void awaitInterference() throws Throwable {
    if (result == null) {
      throw new AssertionError("The Task was not changed concurrently");
    }
    try {
      result.get(30, TimeUnit.SECONDS);
    } catch (ExecutionException e) {
      throw e.getCause();
    }
  }

  @Override
  public Object intercept(Invocation invocation) throws Throwable {
    if (Thread.currentThread() == interferedThread
        && isInterferedStatement((MappedStatement) invocation.getArgs()[0])) {
      interferedThread = null;
      result = CompletableFuture.runAsync(this::interfere, task -> new Thread(task).start());
      if (tasksAreLocked) {
        waitUntilInterferenceIsBlocked();
      } else {
        awaitInterference();
      }
    }
    return invocation.proceed();
  }

  private void arm(Interference interference, boolean tasksAreLocked) {
    this.interference = interference;
    this.tasksAreLocked = tasksAreLocked;
    this.result = null;
    this.interferedThread = Thread.currentThread();
  }

  private boolean isInterferedStatement(MappedStatement statement) {
    return statement.getId().startsWith(TASK_MAPPER_PREFIX)
            && statement.getSqlCommandType() == SqlCommandType.UPDATE
        || !tasksAreLocked && statement.getId().equals(LOCK_STATEMENT);
  }

  private void waitUntilInterferenceIsBlocked() throws InterruptedException {
    try {
      result.get(BLOCKED_AFTER_MILLIS, TimeUnit.MILLISECONDS);
    } catch (TimeoutException | ExecutionException e) {
      // blocked by the lock or failed, which is reported by awaitInterference()
    }
  }

  private void interfere() {
    kadaiEngine.runAsAdmin(
        () -> {
          try {
            interference.run();
            return null;
          } catch (Exception e) {
            throw new IllegalStateException(e);
          }
        },
        CONCURRENT_USER);
  }

  /** A change which is made concurrently to the operation under test. */
  @FunctionalInterface
  interface Interference {
    void run() throws Exception;
  }
}
