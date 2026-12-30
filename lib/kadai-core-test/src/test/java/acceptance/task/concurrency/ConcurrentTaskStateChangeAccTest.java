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

import static acceptance.task.concurrency.ConcurrentTaskUpdateInterferer.CONCURRENT_USER;
import static io.kadai.testapi.DefaultTestEntities.defaultTestClassification;
import static io.kadai.testapi.DefaultTestEntities.defaultTestObjectReference;
import static io.kadai.testapi.DefaultTestEntities.defaultTestWorkbasket;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.kadai.classification.api.ClassificationService;
import io.kadai.classification.api.models.ClassificationSummary;
import io.kadai.common.api.BulkOperationResults;
import io.kadai.common.api.KadaiEngine;
import io.kadai.common.api.exceptions.KadaiException;
import io.kadai.spi.history.api.KadaiEventConsumer;
import io.kadai.spi.history.api.events.task.TaskTransferredEvent;
import io.kadai.task.api.TaskService;
import io.kadai.task.api.TaskState;
import io.kadai.task.api.exceptions.InvalidOwnerException;
import io.kadai.task.api.exceptions.InvalidTaskStateException;
import io.kadai.task.api.models.ObjectReference;
import io.kadai.task.api.models.Task;
import io.kadai.testapi.KadaiInject;
import io.kadai.testapi.KadaiIntegrationTest;
import io.kadai.testapi.WithServiceProvider;
import io.kadai.testapi.builder.TaskBuilder;
import io.kadai.testapi.builder.WorkbasketAccessItemBuilder;
import io.kadai.testapi.security.WithAccessId;
import io.kadai.workbasket.api.WorkbasketPermission;
import io.kadai.workbasket.api.WorkbasketService;
import io.kadai.workbasket.api.models.WorkbasketSummary;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Acceptance tests for state changes of a Task which is changed by someone else at the same time.
 *
 * <p>The other change is made by {@link ConcurrentTaskUpdateInterferer} after the operation under
 * test has read and checked the Task, but before it writes the Task.
 */
@KadaiIntegrationTest
@WithServiceProvider(
    serviceProviderInterface = KadaiEventConsumer.class,
    serviceProviders = ConcurrentTaskStateChangeAccTest.TransferEventRecorder.class)
class ConcurrentTaskStateChangeAccTest {

  private static final String USER = "user-1-1";

  @KadaiInject KadaiEngine kadaiEngine;
  @KadaiInject TaskService taskService;

  ClassificationSummary classification;
  WorkbasketSummary source;
  WorkbasketSummary destination;
  ObjectReference objectReference;
  ConcurrentTaskUpdateInterferer interferer;

  @WithAccessId(user = "businessadmin")
  @BeforeAll
  void setup(ClassificationService classificationService, WorkbasketService workbasketService)
      throws Exception {
    classification = defaultTestClassification().buildAndStoreAsSummary(classificationService);
    source = defaultTestWorkbasket().buildAndStoreAsSummary(workbasketService);
    destination = defaultTestWorkbasket().buildAndStoreAsSummary(workbasketService);
    for (WorkbasketSummary workbasket : List.of(source, destination)) {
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
  void reset() {
    interferer.disarm();
    TransferEventRecorder.TRANSFERRED_TASK_IDS.clear();
  }

  // region the Task is completed by someone else

  @WithAccessId(user = USER)
  @Test
  void should_NotReopenTask_When_TaskIsCompletedWhileBeingTransferred() throws Throwable {
    String taskId = createTask(TaskState.CLAIMED);
    interferer.interfereBeforeWrite(() -> taskService.forceCompleteTask(taskId));

    assertInvalidState(() -> taskService.transfer(taskId, destination.getId()));

    assertTask(taskId, TaskState.COMPLETED, CONCURRENT_USER, source);
    assertThat(TransferEventRecorder.TRANSFERRED_TASK_IDS).isEmpty();
  }

  @WithAccessId(user = USER)
  @Test
  void should_NotReopenTask_When_TaskIsCompletedWhileBeingTransferredInBulk() throws Throwable {
    String completedTaskId = createTask(TaskState.CLAIMED);
    String otherTaskId = createTask(TaskState.CLAIMED);
    interferer.interfereBeforeWrite(() -> taskService.forceCompleteTask(completedTaskId));

    BulkOperationResults<String, KadaiException> result =
        taskService.transferTasks(destination.getId(), List.of(completedTaskId, otherTaskId));

    assertOnlyError(result, completedTaskId, InvalidTaskStateException.class);
    assertTask(completedTaskId, TaskState.COMPLETED, CONCURRENT_USER, source);
    assertTask(otherTaskId, TaskState.READY, null, destination);
    assertThat(TransferEventRecorder.TRANSFERRED_TASK_IDS).containsExactly(otherTaskId);
  }

  @WithAccessId(user = USER)
  @Test
  void should_NotReopenTask_When_TaskIsCompletedWhileBeingClaimed() throws Throwable {
    String taskId = createTask(TaskState.READY);
    interferer.interfereBeforeWrite(() -> taskService.forceCompleteTask(taskId));

    assertInvalidState(() -> taskService.claim(taskId));

    assertTask(taskId, TaskState.COMPLETED, CONCURRENT_USER, source);
  }

  @WithAccessId(user = USER)
  @Test
  void should_NotReopenTask_When_TaskIsCompletedWhileItsClaimIsCancelled() throws Throwable {
    String taskId = createTask(TaskState.CLAIMED);
    interferer.interfereBeforeWrite(() -> taskService.forceCompleteTask(taskId));

    assertInvalidState(() -> taskService.cancelClaim(taskId));

    assertTask(taskId, TaskState.COMPLETED, CONCURRENT_USER, source);
  }

  @WithAccessId(user = USER)
  @Test
  void should_KeepTaskCompleted_When_TaskIsCompletedWhileBeingCancelled() throws Throwable {
    String taskId = createTask(TaskState.CLAIMED);
    interferer.interfereBeforeWrite(() -> taskService.forceCompleteTask(taskId));

    assertInvalidState(() -> taskService.cancelTask(taskId));

    assertTask(taskId, TaskState.COMPLETED, CONCURRENT_USER, source);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_KeepTaskCompleted_When_TaskIsCompletedWhileBeingTerminatedInBulk() throws Throwable {
    String completedTaskId = createTask(TaskState.CLAIMED);
    String otherTaskId = createTask(TaskState.CLAIMED);
    interferer.interfereBeforeWrite(() -> taskService.forceCompleteTask(completedTaskId));

    BulkOperationResults<String, KadaiException> result =
        taskService.forceTerminateTasks(List.of(completedTaskId, otherTaskId));

    assertOnlyError(result, completedTaskId, InvalidTaskStateException.class);
    assertTask(completedTaskId, TaskState.COMPLETED, CONCURRENT_USER, source);
    assertTask(otherTaskId, TaskState.TERMINATED, USER, source);
  }

  // endregion

  // region the Task is transferred by someone else

  @WithAccessId(user = USER)
  @Test
  void should_RejectCompletion_When_TaskIsTransferredWhileBeingCompleted() throws Throwable {
    String taskId = createTask(TaskState.CLAIMED);
    interferer.interfereBeforeWrite(() -> taskService.transfer(taskId, destination.getId()));

    assertInvalidState(() -> taskService.completeTask(taskId));

    assertTask(taskId, TaskState.READY, null, destination);
  }

  @WithAccessId(user = USER)
  @Test
  void should_RejectCompletion_When_TaskIsTransferredWhileBeingCompletedInBulk() throws Throwable {
    String taskId = createTask(TaskState.CLAIMED);
    interferer.interfereBeforeWrite(() -> taskService.transfer(taskId, destination.getId()));

    BulkOperationResults<String, KadaiException> result =
        taskService.completeTasks(List.of(taskId));

    assertOnlyError(result, taskId, InvalidTaskStateException.class);
    assertTask(taskId, TaskState.READY, null, destination);
  }

  @WithAccessId(user = USER)
  @Test
  void should_CompleteTaskInNewWorkbasket_When_TaskIsTransferredWhileBeingForceCompleted()
      throws Throwable {
    String taskId = createTask(TaskState.CLAIMED);
    interferer.interfereBeforeWrite(() -> taskService.transfer(taskId, destination.getId()));

    taskService.forceCompleteTask(taskId);

    assertTask(taskId, TaskState.COMPLETED, USER, destination);
  }

  @WithAccessId(user = USER)
  @Test
  void should_ClaimTaskInNewWorkbasket_When_TaskIsTransferredWhileBeingClaimed() throws Throwable {
    String taskId = createTask(TaskState.READY);
    interferer.interfereBeforeWrite(() -> taskService.transfer(taskId, destination.getId()));

    taskService.claim(taskId);

    assertTask(taskId, TaskState.CLAIMED, USER, destination);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_TerminateTaskInNewWorkbasket_When_TaskIsTransferredWhileBeingTerminated()
      throws Throwable {
    String taskId = createTask(TaskState.READY);
    interferer.interfereBeforeWrite(() -> taskService.transfer(taskId, destination.getId()));

    taskService.terminateTask(taskId);

    assertTask(taskId, TaskState.TERMINATED, null, destination);
  }

  @WithAccessId(user = USER)
  @Test
  void should_RejectReviewRequest_When_TaskIsTransferredWhileReviewIsRequested() throws Throwable {
    String taskId = createTask(TaskState.CLAIMED);
    interferer.interfereBeforeWrite(() -> taskService.transfer(taskId, destination.getId()));

    assertInvalidState(() -> taskService.requestReview(taskId));

    assertTask(taskId, TaskState.READY, null, destination);
  }

  @WithAccessId(user = USER)
  @Test
  void should_RejectChangeRequest_When_TaskIsTransferredWhileChangesAreRequested()
      throws Throwable {
    String taskId = createTask(TaskState.IN_REVIEW);
    interferer.interfereBeforeWrite(() -> taskService.transfer(taskId, destination.getId()));

    assertInvalidState(() -> taskService.requestChanges(taskId));

    assertTask(taskId, TaskState.READY_FOR_REVIEW, null, destination);
  }

  // endregion

  // region the Task is claimed, reopened or edited by someone else

  @WithAccessId(user = USER)
  @Test
  void should_NotStealClaim_When_TaskIsClaimedWhileBeingClaimed() throws Throwable {
    String taskId = createTask(TaskState.READY);
    interferer.interfereBeforeWrite(() -> taskService.claim(taskId));

    assertInvalidOwner(() -> taskService.claim(taskId));

    assertTask(taskId, TaskState.CLAIMED, CONCURRENT_USER, source);
  }

  @WithAccessId(user = USER)
  @Test
  void should_RejectCompletion_When_TaskIsClaimedBySomeoneElseWhileBeingCompleted()
      throws Throwable {
    String taskId = createTask(TaskState.CLAIMED);
    interferer.interfereBeforeWrite(() -> taskService.forceClaim(taskId));

    assertInvalidOwner(() -> taskService.completeTask(taskId));

    assertTask(taskId, TaskState.CLAIMED, CONCURRENT_USER, source);
  }

  @WithAccessId(user = USER)
  @Test
  void should_RejectCompletion_When_TaskIsClaimedBySomeoneElseWhileBeingCompletedInBulk()
      throws Throwable {
    String taskId = createTask(TaskState.CLAIMED);
    interferer.interfereBeforeWrite(() -> taskService.forceClaim(taskId));

    BulkOperationResults<String, KadaiException> result =
        taskService.completeTasks(List.of(taskId));

    assertOnlyError(result, taskId, InvalidOwnerException.class);
    assertTask(taskId, TaskState.CLAIMED, CONCURRENT_USER, source);
  }

  @WithAccessId(user = USER)
  @Test
  void should_KeepNewClaim_When_TaskIsClaimedBySomeoneElseWhileItsClaimIsCancelled()
      throws Throwable {
    String taskId = createTask(TaskState.CLAIMED);
    interferer.interfereBeforeWrite(() -> taskService.forceClaim(taskId));

    assertInvalidOwner(() -> taskService.cancelClaim(taskId));

    assertTask(taskId, TaskState.CLAIMED, CONCURRENT_USER, source);
  }

  @WithAccessId(user = USER)
  @Test
  void should_KeepNewClaim_When_TaskIsClaimedBySomeoneElseWhileReviewIsRequested()
      throws Throwable {
    String taskId = createTask(TaskState.CLAIMED);
    interferer.interfereBeforeWrite(() -> taskService.forceClaim(taskId));

    assertInvalidOwner(() -> taskService.requestReview(taskId));

    assertTask(taskId, TaskState.CLAIMED, CONCURRENT_USER, source);
  }

  @WithAccessId(user = USER)
  @Test
  void should_NotReopenTaskTwice_When_TaskIsReopenedWhileBeingReopened() throws Throwable {
    String taskId = createTask(TaskState.COMPLETED);
    interferer.interfereBeforeWrite(() -> taskService.reopen(taskId));

    assertInvalidState(() -> taskService.reopen(taskId));

    assertTask(taskId, TaskState.CLAIMED, CONCURRENT_USER, source);
  }

  @WithAccessId(user = USER)
  @Test
  void should_KeepEditedNote_When_TaskIsUpdatedWhileBeingClaimed() throws Throwable {
    String taskId = createTask(TaskState.READY);
    interferer.interfereBeforeWrite(() -> {
      Task task = taskService.getTask(taskId);
      task.setNote("edited");
      taskService.updateTask(task);
    });

    taskService.claim(taskId);

    assertTask(taskId, TaskState.CLAIMED, USER, source);
    assertThat(taskService.getTask(taskId).getNote()).isEqualTo("edited");
  }

  // endregion

  // region bulk operations lock their Tasks

  @WithAccessId(user = USER)
  @Test
  void should_BlockTransfer_When_TasksAreCompletedInBulk() throws Throwable {
    String taskId = createTask(TaskState.CLAIMED);
    interferer.interfereWhileTasksAreLocked(
        () -> taskService.transfer(taskId, destination.getId()));

    BulkOperationResults<String, KadaiException> result =
        taskService.completeTasks(List.of(taskId));

    assertThat(result.containsErrors()).isFalse();
    assertThatThrownBy(interferer::awaitInterference)
        .hasCauseInstanceOf(InvalidTaskStateException.class);
    assertTask(taskId, TaskState.COMPLETED, USER, source);
  }

  @WithAccessId(user = USER)
  @Test
  void should_BlockCompletion_When_TasksAreTransferredInBulk() throws Throwable {
    String taskId = createTask(TaskState.CLAIMED);
    interferer.interfereWhileTasksAreLocked(() -> taskService.completeTask(taskId));

    BulkOperationResults<String, KadaiException> result =
        taskService.transferTasks(destination.getId(), List.of(taskId));

    assertThat(result.containsErrors()).isFalse();
    assertThatThrownBy(interferer::awaitInterference)
        .hasCauseInstanceOf(InvalidTaskStateException.class);
    assertTask(taskId, TaskState.READY, null, destination);
  }

  // endregion

  @WithAccessId(user = USER)
  @Test
  void should_PublishOneTransferEventPerTask_When_TransferringTasksInDifferentStates()
      throws Exception {
    String readyTaskId = createTask(TaskState.READY);
    String readyForReviewTaskId = createTask(TaskState.READY_FOR_REVIEW);

    BulkOperationResults<String, KadaiException> result =
        taskService.transferTasks(destination.getId(), List.of(readyTaskId, readyForReviewTaskId));

    assertThat(result.containsErrors()).isFalse();
    assertThat(TransferEventRecorder.TRANSFERRED_TASK_IDS)
        .containsExactlyInAnyOrder(readyTaskId, readyForReviewTaskId);
  }

  private String createTask(TaskState state) throws Exception {
    TaskBuilder builder =
        TaskBuilder.newTask()
            .classificationSummary(classification)
            .workbasketSummary(source)
            .primaryObjRef(objectReference)
            .state(state);
    if (!state.in(TaskState.READY, TaskState.READY_FOR_REVIEW)) {
      builder.owner(USER).claimed(Instant.parse("2026-01-01T08:00:00Z"));
    }
    if (state.isEndState()) {
      builder.completed(Instant.parse("2026-01-01T09:00:00Z"));
    }
    return builder.buildAndStore(taskService).getId();
  }

  private void assertInvalidState(ThrowingCallable call) throws Throwable {
    assertThatThrownBy(call).isInstanceOf(InvalidTaskStateException.class);
    interferer.awaitInterference();
  }

  private void assertInvalidOwner(ThrowingCallable call) throws Throwable {
    assertThatThrownBy(call).isInstanceOf(InvalidOwnerException.class);
    interferer.awaitInterference();
  }

  private void assertOnlyError(
      BulkOperationResults<String, KadaiException> result,
      String taskId,
      Class<? extends KadaiException> errorClass) {
    assertThat(result.getFailedIds()).containsExactly(taskId);
    assertThat(result.getErrorForId(taskId)).isInstanceOf(errorClass);
  }

  private void assertTask(
      String taskId, TaskState state, String owner, WorkbasketSummary workbasket)
      throws Exception {
    Task task = taskService.getTask(taskId);
    assertThat(task.getState()).isEqualTo(state);
    assertThat(task.getOwner()).isEqualTo(owner);
    assertThat(task.getWorkbasketSummary().getId()).isEqualTo(workbasket.getId());
    assertThat(task.getCompleted() != null).isEqualTo(state.isEndState());
  }

  static class TransferEventRecorder implements KadaiEventConsumer<TaskTransferredEvent> {

    static final List<String> TRANSFERRED_TASK_IDS = new CopyOnWriteArrayList<>();

    @Override
    public void initialize(KadaiEngine kadaiEngine) {
      // nothing to initialize
    }

    @Override
    public void consume(TaskTransferredEvent event) {
      TRANSFERRED_TASK_IDS.add(event.getTaskId());
    }

    @Override
    public Class<TaskTransferredEvent> reify() {
      return TaskTransferredEvent.class;
    }
  }
}
