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

import io.kadai.classification.api.ClassificationService;
import io.kadai.classification.api.models.ClassificationSummary;
import io.kadai.common.api.BulkOperationResults;
import io.kadai.common.api.exceptions.KadaiException;
import io.kadai.task.api.TaskCustomField;
import io.kadai.task.api.TaskService;
import io.kadai.task.api.TaskState;
import io.kadai.task.api.models.ObjectReference;
import io.kadai.task.api.models.Task;
import io.kadai.task.api.models.TaskComment;
import io.kadai.testapi.KadaiInject;
import io.kadai.testapi.KadaiIntegrationTest;
import io.kadai.testapi.builder.TaskBuilder;
import io.kadai.testapi.builder.TaskCommentBuilder;
import io.kadai.testapi.builder.WorkbasketAccessItemBuilder;
import io.kadai.testapi.security.WithAccessId;
import io.kadai.workbasket.api.WorkbasketPermission;
import io.kadai.workbasket.api.WorkbasketService;
import io.kadai.workbasket.api.models.WorkbasketSummary;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Acceptance tests for the modified timestamp of Tasks, which guarded updates rely on to detect
 * concurrent modifications.
 *
 * <p>Every write to a Task must move its modified timestamp forward by at least one millisecond,
 * even if the current time is not after the persisted modified timestamp (e.g. because the Task
 * has been modified twice within the same millisecond). The tests simulate this by creating Tasks
 * whose modified timestamp lies in the future.
 */
@KadaiIntegrationTest
class TaskModifiedTimestampAccTest {

  private static final String USER = "user-1-1";

  @KadaiInject TaskService taskService;

  ClassificationSummary classification;
  WorkbasketSummary sourceWorkbasket;
  WorkbasketSummary destinationWorkbasket;
  ObjectReference objectReference;
  Instant future;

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
    future = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MILLIS);
  }

  // region writers which do not read the Task before

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForward_When_SettingTaskRead() throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.READY);

    Task readTask = taskService.setTaskRead(task.getId(), true);

    assertModifiedMovedForward(task.getId());
    assertThat(readTask.isRead()).isTrue();
    assertThat(readTask.getModified()).isEqualTo(future.plusMillis(1));
  }

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForward_When_CreatingTaskComment() throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.READY);

    TaskCommentBuilder.newTaskComment()
        .taskId(task.getId())
        .textField("comment")
        .buildAndStore(taskService);

    assertModifiedMovedForward(task.getId());
  }

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForward_When_CreatingTaskCommentsInBulk() throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.READY);

    BulkOperationResults<String, KadaiException> result =
        taskService.createTaskCommentsBulk(List.of(task.getId()), "comment");

    assertThat(result.containsErrors()).isFalse();
    assertModifiedMovedForward(task.getId());
  }

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForward_When_DeletingTaskComment() throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.READY);
    TaskComment comment =
        TaskCommentBuilder.newTaskComment()
            .taskId(task.getId())
            .textField("comment")
            .buildAndStore(taskService);

    taskService.deleteTaskComment(comment.getId());

    assertThat(taskService.getTask(task.getId()).getModified()).isEqualTo(future.plusMillis(2));
  }

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForward_When_UpdatingCustomFieldsOfTasks() throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.READY);

    @SuppressWarnings({"deprecation", "removal"})
    List<String> updatedTaskIds =
        taskService.updateTasks(
            List.of(task.getId()), Map.of(TaskCustomField.CUSTOM_1, "updated"));

    assertThat(updatedTaskIds).containsExactly(task.getId());
    assertModifiedMovedForward(task.getId());
  }

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForward_When_SettingPlannedPropertyOfTasks() throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.READY);

    BulkOperationResults<String, KadaiException> result =
        taskService.setPlannedPropertyOfTasks(
            Instant.now().plus(2, ChronoUnit.DAYS), List.of(task.getId()));

    assertThat(result.containsErrors()).isFalse();
    assertModifiedMovedForward(task.getId());
  }

  // endregion

  // region guarded writers

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForward_When_SettingOwnerOfTasks() throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.READY);

    BulkOperationResults<String, KadaiException> result =
        taskService.setOwnerOfTasks("user-1-2", List.of(task.getId()));

    assertThat(result.containsErrors()).isFalse();
    assertModifiedMovedForward(task.getId());
    assertThat(taskService.getTask(task.getId()).getOwner()).isEqualTo("user-1-2");
  }

  @WithAccessId(user = "admin")
  @Test
  void should_MoveModifiedForwardButCompleteAtCurrentTime_When_TerminatingTasksInBulk()
      throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.READY);
    Instant before = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    BulkOperationResults<String, KadaiException> result =
        taskService.forceTerminateTasks(List.of(task.getId()));

    assertThat(result.containsErrors()).isFalse();
    Task persistedTask = assertModifiedMovedForward(task.getId());
    assertThat(persistedTask.getState()).isEqualTo(TaskState.TERMINATED);
    assertThat(persistedTask.getCompleted()).isBetween(before, Instant.now());
  }

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForwardButClaimAtCurrentTime_When_ClaimingTask() throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.READY);
    Instant before = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    Task claimedTask = taskService.claim(task.getId());

    Task persistedTask = assertModifiedMovedForward(task.getId());
    assertThat(persistedTask.getClaimed()).isBetween(before, Instant.now());
    assertThat(claimedTask.getClaimed()).isEqualTo(persistedTask.getClaimed());
    assertThat(claimedTask.getModified()).isEqualTo(persistedTask.getModified());
  }

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForward_When_CancellingClaim() throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.CLAIMED);

    taskService.cancelClaim(task.getId());

    assertModifiedMovedForward(task.getId());
  }

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForwardButCompleteAtCurrentTime_When_CompletingTask()
      throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.CLAIMED);
    Instant before = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    Task completedTask = taskService.completeTask(task.getId());

    Task persistedTask = assertModifiedMovedForward(task.getId());
    assertThat(persistedTask.getCompleted()).isBetween(before, Instant.now());
    assertThat(completedTask.getCompleted()).isEqualTo(persistedTask.getCompleted());
    assertThat(completedTask.getModified()).isEqualTo(persistedTask.getModified());
  }

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForwardButClaimAndCompleteAtCurrentTime_When_ForceCompletingTasks()
      throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.READY);
    Instant before = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    BulkOperationResults<String, KadaiException> result =
        taskService.forceCompleteTasks(List.of(task.getId()));

    assertThat(result.containsErrors()).isFalse();
    Task persistedTask = assertModifiedMovedForward(task.getId());
    assertThat(persistedTask.getState()).isEqualTo(TaskState.COMPLETED);
    assertThat(persistedTask.getOwner()).isEqualTo(USER);
    assertThat(persistedTask.isRead()).isTrue();
    assertThat(persistedTask.getClaimed()).isBetween(before, Instant.now());
    assertThat(persistedTask.getCompleted()).isEqualTo(persistedTask.getClaimed());
  }

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForwardOfEachTask_When_TransferringTasksInBulk() throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.READY);
    Task otherTask = createTask(TaskState.READY).buildAndStore(taskService);

    BulkOperationResults<String, KadaiException> result =
        taskService.transferTasks(
            destinationWorkbasket.getId(), List.of(task.getId(), otherTask.getId()));

    assertThat(result.containsErrors()).isFalse();
    assertModifiedMovedForward(task.getId());
    Task persistedOtherTask = taskService.getTask(otherTask.getId());
    assertThat(persistedOtherTask.getWorkbasketSummary().getId())
        .isEqualTo(destinationWorkbasket.getId());
    // the modified timestamp of each Task is computed on its own
    assertThat(persistedOtherTask.getModified()).isBefore(future);
  }

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForward_When_RequestingReviewAndChanges() throws Exception {
    Task task = createTaskModifiedInFuture(TaskState.CLAIMED);

    taskService.requestReview(task.getId());
    assertModifiedMovedForward(task.getId());

    taskService.claim(task.getId());
    taskService.requestChanges(task.getId());
    assertThat(taskService.getTask(task.getId()).getModified()).isEqualTo(future.plusMillis(3));
  }

  @WithAccessId(user = USER)
  @Test
  void should_MoveModifiedForwardButClaimAtCurrentTime_When_ReopeningTask() throws Exception {
    Task task =
        createTask(TaskState.COMPLETED)
            .completed(Instant.now().minus(1, ChronoUnit.HOURS))
            .modified(future)
            .buildAndStore(taskService);
    Instant before = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    taskService.reopen(task.getId());

    Task persistedTask = assertModifiedMovedForward(task.getId());
    assertThat(persistedTask.getClaimed()).isBetween(before, Instant.now());
  }

  // endregion

  private Task assertModifiedMovedForward(String taskId) throws Exception {
    Task persistedTask = taskService.getTask(taskId);
    assertThat(persistedTask.getModified()).isEqualTo(future.plusMillis(1));
    return persistedTask;
  }

  private Task createTaskModifiedInFuture(TaskState state) throws Exception {
    return createTask(state).modified(future).buildAndStore(taskService);
  }

  private TaskBuilder createTask(TaskState state) {
    TaskBuilder builder =
        TaskBuilder.newTask()
            .classificationSummary(classification)
            .workbasketSummary(sourceWorkbasket)
            .primaryObjRef(objectReference)
            .state(state);
    if (state.isClaimedState() || state == TaskState.COMPLETED) {
      builder.owner(USER).claimed(Instant.now().minus(2, ChronoUnit.HOURS));
    }
    return builder;
  }
}
