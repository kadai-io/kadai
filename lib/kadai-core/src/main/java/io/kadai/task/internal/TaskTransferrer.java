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

import static java.util.Map.entry;
import static java.util.stream.Collectors.toList;

import io.kadai.common.api.BulkOperationResults;
import io.kadai.common.api.exceptions.ConcurrencyException;
import io.kadai.common.api.exceptions.InvalidArgumentException;
import io.kadai.common.api.exceptions.KadaiException;
import io.kadai.common.internal.InternalKadaiEngine;
import io.kadai.common.internal.util.CollectionUtil;
import io.kadai.common.internal.util.EnumUtil;
import io.kadai.common.internal.util.IdGenerator;
import io.kadai.common.internal.util.ObjectAttributeChangeDetector;
import io.kadai.spi.history.api.KadaiEventPublisher;
import io.kadai.spi.history.api.events.task.TaskTransferredEvent;
import io.kadai.spi.history.internal.SimpleKadaiEventPublisherImpl;
import io.kadai.spi.task.internal.BeforeTransferTaskManager;
import io.kadai.task.api.TaskState;
import io.kadai.task.api.exceptions.InvalidTaskStateException;
import io.kadai.task.api.exceptions.TaskNotFoundException;
import io.kadai.task.api.exceptions.TransferCheckException;
import io.kadai.task.api.models.Task;
import io.kadai.task.api.models.TaskSummary;
import io.kadai.task.internal.models.MinimalTaskSummary;
import io.kadai.task.internal.models.TaskImpl;
import io.kadai.task.internal.models.TaskSummaryImpl;
import io.kadai.workbasket.api.WorkbasketPermission;
import io.kadai.workbasket.api.WorkbasketService;
import io.kadai.workbasket.api.exceptions.NotAuthorizedOnWorkbasketException;
import io.kadai.workbasket.api.exceptions.WorkbasketNotFoundException;
import io.kadai.workbasket.api.models.Workbasket;
import io.kadai.workbasket.api.models.WorkbasketSummary;
import io.kadai.workbasket.internal.WorkbasketQueryImpl;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** This class is responsible for the transfer of Tasks to another Workbasket. */
final class TaskTransferrer {

  private static final Logger LOGGER = LoggerFactory.getLogger(TaskTransferrer.class);

  private final InternalKadaiEngine kadaiEngine;
  private final WorkbasketService workbasketService;
  private final TaskServiceImpl taskService;
  private final TaskMapper taskMapper;
  private final KadaiEventPublisher<TaskTransferredEvent> eventPublisher;
  private final BeforeTransferTaskManager beforeTransferTaskManager;

  TaskTransferrer(
      InternalKadaiEngine kadaiEngine, TaskMapper taskMapper, TaskServiceImpl taskService) {
    this.kadaiEngine = kadaiEngine;
    this.taskService = taskService;
    this.taskMapper = taskMapper;
    this.workbasketService = kadaiEngine.getEngine().getWorkbasketService();
    this.eventPublisher = new SimpleKadaiEventPublisherImpl<>(kadaiEngine.getKadaiEventBus());
    this.beforeTransferTaskManager = kadaiEngine.getBeforeTransferTaskManager();
  }

  Task transfer(String taskId, String destinationWorkbasketId, boolean setTransferFlag)
      throws TaskNotFoundException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          TransferCheckException,
          ConcurrencyException {
    WorkbasketSummary destinationWorkbasket =
        workbasketService.getWorkbasket(destinationWorkbasketId).asSummary();
    return transferSingleTask(taskId, destinationWorkbasket, null, setTransferFlag);
  }

  Task transfer(
      String taskId,
      String destinationWorkbasketKey,
      String destinationDomain,
      boolean setTransferFlag)
      throws TaskNotFoundException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          TransferCheckException,
          ConcurrencyException {
    WorkbasketSummary destinationWorkbasket =
        workbasketService.getWorkbasket(destinationWorkbasketKey, destinationDomain).asSummary();
    return transferSingleTask(taskId, destinationWorkbasket, null, setTransferFlag);
  }

  BulkOperationResults<String, KadaiException> transfer(
      List<String> taskIds, String destinationWorkbasketId, boolean setTransferFlag)
      throws WorkbasketNotFoundException,
          InvalidArgumentException,
          NotAuthorizedOnWorkbasketException {
    WorkbasketSummary destinationWorkbasket =
        workbasketService.getWorkbasket(destinationWorkbasketId).asSummary();
    checkDestinationWorkbasket(destinationWorkbasket);

    return transferMultipleTasks(taskIds, destinationWorkbasket, null, setTransferFlag);
  }

  BulkOperationResults<String, KadaiException> transfer(
      List<String> taskIds,
      String destinationWorkbasketKey,
      String destinationDomain,
      boolean setTransferFlag)
      throws WorkbasketNotFoundException,
          InvalidArgumentException,
          NotAuthorizedOnWorkbasketException {
    WorkbasketSummary destinationWorkbasket =
        workbasketService.getWorkbasket(destinationWorkbasketKey, destinationDomain).asSummary();
    checkDestinationWorkbasket(destinationWorkbasket);

    return transferMultipleTasks(taskIds, destinationWorkbasket, null, setTransferFlag);
  }

  BulkOperationResults<String, KadaiException> transferWithOwner(
      List<String> taskIds, String destinationWorkbasketId, String owner, boolean setTransferFlag)
      throws WorkbasketNotFoundException,
          InvalidArgumentException,
          NotAuthorizedOnWorkbasketException {
    WorkbasketSummary destinationWorkbasket =
        workbasketService.getWorkbasket(destinationWorkbasketId).asSummary();
    checkDestinationWorkbasket(destinationWorkbasket);

    return transferMultipleTasks(taskIds, destinationWorkbasket, owner, setTransferFlag);
  }

  BulkOperationResults<String, KadaiException> transferWithOwner(
      List<String> taskIds,
      String destinationWorkbasketKey,
      String destinationDomain,
      String owner,
      boolean setTransferFlag)
      throws WorkbasketNotFoundException,
          InvalidArgumentException,
          NotAuthorizedOnWorkbasketException {
    WorkbasketSummary destinationWorkbasket =
        workbasketService.getWorkbasket(destinationWorkbasketKey, destinationDomain).asSummary();
    checkDestinationWorkbasket(destinationWorkbasket);

    return transferMultipleTasks(taskIds, destinationWorkbasket, owner, setTransferFlag);
  }

  Task transferWithOwner(
      String taskId, String destinationWorkbasketId, String owner, boolean setTransferFlag)
      throws TaskNotFoundException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          TransferCheckException,
          ConcurrencyException {
    WorkbasketSummary destinationWorkbasket =
        workbasketService.getWorkbasket(destinationWorkbasketId).asSummary();
    return transferSingleTask(taskId, destinationWorkbasket, owner, setTransferFlag);
  }

  Task transferWithOwner(
      String taskId,
      String destinationWorkbasketKey,
      String destinationDomain,
      String owner,
      boolean setTransferFlag)
      throws TaskNotFoundException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          TransferCheckException,
          ConcurrencyException {
    WorkbasketSummary destinationWorkbasket =
        workbasketService.getWorkbasket(destinationWorkbasketKey, destinationDomain).asSummary();
    return transferSingleTask(taskId, destinationWorkbasket, owner, setTransferFlag);
  }

  private Task transferSingleTask(
      String taskId, WorkbasketSummary destinationWorkbasket, String owner, boolean setTransferFlag)
      throws TaskNotFoundException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          TransferCheckException,
          ConcurrencyException {
    try {
      kadaiEngine.openConnection();
      for (int attempt = 1; ; attempt++) {
        TaskImpl task = (TaskImpl) taskService.getTask(taskId);
        final Instant expectedModified = task.getModified();
        TaskImpl oldTask = task.copy();
        oldTask.setId(task.getId());
        oldTask.setExternalId(task.getExternalId());

        WorkbasketSummary originWorkbasket = task.getWorkbasketSummary();
        checkPreconditionsForTransferTask(task, destinationWorkbasket, originWorkbasket);

        if (beforeTransferTaskManager.isEnabled()) {
          Workbasket destinationWorkbasketFull =
              workbasketService.getWorkbasket(destinationWorkbasket.getId());
          beforeTransferTaskManager.checkTransferAllowed(task, destinationWorkbasketFull);
        }

        applyTransferValuesForTask(
            task,
            destinationWorkbasket,
            owner,
            setTransferFlag,
            TaskModifiedTimestamps.next(Instant.now(), expectedModified));
        if (isUpdatedIfUnmodified(task, expectedModified)) {
          eventPublisher.publishing(() -> {
            String details =
                ObjectAttributeChangeDetector.determineChangesInAttributes(oldTask, task);
            return new TaskTransferredEvent(
                IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
                task,
                originWorkbasket.getId(),
                destinationWorkbasket.getId(),
                details);
          });
          return task;
        }
        if (attempt >= TaskModifiedTimestamps.MAX_UPDATE_ATTEMPTS) {
          throw new ConcurrencyException(taskId);
        }
        LOGGER.debug("Task '{}' was modified concurrently. Retrying the transfer.", taskId);
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  private BulkOperationResults<String, KadaiException> transferMultipleTasks(
      List<String> taskToBeTransferred,
      WorkbasketSummary destinationWorkbasket,
      String owner,
      boolean setTransferFlag)
      throws InvalidArgumentException {
    if (taskToBeTransferred == null || taskToBeTransferred.isEmpty()) {
      throw new InvalidArgumentException("TaskIds must not be null or empty.");
    }
    BulkOperationResults<String, KadaiException> bulkLog = new BulkOperationResults<>();
    List<String> taskIds = new ArrayList<>(taskToBeTransferred);

    try {
      kadaiEngine.openConnection();

      for (int attempt = 1; ; attempt++) {
        String[] taskIdArray = taskIds.toArray(new String[0]);
        List<TaskSummary> taskSummaries =
            kadaiEngine
                .getEngine()
                .runAsAdmin(() -> taskService.createTaskQuery().idIn(taskIdArray).list());
        taskSummaries =
            filterOutTasksWhichDoNotMatchTransferCriteria(taskIds, taskSummaries, bulkLog);

        if (beforeTransferTaskManager.isEnabled()) {
          BulkOperationResults<String, KadaiException> spiErrors =
              checkTransferAllowedForBulk(taskSummaries, destinationWorkbasket);
          if (spiErrors.containsErrors()) {
            bulkLog.addAllErrors(spiErrors);
            if (attempt == 1) {
              LOGGER.warn(
                  "BeforeTransferTaskProvider denied transfer for {} task(s). "
                      + "No tasks will be transferred.",
                  spiErrors.getFailedIds().size());
              return bulkLog;
            }
            // tasks of previous attempts have already been transferred
            Set<String> deniedTaskIds = new HashSet<>(spiErrors.getFailedIds());
            taskSummaries =
                taskSummaries.stream().filter(t -> !deniedTaskIds.contains(t.getId())).toList();
          }
        }

        taskIds =
            updateTransferableTasks(taskSummaries, destinationWorkbasket, owner, setTransferFlag);
        if (taskIds.isEmpty()) {
          return bulkLog;
        }
        if (attempt >= TaskModifiedTimestamps.MAX_UPDATE_ATTEMPTS) {
          taskIds.forEach(taskId -> bulkLog.addError(taskId, new ConcurrencyException(taskId)));
          return bulkLog;
        }
        LOGGER.debug("Tasks {} were modified concurrently. Retrying the transfer.", taskIds);
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  private BulkOperationResults<String, KadaiException> checkTransferAllowedForBulk(
      List<TaskSummary> taskSummaries, WorkbasketSummary destinationWorkbasket) {
    BulkOperationResults<String, KadaiException> spiErrors = new BulkOperationResults<>();
    Workbasket destinationWorkbasketFull;
    try {
      destinationWorkbasketFull = workbasketService.getWorkbasket(destinationWorkbasket.getId());
    } catch (KadaiException e) {
      LOGGER.warn("Could not load destination workbasket for SPI check", e);
      for (TaskSummary taskSummary : taskSummaries) {
        spiErrors.addError(taskSummary.getId(), e);
      }
      return spiErrors;
    }
    for (TaskSummary taskSummary : taskSummaries) {
      try {
        Task task = taskService.getTask(taskSummary.getId());
        beforeTransferTaskManager.checkTransferAllowed(task, destinationWorkbasketFull);
      } catch (KadaiException e) {
        spiErrors.addError(taskSummary.getId(), e);
      }
    }
    return spiErrors;
  }

  private void checkPreconditionsForTransferTask(
      Task task, WorkbasketSummary destinationWorkbasket, WorkbasketSummary originWorkbasket)
      throws WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException {
    if (task.getState().isEndState()) {
      throw new InvalidTaskStateException(
          task.getId(), task.getState(), EnumUtil.allValuesExceptFor(TaskState.END_STATES));
    }
    workbasketService.checkAuthorization(originWorkbasket.getId(), WorkbasketPermission.TRANSFER);
    checkDestinationWorkbasket(destinationWorkbasket);
  }

  private void checkDestinationWorkbasket(WorkbasketSummary destinationWorkbasket)
      throws WorkbasketNotFoundException, NotAuthorizedOnWorkbasketException {
    workbasketService.checkAuthorization(
        destinationWorkbasket.getId(), WorkbasketPermission.APPEND);

    if (destinationWorkbasket.isMarkedForDeletion()) {
      throw new WorkbasketNotFoundException(destinationWorkbasket.getId());
    }
  }

  private List<TaskSummary> filterOutTasksWhichDoNotMatchTransferCriteria(
      List<String> taskIds,
      List<TaskSummary> taskSummaries,
      BulkOperationResults<String, KadaiException> bulkLog) {

    Map<String, TaskSummary> taskIdToTaskSummary =
        taskSummaries.stream().collect(Collectors.toMap(TaskSummary::getId, Function.identity()));

    Set<String> workbasketIds = getSourceWorkbasketIdsWithTransferPermission(taskSummaries);

    List<TaskSummary> filteredOutTasks = new ArrayList<>(taskIds.size());

    for (String taskId : new HashSet<>(taskIds)) {
      TaskSummary taskSummary = taskIdToTaskSummary.get(taskId);
      Optional<KadaiException> error =
          checkTaskForTransferCriteria(workbasketIds, taskId, taskSummary);
      if (error.isPresent()) {
        bulkLog.addError(taskId, error.get());
      } else {
        filteredOutTasks.add(taskSummary);
      }
    }
    return filteredOutTasks;
  }

  private Optional<KadaiException> checkTaskForTransferCriteria(
      Set<String> sourceWorkbasketIds, String taskId, TaskSummary taskSummary) {
    KadaiException error = null;
    if (taskId == null || taskId.isEmpty()) {
      error = new TaskNotFoundException(null);
    } else if (taskSummary == null) {
      error = new TaskNotFoundException(taskId);
    } else if (taskSummary.getState().isEndState()) {
      error =
          new InvalidTaskStateException(
              taskId, taskSummary.getState(), EnumUtil.allValuesExceptFor(TaskState.END_STATES));
    } else if (!sourceWorkbasketIds.contains(taskSummary.getWorkbasketSummary().getId())) {
      error =
          new NotAuthorizedOnWorkbasketException(
              kadaiEngine.getEngine().getCurrentUserContext().getUserId(),
              taskSummary.getWorkbasketSummary().getId(),
              WorkbasketPermission.TRANSFER);
    }
    return Optional.ofNullable(error);
  }

  private Set<String> getSourceWorkbasketIdsWithTransferPermission(
      List<TaskSummary> taskSummaries) {
    if (taskSummaries.isEmpty()) {
      return Collections.emptySet();
    }

    WorkbasketQueryImpl query = (WorkbasketQueryImpl) workbasketService.createWorkbasketQuery();
    query.setUsedToAugmentTasks(true);
    String[] workbasketIds =
        taskSummaries.stream()
            .map(TaskSummary::getWorkbasketSummary)
            .map(WorkbasketSummary::getId)
            .distinct()
            .toArray(String[]::new);

    List<WorkbasketSummary> sourceWorkbaskets =
        query.callerHasPermissions(WorkbasketPermission.TRANSFER).idIn(workbasketIds).list();
    return sourceWorkbaskets.stream().map(WorkbasketSummary::getId).collect(Collectors.toSet());
  }

  /**
   * Transfers the given Tasks unless they have been modified since they were read.
   *
   * @param taskSummaries the Tasks to transfer
   * @param destinationWorkbasket the Workbasket to transfer the Tasks to
   * @param owner the new owner of the Tasks
   * @param setTransferFlag whether to mark the Tasks as transferred
   * @return the ids of the Tasks which were modified concurrently and therefore not transferred
   */
  private List<String> updateTransferableTasks(
      List<TaskSummary> taskSummaries,
      WorkbasketSummary destinationWorkbasket,
      String owner,
      boolean setTransferFlag) {
    List<String> concurrentlyModifiedTaskIds = new ArrayList<>();
    Map<TaskState, List<TaskSummary>> summariesByState = groupTasksByState(taskSummaries);
    for (Map.Entry<TaskState, List<TaskSummary>> entry : summariesByState.entrySet()) {
      TaskState goalState = entry.getKey();
      List<TaskSummary> taskSummariesWithSameGoalState = entry.getValue();
      if (!taskSummariesWithSameGoalState.isEmpty()) {
        Instant modified =
            TaskModifiedTimestamps.next(
                Instant.now(),
                taskSummariesWithSameGoalState.stream().map(TaskSummary::getModified).toList());
        TaskImpl updateObject = new TaskImpl();
        updateObject.setState(goalState);
        applyTransferValuesForTask(
            updateObject, destinationWorkbasket, owner, setTransferFlag, modified);

        List<TaskSummary> transferredTasks =
            updateUnmodifiedTasks(taskSummariesWithSameGoalState, updateObject);
        Set<String> transferredTaskIds =
            transferredTasks.stream().map(TaskSummary::getId).collect(Collectors.toSet());
        taskSummariesWithSameGoalState.stream()
            .map(TaskSummary::getId)
            .filter(taskId -> !transferredTaskIds.contains(taskId))
            .forEach(concurrentlyModifiedTaskIds::add);

        eventPublisher.publishingAll(() ->
            transferredTasks.stream()
                .map(oldSummary -> {
                  TaskSummaryImpl newSummary = (TaskSummaryImpl) oldSummary.copy();
                  newSummary.setId(oldSummary.getId());
                  newSummary.setExternalId(oldSummary.getExternalId());
                  applyTransferValuesForTask(
                      newSummary, destinationWorkbasket, owner, setTransferFlag, modified);

                  String details =
                      ObjectAttributeChangeDetector.determineChangesInAttributes(
                          oldSummary, newSummary);
                  return new TaskTransferredEvent(
                      IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
                      newSummary,
                      oldSummary.getWorkbasketSummary().getId(),
                      newSummary.getWorkbasketSummary().getId(),
                      details);
                })
                .collect(toList()));
      }
    }
    return concurrentlyModifiedTaskIds;
  }

  /**
   * Applies the transfer values of the given update object to all given Tasks which have not been
   * modified since they were read.
   *
   * @param taskSummaries the Tasks to update, as they were read
   * @param updateObject holds the values to apply to the Tasks
   * @return the Tasks which were updated
   */
  private List<TaskSummary> updateUnmodifiedTasks(
      List<TaskSummary> taskSummaries, TaskImpl updateObject) {
    int updatedRows =
        CollectionUtil.partitionBasedOnSize(
                taskSummaries, TaskModifiedTimestamps.GUARDED_UPDATE_BATCH_SIZE)
            .stream()
            .mapToInt(batch ->
                taskMapper.updateTransfered(
                    batch.stream()
                        .map(t -> new ExpectedTaskModification(t.getId(), t.getModified()))
                        .toList(),
                    updateObject))
            .sum();
    if (updatedRows == taskSummaries.size()) {
      return taskSummaries;
    }
    // some Tasks have been modified concurrently. Find out which ones were updated by us.
    Set<String> updatedTaskIds =
        CollectionUtil.partitionBasedOnSize(
                taskSummaries.stream().map(TaskSummary::getId).toList(),
                TaskModifiedTimestamps.GUARDED_UPDATE_BATCH_SIZE)
            .stream()
            .flatMap(batch -> taskMapper.findExistingTasks(batch, null).stream())
            .filter(persisted -> isTransferredBy(persisted, updateObject))
            .map(MinimalTaskSummary::getTaskId)
            .collect(Collectors.toSet());
    return taskSummaries.stream().filter(t -> updatedTaskIds.contains(t.getId())).toList();
  }

  private static boolean isTransferredBy(MinimalTaskSummary persisted, TaskImpl updateObject) {
    return Objects.equals(updateObject.getModified(), persisted.getModified())
        && updateObject.getState() == persisted.getTaskState()
        && updateObject.getWorkbasketSummary().getId().equals(persisted.getWorkbasketId())
        && Objects.equals(updateObject.getOwner(), persisted.getOwner());
  }

  private boolean isUpdatedIfUnmodified(TaskImpl task, Instant expectedModified) {
    return taskMapper.updateIfUnmodified(
            task, new ExpectedTaskModification(task.getId(), expectedModified))
        > 0;
  }

  private void applyTransferValuesForTask(
      TaskSummaryImpl task,
      WorkbasketSummary workbasket,
      String owner,
      boolean setTransferFlag,
      Instant modified) {
    task.setRead(false);
    task.setTransferred(setTransferFlag);
    task.setState(getStateAfterTransfer(task));
    task.setOwner(owner);
    task.setWorkbasketSummary(workbasket);
    task.setDomain(workbasket.getDomain());
    task.setModified(modified);
  }

  private TaskState getStateAfterTransfer(TaskSummary taskSummary) {
    TaskState stateBeforeTransfer = taskSummary.getState();
    if (stateBeforeTransfer.equals(TaskState.CLAIMED)) {
      return TaskState.READY;
    }
    if (stateBeforeTransfer.equals(TaskState.IN_REVIEW)) {
      return TaskState.READY_FOR_REVIEW;
    } else {
      return stateBeforeTransfer;
    }
  }

  private Map<TaskState, List<TaskSummary>> groupTasksByState(List<TaskSummary> taskSummaries) {
    Map<TaskState, List<TaskSummary>> result =
        Map.ofEntries(
            entry((TaskState.READY), new ArrayList<>()),
            entry((TaskState.READY_FOR_REVIEW), new ArrayList<>()));
    for (TaskSummary taskSummary : taskSummaries) {
      List<TaskSummary> relevantSummaries = result.get(getStateAfterTransfer(taskSummary));
      relevantSummaries.add(taskSummary);
    }
    return result;
  }
}
