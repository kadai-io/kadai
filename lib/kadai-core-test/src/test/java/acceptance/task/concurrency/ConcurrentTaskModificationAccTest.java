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

import static io.kadai.testapi.DefaultTestEntities.defaultTestClassification;
import static io.kadai.testapi.DefaultTestEntities.defaultTestObjectReference;
import static io.kadai.testapi.DefaultTestEntities.defaultTestWorkbasket;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.kadai.classification.api.ClassificationService;
import io.kadai.classification.api.models.ClassificationSummary;
import io.kadai.common.api.BulkOperationResults;
import io.kadai.common.api.KadaiEngine;
import io.kadai.common.api.exceptions.ConcurrencyException;
import io.kadai.common.api.exceptions.KadaiException;
import io.kadai.task.api.TaskService;
import io.kadai.task.api.TaskState;
import io.kadai.task.api.exceptions.InvalidTaskStateException;
import io.kadai.task.api.models.ObjectReference;
import io.kadai.task.api.models.Task;
import io.kadai.testapi.KadaiInject;
import io.kadai.testapi.KadaiIntegrationTest;
import io.kadai.testapi.builder.TaskBuilder;
import io.kadai.testapi.builder.WorkbasketAccessItemBuilder;
import io.kadai.testapi.security.WithAccessId;
import io.kadai.workbasket.api.WorkbasketPermission;
import io.kadai.workbasket.api.WorkbasketService;
import io.kadai.workbasket.api.models.WorkbasketSummary;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Acceptance tests for concurrent modifications of a Task while it is changed by operations other
 * than transfer, completion and claim (see {@link ConcurrentTransferAndCompleteAccTest}).
 *
 * <p>The competing modification is executed by {@link ConcurrentTaskUpdateInterferer} in a separate
 * transaction after the operation under test has read and validated the Task, but before it writes
 * the Task. The operation under test must neither overwrite the concurrent modification nor act on
 * its outdated view of the Task.
 */
@KadaiIntegrationTest
class ConcurrentTaskModificationAccTest {

  private static final String USER = "user-1-1";
  private static final Instant CLAIMED_AT = Instant.parse("2026-01-01T08:00:00Z");
  private static final int CONCURRENT_PRIORITY = 4711;
  private static final String CONCURRENT_CATEGORY = "CONCURRENT";

  @KadaiInject KadaiEngine kadaiEngine;
  @KadaiInject TaskService taskService;

  ClassificationSummary classification;
  WorkbasketSummary sourceWorkbasket;
  WorkbasketSummary destinationWorkbasket;
  ObjectReference objectReference;
  ConcurrentTaskUpdateInterferer interferer;

  @WithAccessId(user = "businessadmin")
  @BeforeAll
  void setup(ClassificationService classificationService, WorkbasketService workbasketService)
      throws Exception {
    classification = defaultTestClassification().buildAndStoreAsSummary(classificationService);
    sourceWorkbasket = defaultTestWorkbasket().buildAndStoreAsSummary(workbasketService);
    destinationWorkbasket = defaultTestWorkbasket().buildAndStoreAsSummary(workbasketService);
    for (WorkbasketSummary workbasket : List.of(sourceWorkbasket, destinationWorkbasket)) {
      WorkbasketAccessItemBuilder.newWorkbasketAccessItem()
          .workbasketId(workbasket.getId())
          .accessId(USER)
          .permission(WorkbasketPermission.READ)
          .permission(WorkbasketPermission.READTASKS)
          .permission(WorkbasketPermission.EDITTASKS)
          .permission(WorkbasketPermission.APPEND)
          .permission(WorkbasketPermission.TRANSFER)
          .buildAndStore(workbasketService);
    }
    objectReference = defaultTestObjectReference().build();
    interferer = ConcurrentTaskUpdateInterferer.registerOn(kadaiEngine);
  }

  @AfterEach
  void resetInterference() {
    interferer.disarm();
  }

  // region single Task writers vs. transfer and completion

  @WithAccessId(user = USER)
  @Test
  void should_NotUndoTransfer_When_TaskIsTransferredWhileItsClaimIsCancelled() throws Exception {
    Task task = createTask(TaskState.CLAIMED);
    transferConcurrently(task.getId());

    Task unclaimedTask = taskService.cancelClaim(task.getId());

    assertThat(interferer.getInterferenceCount()).isOne();
    Task persistedTask = taskService.getTask(task.getId());
    assertThat(persistedTask.getState()).isEqualTo(TaskState.READY);
    assertThat(persistedTask.getOwner()).isNull();
    assertThat(persistedTask.getWorkbasketSummary().getId())
        .isEqualTo(destinationWorkbasket.getId());
    assertThat(unclaimedTask.getModified()).isEqualTo(persistedTask.getModified());
  }

  @WithAccessId(user = USER)
  @Test
  void should_NotReopenTask_When_TaskIsCompletedWhileItsClaimIsCancelled() throws Exception {
    Task task = createTask(TaskState.CLAIMED);
    completeConcurrently(task.getId());

    ThrowingCallable call = () -> taskService.cancelClaim(task.getId());

    assertThatThrownBy(call).isInstanceOf(InvalidTaskStateException.class);
    assertThat(interferer.getInterferenceCount()).isOne();
    assertThat(taskService.getTask(task.getId()).getState()).isEqualTo(TaskState.COMPLETED);
  }

  @WithAccessId(user = USER)
  @Test
  void should_NotReopenTask_When_TaskIsCompletedWhileBeingCancelled() throws Exception {
    Task task = createTask(TaskState.CLAIMED);
    completeConcurrently(task.getId());

    ThrowingCallable call = () -> taskService.cancelTask(task.getId());

    assertThatThrownBy(call).isInstanceOf(InvalidTaskStateException.class);
    assertThat(interferer.getInterferenceCount()).isOne();
    assertThat(taskService.getTask(task.getId()).getState()).isEqualTo(TaskState.COMPLETED);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_TerminateTaskInNewWorkbasket_When_TaskIsTransferredWhileBeingTerminated()
      throws Exception {
    Task task = createTask(TaskState.CLAIMED);
    transferConcurrently(task.getId());

    Task terminatedTask = taskService.terminateTask(task.getId());

    assertThat(interferer.getInterferenceCount()).isOne();
    Task persistedTask = taskService.getTask(task.getId());
    assertThat(persistedTask.getState()).isEqualTo(TaskState.TERMINATED);
    assertThat(persistedTask.getWorkbasketSummary().getId())
        .isEqualTo(destinationWorkbasket.getId());
    assertThat(terminatedTask.getWorkbasketSummary().getId())
        .isEqualTo(destinationWorkbasket.getId());
  }

  @WithAccessId(user = "admin")
  @Test
  void should_NotReopenTask_When_TaskIsCompletedWhileBeingTerminatedInBulk() throws Exception {
    Task completedTask = createTask(TaskState.CLAIMED);
    Task otherTask = createTask(TaskState.CLAIMED);
    completeConcurrently(completedTask.getId());

    BulkOperationResults<String, KadaiException> result =
        taskService.forceTerminateTasks(List.of(completedTask.getId(), otherTask.getId()));

    assertThat(interferer.getInterferenceCount()).isOne();
    assertThat(result.getFailedIds()).containsExactly(completedTask.getId());
    assertThat(result.getErrorForId(completedTask.getId()))
        .isInstanceOf(InvalidTaskStateException.class);
    assertThat(taskService.getTask(completedTask.getId()).getState())
        .isEqualTo(TaskState.COMPLETED);
    assertThat(taskService.getTask(otherTask.getId()).getState())
        .isEqualTo(TaskState.TERMINATED);
  }

  @WithAccessId(user = USER)
  @Test
  void should_NotReopenTaskTwice_When_TaskIsReopenedWhileBeingReopened() throws Exception {
    Task task =
        createTaskBuilder(TaskState.COMPLETED)
            .owner(USER)
            .claimed(CLAIMED_AT)
            .completed(CLAIMED_AT.plusSeconds(60))
            .buildAndStore(taskService);
    interferer.interfereOnce(() -> taskService.reopen(task.getId()));

    ThrowingCallable call = () -> taskService.reopen(task.getId());

    assertThatThrownBy(call).isInstanceOf(InvalidTaskStateException.class);
    assertThat(interferer.getInterferenceCount()).isOne();
    Task persistedTask = taskService.getTask(task.getId());
    assertThat(persistedTask.getState()).isEqualTo(TaskState.CLAIMED);
    assertThat(persistedTask.getOwner()).isEqualTo("user-1-2");
  }

  @WithAccessId(user = USER)
  @Test
  void should_RejectUpdate_When_TaskIsTransferredWhileBeingUpdated() throws Exception {
    Task task = createTask(TaskState.READY);
    Task taskToUpdate = taskService.getTask(task.getId());
    taskToUpdate.setName("updated name");
    taskToUpdate.setNote("updated note");
    transferConcurrently(task.getId());

    ThrowingCallable call = () -> taskService.updateTask(taskToUpdate);

    assertThatThrownBy(call).isInstanceOf(ConcurrencyException.class);
    assertThat(interferer.getInterferenceCount()).isOne();
    Task persistedTask = taskService.getTask(task.getId());
    assertThat(persistedTask.getWorkbasketSummary().getId())
        .isEqualTo(destinationWorkbasket.getId());
    assertThat(persistedTask.getName()).isEqualTo(task.getName());
    assertThat(persistedTask.getNote()).isEqualTo(task.getNote());
  }

  @WithAccessId(user = USER)
  @Test
  void should_RejectReviewRequest_When_TaskIsTransferredWhileReviewIsRequested()
      throws Exception {
    Task task = createTask(TaskState.CLAIMED);
    transferConcurrently(task.getId());

    ThrowingCallable call = () -> taskService.requestReview(task.getId());

    assertThatThrownBy(call).isInstanceOf(InvalidTaskStateException.class);
    assertThat(interferer.getInterferenceCount()).isOne();
    Task persistedTask = taskService.getTask(task.getId());
    assertThat(persistedTask.getState()).isEqualTo(TaskState.READY);
    assertThat(persistedTask.getWorkbasketSummary().getId())
        .isEqualTo(destinationWorkbasket.getId());
  }

  @WithAccessId(user = USER)
  @Test
  void should_RejectChangeRequest_When_TaskIsTransferredWhileChangesAreRequested()
      throws Exception {
    Task task = createTask(TaskState.IN_REVIEW);
    transferConcurrently(task.getId());

    ThrowingCallable call = () -> taskService.requestChanges(task.getId());

    assertThatThrownBy(call).isInstanceOf(InvalidTaskStateException.class);
    assertThat(interferer.getInterferenceCount()).isOne();
    Task persistedTask = taskService.getTask(task.getId());
    assertThat(persistedTask.getState()).isEqualTo(TaskState.READY_FOR_REVIEW);
    assertThat(persistedTask.getWorkbasketSummary().getId())
        .isEqualTo(destinationWorkbasket.getId());
  }

  @WithAccessId(user = USER)
  @Test
  void should_KeepTransfer_When_TaskIsTransferredWhileBeingMarkedAsRead() throws Exception {
    Task task = createTask(TaskState.READY);
    transferConcurrently(task.getId());

    Task readTask = taskService.setTaskRead(task.getId(), true);

    assertThat(interferer.getInterferenceCount()).isOne();
    Task persistedTask = taskService.getTask(task.getId());
    assertThat(persistedTask.isRead()).isTrue();
    assertThat(persistedTask.getWorkbasketSummary().getId())
        .isEqualTo(destinationWorkbasket.getId());
    assertThat(readTask.getWorkbasketSummary().getId()).isEqualTo(destinationWorkbasket.getId());
    assertThat(readTask.getModified()).isEqualTo(persistedTask.getModified());
  }

  @WithAccessId(user = USER)
  @Test
  void should_NotSetOwner_When_TaskIsClaimedWhileItsOwnerIsSet() throws Exception {
    Task task = createTask(TaskState.READY);
    interferer.interfereOnce(() -> taskService.claim(task.getId()));

    BulkOperationResults<String, KadaiException> result =
        taskService.setOwnerOfTasks("user-1-3", List.of(task.getId()));

    assertThat(interferer.getInterferenceCount()).isOne();
    assertThat(result.getFailedIds()).containsExactly(task.getId());
    assertThat(result.getErrorForId(task.getId())).isInstanceOf(InvalidTaskStateException.class);
    Task persistedTask = taskService.getTask(task.getId());
    assertThat(persistedTask.getState()).isEqualTo(TaskState.CLAIMED);
    assertThat(persistedTask.getOwner()).isEqualTo("user-1-2");
  }

  // endregion

  // region columns which are changed without changing the modified timestamp

  @WithAccessId(user = USER)
  @Test
  void should_KeepConcurrentPriorityAndCategory_When_TaskIsCompleted() throws Exception {
    Task task = createTask(TaskState.CLAIMED);
    changePriorityAndCategoryConcurrently(task.getId());

    taskService.completeTask(task.getId());

    assertThat(interferer.getInterferenceCount()).isOne();
    assertPriorityAndCategoryAreKept(task.getId());
  }

  @WithAccessId(user = USER)
  @Test
  void should_KeepConcurrentPriorityAndCategory_When_TaskIsUpdated() throws Exception {
    Task task = createTask(TaskState.READY);
    Task taskToUpdate = taskService.getTask(task.getId());
    taskToUpdate.setName("updated name");
    changePriorityAndCategoryConcurrently(task.getId());

    taskService.updateTask(taskToUpdate);

    assertThat(interferer.getInterferenceCount()).isOne();
    Task persistedTask = assertPriorityAndCategoryAreKept(task.getId());
    assertThat(persistedTask.getName()).isEqualTo("updated name");
  }

  @WithAccessId(user = USER)
  @Test
  void should_KeepConcurrentPriorityAndCategory_When_TaskIsClaimedAndTransferred()
      throws Exception {
    Task task = createTask(TaskState.READY);
    changePriorityAndCategoryConcurrently(task.getId());
    taskService.claim(task.getId());
    assertThat(interferer.getInterferenceCount()).isOne();

    taskService.transfer(task.getId(), destinationWorkbasket.getId());

    assertPriorityAndCategoryAreKept(task.getId());
  }

  // endregion

  private Task assertPriorityAndCategoryAreKept(String taskId) throws Exception {
    Task persistedTask = taskService.getTask(taskId);
    assertThat(persistedTask.getPriority()).isEqualTo(CONCURRENT_PRIORITY);
    // the category of a Task is read from its Classification, but queried by the Task's column
    assertThat(
            taskService
                .createTaskQuery()
                .idIn(taskId)
                .classificationCategoryIn(CONCURRENT_CATEGORY)
                .count())
        .isOne();
    return persistedTask;
  }

  /**
   * Changes priority and classification category of the Task like the priority job and a change
   * of the category of a Classification do: without changing its modified timestamp.
   *
   * @param taskId the id of the Task to change
   */
  private void changePriorityAndCategoryConcurrently(String taskId) {
    interferer.interfereOnce(() -> {
      try (Connection connection =
          kadaiEngine.getConfiguration().getDataSource().getConnection()) {
        connection.setSchema(kadaiEngine.getConfiguration().getSchemaName());
        try (PreparedStatement statement =
            connection.prepareStatement(
                "UPDATE TASK SET PRIORITY = ?, CLASSIFICATION_CATEGORY = ? WHERE ID = ?")) {
          statement.setInt(1, CONCURRENT_PRIORITY);
          statement.setString(2, CONCURRENT_CATEGORY);
          statement.setString(3, taskId);
          assertThat(statement.executeUpdate()).isOne();
        }
        if (!connection.getAutoCommit()) {
          connection.commit();
        }
      }
    });
  }

  private Task createTask(TaskState state) throws Exception {
    TaskBuilder builder = createTaskBuilder(state);
    if (state.isClaimedState()) {
      builder.owner(USER).claimed(CLAIMED_AT);
    }
    return builder.buildAndStore(taskService);
  }

  private TaskBuilder createTaskBuilder(TaskState state) {
    return TaskBuilder.newTask()
        .classificationSummary(classification)
        .workbasketSummary(sourceWorkbasket)
        .primaryObjRef(objectReference)
        .state(state);
  }

  private void completeConcurrently(String taskId) {
    interferer.interfereOnce(() -> {
      BulkOperationResults<String, KadaiException> result =
          taskService.forceCompleteTasks(List.of(taskId));
      assertThat(result.containsErrors()).isFalse();
    });
  }

  private void transferConcurrently(String taskId) {
    interferer.interfereOnce(() -> taskService.transfer(taskId, destinationWorkbasket.getId()));
  }
}
