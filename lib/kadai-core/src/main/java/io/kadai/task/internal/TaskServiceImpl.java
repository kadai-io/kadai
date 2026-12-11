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

import static io.kadai.task.api.TaskState.CANCELLED;
import static io.kadai.task.api.TaskState.CLAIMED;
import static io.kadai.task.api.TaskState.CLAIMED_STATES;
import static io.kadai.task.api.TaskState.END_STATES;
import static io.kadai.task.api.TaskState.IN_REVIEW;
import static io.kadai.task.api.TaskState.READY;
import static io.kadai.task.api.TaskState.READY_FOR_REVIEW;
import static io.kadai.task.api.TaskState.TERMINATED;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toList;

import io.kadai.classification.api.ClassificationService;
import io.kadai.classification.api.exceptions.ClassificationNotFoundException;
import io.kadai.classification.api.models.Classification;
import io.kadai.classification.api.models.ClassificationSummary;
import io.kadai.common.api.BulkOperationResults;
import io.kadai.common.api.KadaiRole;
import io.kadai.common.api.exceptions.ConcurrencyException;
import io.kadai.common.api.exceptions.InvalidArgumentException;
import io.kadai.common.api.exceptions.KadaiException;
import io.kadai.common.api.exceptions.NotAuthorizedException;
import io.kadai.common.api.exceptions.SystemException;
import io.kadai.common.internal.InternalKadaiEngine;
import io.kadai.common.internal.util.CheckedConsumer;
import io.kadai.common.internal.util.CheckedFunction;
import io.kadai.common.internal.util.CheckedSupplier;
import io.kadai.common.internal.util.CollectionUtil;
import io.kadai.common.internal.util.EnumUtil;
import io.kadai.common.internal.util.IdGenerator;
import io.kadai.common.internal.util.ObjectAttributeChangeDetector;
import io.kadai.common.internal.util.Pair;
import io.kadai.spi.history.api.KadaiEventPublisher;
import io.kadai.spi.history.api.events.task.TaskCancelledEvent;
import io.kadai.spi.history.api.events.task.TaskClaimCancelledEvent;
import io.kadai.spi.history.api.events.task.TaskClaimedEvent;
import io.kadai.spi.history.api.events.task.TaskClaimedReviewEvent;
import io.kadai.spi.history.api.events.task.TaskCompletedEvent;
import io.kadai.spi.history.api.events.task.TaskCreatedEvent;
import io.kadai.spi.history.api.events.task.TaskDeletedEvent;
import io.kadai.spi.history.api.events.task.TaskHistoryEvent;
import io.kadai.spi.history.api.events.task.TaskReopenedEvent;
import io.kadai.spi.history.api.events.task.TaskRequestChangesEvent;
import io.kadai.spi.history.api.events.task.TaskRequestReviewEvent;
import io.kadai.spi.history.api.events.task.TaskTerminatedEvent;
import io.kadai.spi.history.api.events.task.TaskUpdatedEvent;
import io.kadai.spi.history.internal.SimpleKadaiEventPublisherImpl;
import io.kadai.spi.priority.internal.PriorityServiceManager;
import io.kadai.spi.routing.api.RoutingTarget;
import io.kadai.spi.task.internal.AfterRequestChangesManager;
import io.kadai.spi.task.internal.AfterRequestReviewManager;
import io.kadai.spi.task.internal.BeforeRequestChangesManager;
import io.kadai.spi.task.internal.BeforeRequestReviewManager;
import io.kadai.spi.task.internal.CreateTaskPostprocessorManager;
import io.kadai.spi.task.internal.CreateTaskPreprocessorManager;
import io.kadai.spi.task.internal.ReviewRequiredManager;
import io.kadai.spi.task.internal.TaskEndstatePreprocessorManager;
import io.kadai.task.api.CallbackState;
import io.kadai.task.api.TaskCommentQuery;
import io.kadai.task.api.TaskCustomField;
import io.kadai.task.api.TaskCustomIntField;
import io.kadai.task.api.TaskPatch;
import io.kadai.task.api.TaskQuery;
import io.kadai.task.api.TaskService;
import io.kadai.task.api.TaskState;
import io.kadai.task.api.exceptions.AttachmentPersistenceException;
import io.kadai.task.api.exceptions.InvalidCallbackStateException;
import io.kadai.task.api.exceptions.InvalidOwnerException;
import io.kadai.task.api.exceptions.InvalidTaskStateException;
import io.kadai.task.api.exceptions.NotAuthorizedOnTaskCommentException;
import io.kadai.task.api.exceptions.ObjectReferencePersistenceException;
import io.kadai.task.api.exceptions.ReopenTaskWithCallbackException;
import io.kadai.task.api.exceptions.ServiceLevelViolationException;
import io.kadai.task.api.exceptions.TaskAlreadyExistException;
import io.kadai.task.api.exceptions.TaskCommentNotFoundException;
import io.kadai.task.api.exceptions.TaskNotFoundException;
import io.kadai.task.api.exceptions.TransferCheckException;
import io.kadai.task.api.models.Attachment;
import io.kadai.task.api.models.AttachmentSummary;
import io.kadai.task.api.models.ObjectReference;
import io.kadai.task.api.models.Task;
import io.kadai.task.api.models.TaskComment;
import io.kadai.task.api.models.TaskSummary;
import io.kadai.task.internal.ServiceLevelHandler.BulkLog;
import io.kadai.task.internal.models.AttachmentImpl;
import io.kadai.task.internal.models.AttachmentSummaryImpl;
import io.kadai.task.internal.models.MinimalTaskSummary;
import io.kadai.task.internal.models.ObjectReferenceImpl;
import io.kadai.task.internal.models.TaskImpl;
import io.kadai.task.internal.models.TaskSummaryImpl;
import io.kadai.user.api.models.User;
import io.kadai.user.internal.UserMapper;
import io.kadai.workbasket.api.WorkbasketPermission;
import io.kadai.workbasket.api.WorkbasketService;
import io.kadai.workbasket.api.exceptions.NotAuthorizedOnWorkbasketException;
import io.kadai.workbasket.api.exceptions.WorkbasketNotFoundException;
import io.kadai.workbasket.api.models.Workbasket;
import io.kadai.workbasket.api.models.WorkbasketSummary;
import io.kadai.workbasket.internal.WorkbasketQueryImpl;
import io.kadai.workbasket.internal.models.WorkbasketSummaryImpl;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.ibatis.exceptions.PersistenceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** This is the implementation of TaskService. */
@SuppressWarnings("checkstyle:OverloadMethodsDeclarationOrder")
public class TaskServiceImpl implements TaskService {

  private static final Logger LOGGER = LoggerFactory.getLogger(TaskServiceImpl.class);

  private final InternalKadaiEngine kadaiEngine;
  private final WorkbasketService workbasketService;
  private final ClassificationService classificationService;
  private final TaskMapper taskMapper;
  private final TaskTransferrer taskTransferrer;
  private final TaskDistributor taskDistributor;
  private final TaskCommentServiceImpl taskCommentService;
  private final ServiceLevelHandler serviceLevelHandler;
  private final AttachmentHandler attachmentHandler;
  private final AttachmentMapper attachmentMapper;
  private final ObjectReferenceMapper objectReferenceMapper;
  private final ObjectReferenceHandler objectReferenceHandler;
  private final UserMapper userMapper;
  private final KadaiEventPublisher<TaskHistoryEvent> eventPublisher;
  private final CreateTaskPreprocessorManager createTaskPreprocessorManager;
  private final CreateTaskPostprocessorManager createTaskPostProcessorManager;
  private final PriorityServiceManager priorityServiceManager;
  private final ReviewRequiredManager reviewRequiredManager;
  private final BeforeRequestReviewManager beforeRequestReviewManager;
  private final AfterRequestReviewManager afterRequestReviewManager;
  private final BeforeRequestChangesManager beforeRequestChangesManager;
  private final AfterRequestChangesManager afterRequestChangesManager;
  private final TaskEndstatePreprocessorManager taskEndstatePreprocessorManager;

  public TaskServiceImpl(
      InternalKadaiEngine kadaiEngine,
      TaskMapper taskMapper,
      TaskCommentMapper taskCommentMapper,
      AttachmentMapper attachmentMapper,
      ObjectReferenceMapper objectReferenceMapper,
      UserMapper userMapper) {
    this.kadaiEngine = kadaiEngine;
    this.taskMapper = taskMapper;
    this.workbasketService = kadaiEngine.getEngine().getWorkbasketService();
    this.attachmentMapper = attachmentMapper;
    this.objectReferenceMapper = objectReferenceMapper;
    this.userMapper = userMapper;
    this.classificationService = kadaiEngine.getEngine().getClassificationService();
    this.eventPublisher = new SimpleKadaiEventPublisherImpl<>(kadaiEngine.getKadaiEventBus());
    this.createTaskPreprocessorManager = kadaiEngine.getCreateTaskPreprocessorManager();
    this.createTaskPostProcessorManager = kadaiEngine.getCreateTaskPostprocessorManager();
    this.priorityServiceManager = kadaiEngine.getPriorityServiceManager();
    this.reviewRequiredManager = kadaiEngine.getReviewRequiredManager();
    this.beforeRequestReviewManager = kadaiEngine.getBeforeRequestReviewManager();
    this.afterRequestReviewManager = kadaiEngine.getAfterRequestReviewManager();
    this.beforeRequestChangesManager = kadaiEngine.getBeforeRequestChangesManager();
    this.afterRequestChangesManager = kadaiEngine.getAfterRequestChangesManager();
    this.taskEndstatePreprocessorManager = kadaiEngine.getTaskEndstatePreprocessorManager();
    this.taskTransferrer = new TaskTransferrer(kadaiEngine, taskMapper, this);
    this.taskDistributor = new TaskDistributor(kadaiEngine, this);
    this.taskCommentService =
        new TaskCommentServiceImpl(kadaiEngine, taskCommentMapper, userMapper, taskMapper, this);
    this.serviceLevelHandler =
        new ServiceLevelHandler(kadaiEngine, taskMapper, attachmentMapper, this);
    this.attachmentHandler = new AttachmentHandler(attachmentMapper, classificationService);
    this.objectReferenceHandler = new ObjectReferenceHandler(objectReferenceMapper);
  }

  @Override
  public List<String> updateTasks(
      ObjectReference selectionCriteria, Map<TaskCustomField, String> customFieldsToUpdate)
      throws InvalidArgumentException {

    ObjectReferenceImpl.validate(selectionCriteria, "ObjectReference", "updateTasks call");
    validateCustomFields(customFieldsToUpdate);
    TaskCustomPropertySelector fieldSelector = new TaskCustomPropertySelector();
    TaskImpl updated = initUpdatedTask(customFieldsToUpdate, fieldSelector);

    try {
      kadaiEngine.openConnection();

      // use query in order to find only those tasks that are visible to the current user
      List<TaskSummary> taskSummaries = getTasksToChange(selectionCriteria);

      List<TaskSummary> tasksWithPermissions = new ArrayList<>();
      for (TaskSummary taskSummary : taskSummaries) {
        if (checkEditTasksPerm(taskSummary)) {
          tasksWithPermissions.add(taskSummary);
        }
      }

      List<String> changedTasks = new ArrayList<>();
      if (!tasksWithPermissions.isEmpty()) {
        changedTasks = tasksWithPermissions.stream().map(TaskSummary::getId).toList();
        taskMapper.updateTasks(
            changedTasks, updated, fieldSelector, Instant.now().truncatedTo(ChronoUnit.MILLIS));
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug("updateTasks() updated the following tasks: {} ", changedTasks);
        }

      } else {
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug("updateTasks() found no tasks for update ");
        }
      }
      return changedTasks;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public Task claim(String taskId)
      throws TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          ConcurrencyException {
    return claim(taskId, false);
  }

  @Override
  public Task forceClaim(String taskId)
      throws TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          ConcurrencyException {
    return claim(taskId, true);
  }

  @Override
  public Task cancelClaim(String taskId)
      throws TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          ConcurrencyException {
    return this.cancelClaim(taskId, false, false);
  }

  @Override
  public Task forceCancelClaim(String taskId)
      throws TaskNotFoundException,
          InvalidTaskStateException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    try {
      return this.cancelClaim(taskId, true, false);
    } catch (InvalidOwnerException e) {
      throw new SystemException("this should not have happened. You've discovered a new bug!", e);
    }
  }

  @Override
  public Task cancelClaim(String taskId, boolean keepOwner)
      throws TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          ConcurrencyException {
    return this.cancelClaim(taskId, false, keepOwner);
  }

  @Override
  public Task forceCancelClaim(String taskId, boolean keepOwner)
      throws TaskNotFoundException,
          InvalidTaskStateException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    try {
      return this.cancelClaim(taskId, true, keepOwner);
    } catch (InvalidOwnerException e) {
      throw new SystemException("this should not have happened. You've discovered a new bug!", e);
    }
  }

  @Override
  public Task requestReview(String taskId)
      throws InvalidTaskStateException,
          TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    return requestReview(taskId, null, null, false);
  }

  @Override
  public Task requestReviewWithWorkbasketId(String taskId, String workbasketId, String ownerId)
      throws InvalidTaskStateException,
          TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    if ((workbasketId == null || workbasketId.isEmpty())) {
      throw new InvalidArgumentException("WorkbasketId must not be null or empty");
    }
    return requestReview(taskId, workbasketId, ownerId, false);
  }

  @Override
  public Task requestReviewWithWorkbasketKeyAndDomain(
      String taskId, String workbasketKey, String domain, String ownerId)
      throws InvalidTaskStateException,
          TaskNotFoundException,
          WorkbasketNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    return requestReviewWithWorkbasketId(
        taskId, workbasketService.getWorkbasket(workbasketKey, domain).getId(), ownerId);
  }

  @Override
  public Task forceRequestReview(String taskId)
      throws InvalidTaskStateException,
          TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    return requestReview(taskId, null, null, true);
  }

  @Override
  public Task forceRequestReviewWithWorkbasketId(String taskId, String workbasketId, String ownerId)
      throws InvalidTaskStateException,
          TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    if (workbasketId == null || workbasketId.isEmpty()) {
      throw new InvalidArgumentException("WorkbasketId must not be null or empty");
    }
    return requestReview(taskId, workbasketId, ownerId, true);
  }

  @Override
  public Task forceRequestReviewWithWorkbasketKeyAndDomain(
      String taskId, String workbasketKey, String domain, String ownerId)
      throws InvalidTaskStateException,
          TaskNotFoundException,
          WorkbasketNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    return forceRequestReviewWithWorkbasketId(
        taskId, workbasketService.getWorkbasket(workbasketKey, domain).getId(), ownerId);
  }

  @Override
  public Task requestChanges(String taskId)
      throws InvalidTaskStateException,
          TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    return requestChanges(taskId, null, null, false);
  }

  @Override
  public Task requestChangesWithWorkbasketId(String taskId, String workbasketId, String ownerId)
      throws InvalidTaskStateException,
          TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    if ((workbasketId == null || workbasketId.isEmpty())) {
      throw new InvalidArgumentException("WorkbasketId must not be null or empty");
    }
    return requestChanges(taskId, workbasketId, ownerId, false);
  }

  @Override
  public Task requestChangesWithWorkbasketKeyAndDomain(
      String taskId, String workbasketKey, String domain, String ownerId)
      throws InvalidTaskStateException,
          TaskNotFoundException,
          WorkbasketNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    return requestChangesWithWorkbasketId(
        taskId, workbasketService.getWorkbasket(workbasketKey, domain).getId(), ownerId);
  }

  @Override
  public Task forceRequestChanges(String taskId)
      throws InvalidTaskStateException,
          TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    return requestChanges(taskId, null, null, true);
  }

  @Override
  public Task forceRequestChangesWithWorkbasketId(
      String taskId, String workbasketId, String ownerId)
      throws InvalidTaskStateException,
          TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    if (workbasketId == null || workbasketId.isEmpty()) {
      throw new InvalidArgumentException("WorkbasketId must not be null or empty");
    }
    return requestChanges(taskId, workbasketId, ownerId, true);
  }

  @Override
  public Task forceRequestChangesWithWorkbasketKeyAndDomain(
      String taskId, String workbasketKey, String domain, String ownerId)
      throws InvalidTaskStateException,
          TaskNotFoundException,
          WorkbasketNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    return forceRequestChangesWithWorkbasketId(
        taskId, workbasketService.getWorkbasket(workbasketKey, domain).getId(), ownerId);
  }

  @Override
  public Task completeTask(String taskId)
      throws TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          ConcurrencyException {
    return completeTask(taskId, false);
  }

  @Override
  public Task forceCompleteTask(String taskId)
      throws TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          ConcurrencyException {
    return completeTask(taskId, true);
  }

  @Override
  public Task createTask(Task taskToCreate)
      throws WorkbasketNotFoundException,
          ClassificationNotFoundException,
          TaskAlreadyExistException,
          InvalidArgumentException,
          AttachmentPersistenceException,
          ObjectReferencePersistenceException,
          NotAuthorizedOnWorkbasketException,
          ServiceLevelViolationException {

    TaskImpl task = preprocessTaskCreation(taskToCreate);

    try {
      kadaiEngine.openConnection();

      Workbasket workbasket = resolveWorkbasket(task);
      if (workbasket.isMarkedForDeletion()) {
        throw new WorkbasketNotFoundException(workbasket.getId());
      }
      task.setWorkbasketSummary(workbasket.asSummary());
      task.setDomain(workbasket.getDomain());

      if (!kadaiEngine.getEngine().isUserInRole(KadaiRole.TASK_ROUTER)) {
        workbasketService.checkAuthorization(
            task.getWorkbasketSummary().getId(), WorkbasketPermission.APPEND);
      }

      Classification classification =
          getClassificationByKeyAndDomain(task.getClassificationKey(), workbasket.getDomain());
      task.setClassificationSummary(classification.asSummary());

      ObjectReferenceImpl.validate(task.getPrimaryObjRef(), "primary ObjectReference", "Task");
      applyTaskSettingsOnTaskCreation(task, classification);

      persistCreatedTask(task);

      createTaskCreatedHistoryEvent(task);

      task = (TaskImpl) postprocessTaskCreation(task);
    } finally {
      kadaiEngine.returnConnection();
    }
    return task;
  }

  @Override
  public Task getTask(String id) throws NotAuthorizedOnWorkbasketException, TaskNotFoundException {
    try {
      kadaiEngine.openConnection();

      TaskImpl resultTask = taskMapper.findById(id);
      if (resultTask != null) {
        WorkbasketQueryImpl query = (WorkbasketQueryImpl) workbasketService.createWorkbasketQuery();
        query.setUsedToAugmentTasks(true);
        String workbasketId = resultTask.getWorkbasketSummary().getId();
        List<WorkbasketSummary> workbaskets =
            query.idIn(workbasketId).callerHasPermissions(WorkbasketPermission.READTASKS).list();
        if (workbaskets.isEmpty()) {
          throw new NotAuthorizedOnWorkbasketException(
              kadaiEngine.getEngine().getCurrentUserContext().getUserId(),
              workbasketId,
              WorkbasketPermission.READ,
              WorkbasketPermission.READTASKS);
        } else {
          resultTask.setWorkbasketSummary(workbaskets.get(0));
        }

        List<AttachmentImpl> attachmentImpls =
            attachmentMapper.findAttachmentsByTaskId(resultTask.getId());
        if (attachmentImpls == null) {
          attachmentImpls = new ArrayList<>();
        }
        List<ObjectReferenceImpl> secondaryObjectReferences =
            objectReferenceMapper.findObjectReferencesByTaskId(resultTask.getId());
        if (secondaryObjectReferences == null) {
          secondaryObjectReferences = new ArrayList<>();
        }
        Map<String, ClassificationSummary> classificationSummariesById =
            findClassificationForTaskImplAndAttachments(resultTask, attachmentImpls);
        addClassificationSummariesToAttachments(attachmentImpls, classificationSummariesById);
        resultTask.setAttachments(new ArrayList<>(attachmentImpls));
        resultTask.setSecondaryObjectReferences(new ArrayList<>(secondaryObjectReferences));
        String classificationId = resultTask.getClassificationSummary().getId();
        ClassificationSummary classification = classificationSummariesById.get(classificationId);
        if (classification == null) {
          throw new SystemException(
              "Could not find a Classification for task " + resultTask.getId());
        }

        resultTask.setClassificationSummary(classification);

        if (kadaiEngine.getEngine().getConfiguration().isAddAdditionalUserInfo()) {
          addOwnerAndCreatorLongNames(resultTask);
        }
        return resultTask;
      } else {
        throw new TaskNotFoundException(id);
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public Task transfer(String taskId, String destinationWorkbasketId, boolean setTransferFlag)
      throws TaskNotFoundException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          TransferCheckException,
          ConcurrencyException {
    return taskTransferrer.transfer(taskId, destinationWorkbasketId, setTransferFlag);
  }

  @Override
  public Task transfer(String taskId, String workbasketKey, String domain, boolean setTransferFlag)
      throws TaskNotFoundException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          TransferCheckException,
          ConcurrencyException {
    return taskTransferrer.transfer(taskId, workbasketKey, domain, setTransferFlag);
  }

  @Override
  public Task transferWithOwner(
      String taskId, String destinationWorkbasketId, String owner, boolean setTransferFlag)
      throws TaskNotFoundException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          TransferCheckException,
          ConcurrencyException {
    return taskTransferrer.transferWithOwner(
        taskId, destinationWorkbasketId, owner, setTransferFlag);
  }

  @Override
  public Task transferWithOwner(
      String taskId, String workbasketKey, String domain, String owner, boolean setTransferFlag)
      throws TaskNotFoundException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          TransferCheckException,
          ConcurrencyException {
    return taskTransferrer.transferWithOwner(taskId, workbasketKey, domain, owner, setTransferFlag);
  }

  @Override
  public Task setTaskRead(String taskId, boolean isRead)
      throws TaskNotFoundException, NotAuthorizedOnWorkbasketException {
    TaskImpl task;
    try {
      kadaiEngine.openConnection();
      // checks existence and authorization
      getTask(taskId);
      // only IS_READ and MODIFIED are written, so no concurrent modification can be overwritten
      taskMapper.setRead(taskId, isRead, Instant.now().truncatedTo(ChronoUnit.MILLIS));
      task = (TaskImpl) getTask(taskId);
      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug("Method setTaskRead() set read property of Task '{}' to {} ", task, isRead);
      }
      return task;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public TaskQuery createTaskQuery() {
    return new TaskQueryImpl(kadaiEngine);
  }

  @Override
  public TaskCommentQuery createTaskCommentQuery() {
    return new TaskCommentQueryImpl(kadaiEngine);
  }

  @Override
  public Task newTask() {
    return newTask(null);
  }

  @Override
  public Task newTask(String workbasketId) {
    TaskImpl task = new TaskImpl();
    WorkbasketSummaryImpl wb = new WorkbasketSummaryImpl();
    wb.setId(workbasketId);
    task.setWorkbasketSummary(wb);
    task.setCallbackState(CallbackState.NONE);
    return task;
  }

  @Override
  public Task newTask(String workbasketKey, String domain) {
    TaskImpl task = new TaskImpl();
    WorkbasketSummaryImpl wb = new WorkbasketSummaryImpl();
    wb.setKey(workbasketKey);
    wb.setDomain(domain);
    task.setWorkbasketSummary(wb);
    return task;
  }

  @Override
  public TaskComment newTaskComment(String taskId) {
    return taskCommentService.newTaskComment(taskId);
  }

  @Override
  public Attachment newAttachment() {
    return new AttachmentImpl();
  }

  @Override
  public ObjectReference newObjectReference() {
    return new ObjectReferenceImpl();
  }

  @Override
  public ObjectReference newObjectReference(
      String company, String system, String systemInstance, String type, String value) {
    return new ObjectReferenceImpl(company, system, systemInstance, type, value);
  }

  @Override
  public Task updateTask(Task task)
      throws InvalidArgumentException,
          TaskNotFoundException,
          ConcurrencyException,
          AttachmentPersistenceException,
          ObjectReferencePersistenceException,
          ClassificationNotFoundException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          ServiceLevelViolationException {
    String userId = kadaiEngine.getEngine().getCurrentUserContext().getUserId();
    TaskImpl newTaskImpl = (TaskImpl) task;
    try {
      kadaiEngine.openConnection();
      TaskImpl oldTaskImpl = (TaskImpl) getTask(newTaskImpl.getId());
      final ExpectedTaskModification expected = ExpectedTaskModification.of(oldTaskImpl);

      checkConcurrencyAndSetModified(newTaskImpl, oldTaskImpl);
      if (!checkEditTasksPerm(oldTaskImpl)) {
        throw new NotAuthorizedOnWorkbasketException(
            kadaiEngine.getEngine().getCurrentUserContext().getUserId(),
            oldTaskImpl.getWorkbasketSummary().getId(),
            WorkbasketPermission.EDITTASKS);
      }

      verifyServerOwnedTaskFieldsUnchanged(oldTaskImpl, newTaskImpl);
      restoreFieldsNotUpdatedByTaskMapper(oldTaskImpl, newTaskImpl);

      attachmentHandler.prepareAttachmentsOnTaskUpdate(newTaskImpl);
      objectReferenceHandler.prepareObjectReferencesOnTaskUpdate(newTaskImpl);
      ObjectReferenceImpl.validate(
          newTaskImpl.getPrimaryObjRef(), "primary ObjectReference", "Task");

      standardUpdateActions(oldTaskImpl, newTaskImpl);

      priorityServiceManager
          .calculatePriorityOfTask(newTaskImpl)
          .ifPresent(newTaskImpl::setPriority);

      // the Task is written first, so that nothing is written if it was modified concurrently
      if (!isUpdatedIfUnmodified(newTaskImpl, expected)) {
        throw new ConcurrencyException(newTaskImpl.getId());
      }
      attachmentHandler.persistAttachmentsOnTaskUpdate(newTaskImpl, oldTaskImpl);
      objectReferenceHandler.persistObjectReferencesOnTaskUpdate(newTaskImpl, oldTaskImpl);

      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug("Method updateTask() updated task '{}' for user '{}'.", task.getId(), userId);
      }

      eventPublisher.publishing(() ->
          new TaskUpdatedEvent(
              IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
              task,
              ObjectAttributeChangeDetector.determineChangesInAttributes(
                  oldTaskImpl, newTaskImpl)));

    } finally {
      kadaiEngine.returnConnection();
    }
    return task;
  }

  @Override
  public BulkOperationResults<String, KadaiException> transferTasks(
      String destinationWorkbasketId, List<String> taskIds, boolean setTransferFlag)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException {
    return taskTransferrer.transfer(taskIds, destinationWorkbasketId, setTransferFlag);
  }

  @Override
  public BulkOperationResults<String, KadaiException> transferTasks(
      String destinationWorkbasketKey,
      String destinationWorkbasketDomain,
      List<String> taskIds,
      boolean setTransferFlag)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException {
    return taskTransferrer.transfer(
        taskIds, destinationWorkbasketKey, destinationWorkbasketDomain, setTransferFlag);
  }

  @Override
  public BulkOperationResults<String, KadaiException> transferTasksWithOwner(
      String destinationWorkbasketId, List<String> taskIds, String owner, boolean setTransferFlag)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException {
    return taskTransferrer.transferWithOwner(
        taskIds, destinationWorkbasketId, owner, setTransferFlag);
  }

  @Override
  public BulkOperationResults<String, KadaiException> transferTasksWithOwner(
      String destinationWorkbasketKey,
      String destinationWorkbasketDomain,
      List<String> taskIds,
      String owner,
      boolean setTransferFlag)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException {
    return taskTransferrer.transferWithOwner(
        taskIds, destinationWorkbasketKey, destinationWorkbasketDomain, owner, setTransferFlag);
  }

  @SuppressWarnings("checkstyle:LambdaParameterName")
  @Override
  public BulkOperationResults<String, KadaiException> transferTasksToOwner(
      String ownerId, List<String> taskIds) throws InvalidArgumentException {
    if (taskIds == null || taskIds.isEmpty()) {
      throw new InvalidArgumentException("TaskIds must not be null or empty.");
    }
    if (ownerId == null || ownerId.isEmpty()) {
      throw new InvalidArgumentException("OwnerId must not be null or empty.");
    }

    // Group task IDs by their current workbasket ID
    Map<String, List<String>> taskIdsByWorkbasketId = new HashMap<>();
    BulkOperationResults<String, KadaiException> aggregatedResults = new BulkOperationResults<>();

    for (String taskId : taskIds) {
      if (taskId == null || taskId.isEmpty()) {
        aggregatedResults.addError(taskId, new TaskNotFoundException(taskId));
        continue;
      }
      try {
        Task task = getTask(taskId);
        String workbasketId = task.getWorkbasketSummary().getId();
        taskIdsByWorkbasketId
            .computeIfAbsent(workbasketId, ignore -> new ArrayList<>())
            .add(taskId);
      } catch (TaskNotFoundException | NotAuthorizedOnWorkbasketException e) {
        aggregatedResults.addError(taskId, e);
      }
    }

    // Transfer tasks per workbasket
    for (Map.Entry<String, List<String>> entry : taskIdsByWorkbasketId.entrySet()) {
      String workbasketId = entry.getKey();
      List<String> wbTaskIds = entry.getValue();
      try {
        BulkOperationResults<String, KadaiException> result =
            transferTasksWithOwner(workbasketId, wbTaskIds, ownerId, true);
        aggregatedResults.addAllErrors(result);
      } catch (WorkbasketNotFoundException | NotAuthorizedOnWorkbasketException e) {
        for (String taskId : wbTaskIds) {
          aggregatedResults.addError(taskId, e);
        }
      }
    }

    return aggregatedResults;
  }

  @Override
  public Task reopen(String taskId)
      throws TaskNotFoundException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          ReopenTaskWithCallbackException,
          ConcurrencyException {
    try {
      kadaiEngine.openConnection();
      String userId = kadaiEngine.getEngine().getCurrentUserContext().getUserId();
      String userLongName = null;
      if (kadaiEngine.getEngine().getConfiguration().isAddAdditionalUserInfo()) {
        User user = userMapper.findById(userId);
        if (user != null) {
          userLongName = user.getLongName();
        }
      }
      for (int attempt = 1; ; attempt++) {
        TaskImpl task = (TaskImpl) getTask(taskId);
        if (!checkEditTasksPerm(task)) {
          throw new NotAuthorizedOnWorkbasketException(
              userId, task.getWorkbasketSummary().getId(), WorkbasketPermission.EDITTASKS);
        }

        final TaskImpl oldTask = duplicateTaskExactly(task);
        final ExpectedTaskModification expected = ExpectedTaskModification.of(task);

        final TaskState[] nonFinalEndStates =
            Arrays.stream(END_STATES)
                .filter(not(TaskState::isFinalState))
                .toArray(TaskState[]::new);

        if (!task.getState().in(nonFinalEndStates)) {
          throw new InvalidTaskStateException(
              oldTask.getId(), oldTask.getState(), nonFinalEndStates);
        }

        if (oldTask.getCallbackState() != null
            && oldTask.getCallbackState() != CallbackState.NONE) {
          throw new ReopenTaskWithCallbackException(oldTask.getId());
        }

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        reopenActionsOnTask(
            task,
            userId,
            userLongName,
            now,
            TaskModifiedTimestamps.next(now, task.getModified()));
        if (isUpdatedIfUnmodified(task, expected)) {
          if (LOGGER.isDebugEnabled()) {
            LOGGER.debug("Task '{}' reopened by user '{}'.", task.getId(), userId);
          }

          eventPublisher.publishing(() ->
              new TaskReopenedEvent(
                  IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
                  task,
                  ObjectAttributeChangeDetector.determineChangesInAttributes(oldTask, task)));
          return task;
        }
        TaskModifiedTimestamps.checkRetry(taskId, attempt, "reopen");
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public BulkOperationResults<String, KadaiException> distribute(
      String sourceWorkbasketId,
      List<String> taskIds,
      List<String> destinationWorkbasketIds,
      String distributionStrategyName,
      Map<String, Object> additionalInformation)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          TaskNotFoundException,
          InvalidTaskStateException {
    return taskDistributor.distribute(
        sourceWorkbasketId,
        taskIds,
        destinationWorkbasketIds,
        distributionStrategyName,
        additionalInformation);
  }

  @Override
  public BulkOperationResults<String, KadaiException> distribute(
      String sourceWorkbasketId,
      List<String> destinationWorkbasketIds,
      String distributionStrategyName,
      Map<String, Object> additionalInformation)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          TaskNotFoundException,
          InvalidTaskStateException {
    return taskDistributor.distribute(
        sourceWorkbasketId,
        destinationWorkbasketIds,
        distributionStrategyName,
        additionalInformation);
  }

  @Override
  public BulkOperationResults<String, KadaiException> distribute(String sourceWorkbasketId)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          TaskNotFoundException,
          InvalidTaskStateException {
    return taskDistributor.distribute(sourceWorkbasketId);
  }

  @Override
  public BulkOperationResults<String, KadaiException> distribute(
      String sourceWorkbasketId, List<String> taskIds)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          TaskNotFoundException,
          InvalidTaskStateException {
    return taskDistributor.distribute(sourceWorkbasketId, taskIds);
  }

  @Override
  public BulkOperationResults<String, KadaiException> distributeWithStrategy(
      String sourceWorkbasketId,
      String distributionStrategyName,
      Map<String, Object> additionalInformation)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          TaskNotFoundException {
    return taskDistributor.distributeWithStrategy(
        sourceWorkbasketId, distributionStrategyName, additionalInformation);
  }

  @Override
  public BulkOperationResults<String, KadaiException> distributeWithStrategy(
      String sourceWorkbasketId,
      List<String> taskIds,
      String distributionStrategyName,
      Map<String, Object> additionalInformation)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          TaskNotFoundException {
    return taskDistributor.distributeWithStrategy(
        sourceWorkbasketId, taskIds, distributionStrategyName, additionalInformation);
  }

  @Override
  public BulkOperationResults<String, KadaiException> distributeWithDestinations(
      String sourceWorkbasketId, List<String> destinationWorkbasketIds)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          TaskNotFoundException {
    return taskDistributor.distributeWithDestinations(sourceWorkbasketId, destinationWorkbasketIds);
  }

  @Override
  public BulkOperationResults<String, KadaiException> distributeWithDestinations(
      String sourceWorkbasketId, List<String> taskIds, List<String> destinationWorkbasketIds)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          NotAuthorizedOnWorkbasketException,
          TaskNotFoundException {
    return taskDistributor.distributeWithDestinations(
        sourceWorkbasketId, taskIds, destinationWorkbasketIds);
  }

  @Override
  public void deleteTask(String taskId)
      throws TaskNotFoundException,
          NotAuthorizedException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          InvalidCallbackStateException {
    deleteTask(taskId, false);
  }

  @Override
  public void forceDeleteTask(String taskId)
      throws TaskNotFoundException,
          NotAuthorizedException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          InvalidCallbackStateException {
    deleteTask(taskId, true);
  }

  @Override
  public Optional<Task> selectAndClaim(TaskQuery taskQuery)
      throws NotAuthorizedOnWorkbasketException {
    ((TaskQueryImpl) taskQuery).selectAndClaimEquals(true);
    try {
      return kadaiEngine.executeInDatabaseConnection(
          CheckedSupplier.rethrowing(() ->
              Optional.ofNullable(taskQuery.single())
                  .map(TaskSummary::getId)
                  .map(CheckedFunction.rethrowing(this::claim))));
    } catch (IllegalArgumentException e) {
      throw e;
    } catch (Exception e) {
      return Optional.empty();
    }
  }

  @Override
  public BulkOperationResults<String, KadaiException> deleteTasks(List<String> taskIds)
      throws InvalidArgumentException, NotAuthorizedException {

    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.ADMIN);

    try {
      kadaiEngine.openConnection();
      if (taskIds == null) {
        throw new InvalidArgumentException("List of TaskIds must not be null.");
      }
      taskIds = new ArrayList<>(taskIds);

      BulkOperationResults<String, KadaiException> bulkLog = new BulkOperationResults<>();

      if (taskIds.isEmpty()) {
        return bulkLog;
      }

      removeInvalidTasksForTaskDeletionById(
          bulkLog, taskIds, taskMapper.findExistingTasks(taskIds, null));

      if (!taskIds.isEmpty()) {
        attachmentMapper.deleteMultipleByTaskIds(taskIds);
        objectReferenceMapper.deleteMultipleByTaskIds(taskIds);
        taskMapper.deleteMultiple(taskIds);

        final List<String> finalTaskIds = taskIds;
        eventPublisher.publishingAll(() ->
            finalTaskIds.stream()
                .map(taskId ->
                    new TaskDeletedEvent(
                        IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
                        newTask().asSummary(),
                        taskId))
                .collect(toList()));
      }
      return bulkLog;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public BulkOperationResults<String, KadaiException> completeTasks(List<String> taskIds)
      throws InvalidArgumentException {
    return completeTasks(taskIds, false);
  }

  @Override
  public BulkOperationResults<String, KadaiException> forceCompleteTasks(List<String> taskIds)
      throws InvalidArgumentException {
    return completeTasks(taskIds, true);
  }

  @Override
  public BulkOperationResults<String, KadaiException> forceTerminateTasks(List<String> taskIds)
      throws InvalidArgumentException, NotAuthorizedException {
    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.ADMIN, KadaiRole.TASK_ADMIN);
    try {
      kadaiEngine.openConnection();
      if (taskIds == null) {
        throw new InvalidArgumentException("TaskIds can't be used as NULL-Parameter.");
      }
      BulkOperationResults<String, KadaiException> bulkLog = new BulkOperationResults<>();

      if (taskIds.isEmpty()) {
        return bulkLog;
      }

      List<String> remainingTaskIds = taskIds.stream().distinct().toList();
      for (int attempt = 1; !remainingTaskIds.isEmpty(); attempt++) {
        List<TaskSummaryImpl> taskSummaries =
            filterNotExistingTaskIds(remainingTaskIds, bulkLog)
                .filter(
                    addErrorToBulkLog(
                        summary -> {
                          if (summary.getState().isEndState()) {
                            throw new InvalidTaskStateException(
                                summary.getId(),
                                summary.getState(),
                                EnumUtil.allValuesExceptFor(END_STATES));
                          }
                        },
                        bulkLog))
                .toList();

        remainingTaskIds =
            selectTaskIdsToRetry(
                updateTasksToBeTerminated(taskSummaries), attempt, bulkLog, "terminate");
      }

      return bulkLog;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  @Deprecated(forRemoval = true, since = "11.0.0")
  @SuppressWarnings({"deprecation", "removal"})
  public List<String> updateTasks(
      List<String> taskIds, Map<TaskCustomField, String> customFieldsToUpdate)
      throws InvalidArgumentException {

    validateCustomFields(customFieldsToUpdate);
    TaskCustomPropertySelector fieldSelector = new TaskCustomPropertySelector();
    TaskImpl updatedTask = initUpdatedTask(customFieldsToUpdate, fieldSelector);

    try {
      kadaiEngine.openConnection();

      // use query in order to find only those tasks that are visible to the current user
      List<TaskSummary> taskSummaries = getTasksToChange(taskIds);

      List<TaskSummary> tasksWithPermissions = new ArrayList<>();
      for (TaskSummary taskSummary : taskSummaries) {
        if (checkEditTasksPerm(taskSummary)) {
          tasksWithPermissions.add(taskSummary);
        }
      }

      List<String> changedTasks = new ArrayList<>();
      if (!tasksWithPermissions.isEmpty()) {
        changedTasks = tasksWithPermissions.stream().map(TaskSummary::getId).toList();
        taskMapper.updateTasks(
            changedTasks,
            updatedTask,
            fieldSelector,
            Instant.now().truncatedTo(ChronoUnit.MILLIS));
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug("updateTasks() updated the following tasks: {} ", changedTasks);
        }

      } else {
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug("updateTasks() found no tasks for update ");
        }
      }
      return changedTasks;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public Task cancelTask(String taskId)
      throws TaskNotFoundException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          ConcurrencyException {
    try {
      kadaiEngine.openConnection();
      if (taskId == null || taskId.isEmpty()) {
        throw new TaskNotFoundException(taskId);
      }
      for (int attempt = 1; ; attempt++) {
        TaskImpl cancelledTask = (TaskImpl) getTask(taskId);
        final ExpectedTaskModification expected = ExpectedTaskModification.of(cancelledTask);
        TaskState state = cancelledTask.getState();
        if (state.isEndState()) {
          throw new InvalidTaskStateException(
              taskId, state, EnumUtil.allValuesExceptFor(END_STATES));
        }

        terminateCancelCommonActions(cancelledTask, CANCELLED);
        cancelledTask =
            (TaskImpl) taskEndstatePreprocessorManager.processTaskBeforeEndstate(cancelledTask);
        if (isUpdatedIfUnmodified(cancelledTask, expected)) {
          if (LOGGER.isDebugEnabled()) {
            LOGGER.debug(
                "Task '{}' cancelled by user '{}'.",
                cancelledTask.getId(),
                kadaiEngine.getEngine().getCurrentUserContext().getUserId());
          }
          final TaskImpl finalCancelledTask = cancelledTask;
          eventPublisher.publishing(() ->
              new TaskCancelledEvent(
                  IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
                  finalCancelledTask));
          return cancelledTask;
        }
        TaskModifiedTimestamps.checkRetry(taskId, attempt, "cancel");
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public TaskComment createTaskComment(TaskComment taskComment)
      throws TaskNotFoundException, InvalidArgumentException, NotAuthorizedOnWorkbasketException {
    return taskCommentService.createTaskComment(taskComment);
  }

  @Override
  public BulkOperationResults<String, KadaiException> createTaskCommentsBulk(
      List<String> taskIds, String text) throws InvalidArgumentException {
    return taskCommentService.createTaskCommentsBulk(taskIds, text);
  }

  @Override
  public TaskComment updateTaskComment(TaskComment taskComment)
      throws ConcurrencyException,
          TaskCommentNotFoundException,
          TaskNotFoundException,
          InvalidArgumentException,
          NotAuthorizedOnTaskCommentException,
          NotAuthorizedOnWorkbasketException {
    return taskCommentService.updateTaskComment(taskComment);
  }

  @Override
  public void deleteTaskComment(String taskCommentId)
      throws TaskCommentNotFoundException,
          TaskNotFoundException,
          InvalidArgumentException,
          NotAuthorizedOnTaskCommentException,
          NotAuthorizedOnWorkbasketException {
    taskCommentService.deleteTaskComment(taskCommentId);
  }

  @Override
  public TaskComment getTaskComment(String taskCommentid)
      throws TaskCommentNotFoundException,
          TaskNotFoundException,
          InvalidArgumentException,
          NotAuthorizedOnWorkbasketException {
    return taskCommentService.getTaskComment(taskCommentid);
  }

  @Override
  public List<TaskComment> getTaskComments(String taskId)
      throws TaskNotFoundException, NotAuthorizedOnWorkbasketException {

    return taskCommentService.getTaskComments(taskId);
  }

  @Override
  public BulkOperationResults<String, KadaiException> setCallbackStateForTasks(
      List<String> externalIds, CallbackState state) {

    try {
      kadaiEngine.openConnection();

      BulkOperationResults<String, KadaiException> bulkLog = new BulkOperationResults<>();

      if (externalIds == null || externalIds.isEmpty()) {
        return bulkLog;
      }

      List<MinimalTaskSummary> taskSummaries = taskMapper.findExistingTasks(null, externalIds);

      Iterator<String> taskIdIterator = new ArrayList<>(externalIds).iterator();
      while (taskIdIterator.hasNext()) {
        removeSingleTaskForCallbackStateByExternalId(bulkLog, taskSummaries, taskIdIterator, state);
      }
      if (!externalIds.isEmpty()) {
        taskMapper.setCallbackStateMultiple(externalIds, state);
      }
      return bulkLog;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public BulkOperationResults<String, KadaiException> setOwnerOfTasks(
      String owner, List<String> taskIds) {

    BulkOperationResults<String, KadaiException> bulkLog = new BulkOperationResults<>();
    if (taskIds == null || taskIds.isEmpty()) {
      return bulkLog;
    }

    try {
      kadaiEngine.openConnection();
      int updatedTasks = 0;
      Collection<String> remainingTaskIds = taskIds;
      for (int attempt = 1; !remainingTaskIds.isEmpty(); attempt++) {
        Pair<List<MinimalTaskSummary>, BulkLog> existingAndAuthorizedTasks =
            getMinimalTaskSummaries(remainingTaskIds);
        bulkLog.addAllErrors(existingAndAuthorizedTasks.getRight());
        Pair<List<MinimalTaskSummary>, BulkLog> tasksToUpdate =
            filterOutTasksWhichAreInInvalidState(existingAndAuthorizedTasks.getLeft());
        bulkLog.addAllErrors(tasksToUpdate.getRight());

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        Set<String> updatedTaskIds =
            GuardedTaskBatchUpdate.execute(
                kadaiEngine,
                tasksToUpdate.getLeft(),
                (mapper, task) ->
                    mapper.updateOwnerIfUnmodified(
                        owner,
                        TaskModifiedTimestamps.next(now, task.getModified()),
                        ExpectedTaskModification.of(task.getTaskId(), task.getModified())));
        updatedTasks += updatedTaskIds.size();
        remainingTaskIds =
            selectTaskIdsToRetry(
                tasksToUpdate.getLeft().stream()
                    .map(MinimalTaskSummary::getTaskId)
                    .filter(not(updatedTaskIds::contains))
                    .toList(),
                attempt,
                bulkLog,
                "set the owner of");
      }

      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug(
            "Received the Request to set owner on {} tasks, actually modified tasks = {}"
                + ", could not set owner on {} tasks.",
            taskIds.size(),
            updatedTasks,
            bulkLog.getFailedIds().size());
      }

      return bulkLog;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public BulkOperationResults<String, KadaiException> setPlannedPropertyOfTasks(
      Instant planned, List<String> argTaskIds) {

    BulkLog bulkLog = new BulkLog();
    if (argTaskIds == null || argTaskIds.isEmpty()) {
      return bulkLog;
    }
    try {
      kadaiEngine.openConnection();
      Pair<List<MinimalTaskSummary>, BulkLog> resultsPair = getMinimalTaskSummaries(argTaskIds);
      List<MinimalTaskSummary> tasksToModify = resultsPair.getLeft();
      bulkLog.addAllErrors(resultsPair.getRight());
      BulkLog errorsFromProcessing =
          serviceLevelHandler.setPlannedPropertyOfTasksImpl(planned, tasksToModify);
      bulkLog.addAllErrors(errorsFromProcessing);
      return bulkLog;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public Task terminateTask(String taskId)
      throws TaskNotFoundException,
          NotAuthorizedException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          ConcurrencyException {

    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.ADMIN, KadaiRole.TASK_ADMIN);

    try {
      kadaiEngine.openConnection();
      if (taskId == null || taskId.isEmpty()) {
        throw new TaskNotFoundException(taskId);
      }
      for (int attempt = 1; ; attempt++) {
        TaskImpl terminatedTask = (TaskImpl) getTask(taskId);
        final ExpectedTaskModification expected = ExpectedTaskModification.of(terminatedTask);
        TaskState state = terminatedTask.getState();
        if (state.isEndState()) {
          throw new InvalidTaskStateException(
              taskId, state, EnumUtil.allValuesExceptFor(END_STATES));
        }

        terminateCancelCommonActions(terminatedTask, TERMINATED);
        terminatedTask =
            (TaskImpl) taskEndstatePreprocessorManager.processTaskBeforeEndstate(terminatedTask);
        if (isUpdatedIfUnmodified(terminatedTask, expected)) {
          if (LOGGER.isDebugEnabled()) {
            LOGGER.debug(
                "Task '{}' terminated by user '{}'.",
                terminatedTask.getId(),
                kadaiEngine.getEngine().getCurrentUserContext().getUserId());
          }
          final TaskImpl finalTerminatedTask = terminatedTask;
          eventPublisher.publishing(() ->
              new TaskTerminatedEvent(
                  IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
                  finalTerminatedTask));
          return terminatedTask;
        }
        TaskModifiedTimestamps.checkRetry(taskId, attempt, "terminate");
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  public List<String> findTasksIdsAffectedByClassificationChange(String classificationId) {
    // tasks directly affected
    List<TaskSummary> tasksAffectedDirectly =
        createTaskQuery().classificationIdIn(classificationId).stateIn(READY, CLAIMED).list();

    // tasks indirectly affected via attachments
    List<Pair<String, Instant>> affectedPairs =
        tasksAffectedDirectly.stream()
            .map(t -> Pair.of(t.getId(), t.getPlanned()))
            .collect(toList());
    // tasks indirectly affected via attachments
    List<Pair<String, Instant>> taskIdsAndPlannedFromAttachments =
        attachmentMapper.findTaskIdsAndPlannedAffectedByClassificationChange(classificationId);

    List<String> taskIdsFromAttachments =
        taskIdsAndPlannedFromAttachments.stream().map(Pair::getLeft).toList();
    List<Pair<String, Instant>> filteredTaskIdsAndPlannedFromAttachments =
        taskIdsFromAttachments.isEmpty()
            ? new ArrayList<>()
            : taskMapper.filterTaskIdsForReadyAndClaimed(taskIdsFromAttachments);
    affectedPairs.addAll(filteredTaskIdsAndPlannedFromAttachments);
    //  sort all affected tasks according to the planned instant
    List<String> affectedTaskIds =
        affectedPairs.stream()
            .sorted(Comparator.comparing(Pair::getRight))
            .distinct()
            .map(Pair::getLeft)
            .toList();

    if (LOGGER.isDebugEnabled()) {
      LOGGER.debug(
          "the following tasks are affected by the update of classification {} : {}",
          classificationId,
          affectedTaskIds);
    }
    return affectedTaskIds;
  }

  public void refreshPriorityAndDueDatesOfTasksOnClassificationUpdate(
      List<String> taskIds, boolean serviceLevelChanged, boolean priorityChanged) {
    Pair<List<MinimalTaskSummary>, BulkLog> resultsPair = getMinimalTaskSummaries(taskIds);
    List<MinimalTaskSummary> tasks = resultsPair.getLeft();
    try {
      kadaiEngine.openConnection();
      Set<String> adminAccessIds =
          kadaiEngine.getEngine().getConfiguration().getRoleMap().get(KadaiRole.ADMIN);
      if (adminAccessIds.contains(kadaiEngine.getEngine().getCurrentUserContext().getUserId())) {
        serviceLevelHandler.refreshPriorityAndDueDatesOfTasks(
            tasks, serviceLevelChanged, priorityChanged);
      } else {
        kadaiEngine
            .getEngine()
            .runAsAdmin(() ->
                serviceLevelHandler.refreshPriorityAndDueDatesOfTasks(
                    tasks, serviceLevelChanged, priorityChanged));
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public BulkOperationResults<String, KadaiException> bulkUpdateTasks(
      List<String> taskIds, TaskPatch taskPatch) {
    BulkOperationResults<String, KadaiException> bulkLog = new BulkOperationResults<>();

    for (String taskId : taskIds) {
      try {
        TaskImpl oldTaskImpl = (TaskImpl) getTask(taskId);
        TaskImpl newTaskImpl = applyTaskPatch(taskPatch, duplicateTaskExactly(oldTaskImpl));
        updateTask(newTaskImpl);
      } catch (KadaiException e) {
        bulkLog.addError(taskId, e);
      }
    }

    return bulkLog;
  }

  public static TaskImpl applyTaskPatch(TaskPatch patch, TaskImpl task) {
    if (patch == null || task == null) {
      return task;
    }

    if (patch.received() != null) {
      task.setReceived(patch.received());
    }
    if (patch.planned() != null) {
      task.setPlanned(patch.planned());
    }
    if (patch.due() != null) {
      task.setDue(patch.due());
    }

    if (patch.name() != null) {
      task.setName(patch.name());
    }
    if (patch.note() != null) {
      task.setNote(patch.note());
    }
    if (patch.description() != null) {
      task.setDescription(patch.description());
    }
    if (patch.classificationSummary() != null) {
      task.setClassificationSummary(patch.classificationSummary());
    }
    if (patch.workbasketSummary() != null) {
      task.setWorkbasketSummary(patch.workbasketSummary());
    }
    if (patch.businessProcessId() != null) {
      task.setBusinessProcessId(patch.businessProcessId());
    }
    if (patch.parentBusinessProcessId() != null) {
      task.setParentBusinessProcessId(patch.parentBusinessProcessId());
    }
    if (patch.primaryObjRef() != null) {
      task.setPrimaryObjRef(patch.primaryObjRef());
    }
    if (patch.manualPriority() != null) {
      task.setManualPriority(patch.manualPriority());
    }
    if (patch.isRead() != null) {
      task.setRead(patch.isRead());
    }
    if (patch.secondaryObjectReferences() != null) {
      task.setSecondaryObjectReferences(
          patch.secondaryObjectReferences().stream()
              .map(ObjectReference::copy)
              .collect(Collectors.toList()));
    }

    // Custom string fields
    if (patch.custom1() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_1, patch.custom1());
    }
    if (patch.custom2() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_2, patch.custom2());
    }
    if (patch.custom3() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_3, patch.custom3());
    }
    if (patch.custom4() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_4, patch.custom4());
    }
    if (patch.custom5() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_5, patch.custom5());
    }
    if (patch.custom6() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_6, patch.custom6());
    }
    if (patch.custom7() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_7, patch.custom7());
    }
    if (patch.custom8() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_8, patch.custom8());
    }
    if (patch.custom9() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_9, patch.custom9());
    }
    if (patch.custom10() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_10, patch.custom10());
    }
    if (patch.custom11() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_11, patch.custom11());
    }
    if (patch.custom12() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_12, patch.custom12());
    }
    if (patch.custom13() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_13, patch.custom13());
    }
    if (patch.custom14() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_14, patch.custom14());
    }
    if (patch.custom15() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_15, patch.custom15());
    }
    if (patch.custom16() != null) {
      task.setCustomField(TaskCustomField.CUSTOM_16, patch.custom16());
    }

    // Custom int fields
    if (patch.customInt1() != null) {
      task.setCustomIntField(TaskCustomIntField.CUSTOM_INT_1, patch.customInt1());
    }
    if (patch.customInt2() != null) {
      task.setCustomIntField(TaskCustomIntField.CUSTOM_INT_2, patch.customInt2());
    }
    if (patch.customInt3() != null) {
      task.setCustomIntField(TaskCustomIntField.CUSTOM_INT_3, patch.customInt3());
    }
    if (patch.customInt4() != null) {
      task.setCustomIntField(TaskCustomIntField.CUSTOM_INT_4, patch.customInt4());
    }
    if (patch.customInt5() != null) {
      task.setCustomIntField(TaskCustomIntField.CUSTOM_INT_5, patch.customInt5());
    }
    if (patch.customInt6() != null) {
      task.setCustomIntField(TaskCustomIntField.CUSTOM_INT_6, patch.customInt6());
    }
    if (patch.customInt7() != null) {
      task.setCustomIntField(TaskCustomIntField.CUSTOM_INT_7, patch.customInt7());
    }
    if (patch.customInt8() != null) {
      task.setCustomIntField(TaskCustomIntField.CUSTOM_INT_8, patch.customInt8());
    }

    if (patch.customAttributes() != null) {
      task.setCustomAttributeMap(patch.customAttributes());
    }
    if (patch.callbackInfo() != null) {
      task.setCallbackInfo(patch.callbackInfo());
    }

    return task;
  }

  Pair<List<MinimalTaskSummary>, BulkLog> filterTasksAuthorizedForAndLogErrorsForNotAuthorized(
      List<MinimalTaskSummary> existingTasks) {
    BulkLog bulkLog = new BulkLog();
    // check authorization only for non-admin or task-admin users
    if (kadaiEngine.getEngine().isUserInRole(KadaiRole.ADMIN, KadaiRole.TASK_ADMIN)) {
      return Pair.of(existingTasks, bulkLog);
    } else {
      List<String> accessIds = kadaiEngine.getEngine().getCurrentUserContext().getAccessIds();
      List<Pair<String, String>> taskAndWorkbasketIdsNotAuthorizedFor =
          taskMapper.getTaskAndWorkbasketIdsNotAuthorizedFor(existingTasks, accessIds);
      String userId = kadaiEngine.getEngine().getCurrentUserContext().getUserId();

      for (Pair<String, String> taskAndWorkbasketIds : taskAndWorkbasketIdsNotAuthorizedFor) {
        bulkLog.addError(
            taskAndWorkbasketIds.getLeft(),
            new NotAuthorizedOnWorkbasketException(
                userId, taskAndWorkbasketIds.getRight(), WorkbasketPermission.READ));
      }

      Set<String> taskIdsToRemove =
          taskAndWorkbasketIdsNotAuthorizedFor.stream()
              .map(Pair::getLeft)
              .collect(Collectors.toSet());
      List<MinimalTaskSummary> tasksAuthorizedFor =
          existingTasks.stream().filter(not(t -> taskIdsToRemove.contains(t.getTaskId()))).toList();
      return Pair.of(tasksAuthorizedFor, bulkLog);
    }
  }

  Pair<List<MinimalTaskSummary>, BulkLog> getMinimalTaskSummaries(Collection<String> argTaskIds) {
    BulkLog bulkLog = new BulkLog();
    // remove duplicates
    Set<String> taskIds = new HashSet<>(argTaskIds);
    // get existing tasks
    List<MinimalTaskSummary> minimalTaskSummaries = taskMapper.findExistingTasks(taskIds, null);
    bulkLog.addAllErrors(addExceptionsForNonExistingTasksToBulkLog(taskIds, minimalTaskSummaries));
    Pair<List<MinimalTaskSummary>, BulkLog> filteredPair =
        filterTasksAuthorizedForAndLogErrorsForNotAuthorized(minimalTaskSummaries);
    bulkLog.addAllErrors(filteredPair.getRight());
    return Pair.of(filteredPair.getLeft(), bulkLog);
  }

  BulkLog addExceptionsForNonExistingTasksToBulkLog(
      Collection<String> requestTaskIds, List<MinimalTaskSummary> existingMinimalTaskSummaries) {
    BulkLog bulkLog = new BulkLog();
    Set<String> existingTaskIds =
        existingMinimalTaskSummaries.stream()
            .map(MinimalTaskSummary::getTaskId)
            .collect(Collectors.toSet());
    requestTaskIds.stream()
        .filter(not(existingTaskIds::contains))
        .forEach(taskId -> bulkLog.addError(taskId, new TaskNotFoundException(taskId)));
    return bulkLog;
  }

  List<TaskSummary> augmentTaskSummariesByContainedSummariesWithPartitioning(
      List<TaskSummaryImpl> taskSummaries) {
    // splitting Augmentation into steps of maximal 32000 tasks
    // reason: DB2 has a maximum for parameters in a query
    return CollectionUtil.partitionBasedOnSize(taskSummaries, 32000).stream()
        .map(this::appendComplexAttributesToTaskSummariesWithoutPartitioning)
        .flatMap(Collection::stream)
        .collect(toList());
  }

  private void createTaskCreatedHistoryEvent(TaskImpl createdTask) {
    eventPublisher.publishing(() ->
        new TaskCreatedEvent(
            IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
            createdTask,
            ObjectAttributeChangeDetector.determineChangesInAttributes(newTask(), createdTask)));
  }

  private static Predicate<TaskSummaryImpl> addErrorToBulkLog(
      CheckedConsumer<TaskSummaryImpl, KadaiException> checkedConsumer,
      BulkOperationResults<String, KadaiException> bulkLog) {
    return summary -> {
      try {
        checkedConsumer.accept(summary);
        return true;
      } catch (KadaiException e) {
        bulkLog.addError(summary.getId(), e);
        return false;
      }
    };
  }

  private static void terminateCancelCommonActions(TaskImpl task, TaskState targetState) {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    task.setModified(TaskModifiedTimestamps.next(now, task.getModified()));
    task.setCompleted(now);
    task.setState(targetState);
  }

  private static void claimActionsOnTask(
      TaskSummaryImpl task, String userId, String userLongName, Instant now, Instant modified) {
    task.setOwner(userId);
    task.setOwnerLongName(userLongName);
    task.setModified(modified);
    task.setClaimed(now);
    task.setRead(true);
    if (Set.of(READY_FOR_REVIEW, IN_REVIEW).contains(task.getState())) {
      task.setState(IN_REVIEW);
    } else {
      task.setState(CLAIMED);
    }
  }

  private static void cancelClaimActionsOnTask(
      TaskSummaryImpl task, Instant modified, boolean keepOwner) {
    if (!keepOwner) {
      task.setOwner(null);
      task.setOwnerLongName(null);
    }
    task.setModified(modified);
    task.setClaimed(null);
    task.setRead(true);
    if (task.getState() == IN_REVIEW) {
      task.setState(READY_FOR_REVIEW);
    } else {
      task.setState(READY);
    }
  }

  private void reopenActionsOnTask(
      TaskSummaryImpl task, String userId, String userLongName, Instant now, Instant modified) {
    task.setOwner(userId);
    task.setOwnerLongName(userLongName);
    task.setModified(modified);
    task.setClaimed(now);
    task.setState(CLAIMED);
    task.setCompleted(null);
    task.setRead(false);
    task.setReopened(true);
    if (!task.isManualPriorityActive()) {
      priorityServiceManager.calculatePriorityOfTask(task).ifPresent(task::setPriority);
    }
  }

  private static void completeActionsOnTask(
      TaskSummaryImpl task, String userId, Instant now, Instant modified) {
    task.setCompleted(now);
    task.setModified(modified);
    task.setState(TaskState.COMPLETED);
    task.setOwner(userId);
  }

  private static void checkIfTaskIsTerminatedOrCancelled(TaskSummary task)
      throws InvalidTaskStateException {
    if (task.getState().in(CANCELLED, TERMINATED)) {
      throw new InvalidTaskStateException(
          task.getId(), task.getState(), EnumUtil.allValuesExceptFor(CANCELLED, TERMINATED));
    }
  }

  private TaskImpl preprocessTaskCreation(Task taskToCreate) {
    if (createTaskPreprocessorManager.isEnabled()) {
      taskToCreate = createTaskPreprocessorManager.processTaskBeforeCreation(taskToCreate);
    }
    TaskImpl task = (TaskImpl) taskToCreate;

    if (task.getId() != null && !task.getId().isEmpty()) {
      throw new InvalidArgumentException("taskId must be empty when creating a task");
    }

    if (LOGGER.isDebugEnabled()) {
      LOGGER.debug("Task {} cannot be found, so it can be created.", task.getId());
    }
    return task;
  }

  private Task postprocessTaskCreation(Task task) {
    if (createTaskPostProcessorManager.isEnabled()) {
      task = createTaskPostProcessorManager.processTaskAfterCreation(task);
    }

    if (LOGGER.isDebugEnabled()) {
      LOGGER.debug("Method postprocessTaskCreation() post-processed Task '{}'.", task.getId());
    }

    return task;
  }

  private Workbasket resolveWorkbasket(TaskImpl task)
      throws WorkbasketNotFoundException,
          InvalidArgumentException,
          NotAuthorizedOnWorkbasketException {

    if (task.getWorkbasketSummary() != null && task.getWorkbasketSummary().getId() != null) {
      return workbasketService.getWorkbasket(task.getWorkbasketSummary().getId());
    }
    if (task.getWorkbasketKey() != null) {
      return workbasketService.getWorkbasket(task.getWorkbasketKey(), task.getDomain());
    }

    RoutingTarget routingTarget = calculateWorkbasketDuringTaskCreation(task);
    String owner = routingTarget.getOwner() == null ? task.getOwner() : routingTarget.getOwner();
    task.setOwner(owner);
    return workbasketService.getWorkbasket(routingTarget.getWorkbasketId());
  }

  private Classification getClassificationByKeyAndDomain(
      String taskClassificationKey, String workbasketDomain)
      throws ClassificationNotFoundException, InvalidArgumentException {
    // we do use the key and not the id to make sure that we use the classification from the right
    // domain.
    // otherwise we would have to check the classification and its domain for validity.
    if (taskClassificationKey == null || taskClassificationKey.isEmpty()) {
      throw new InvalidArgumentException("classificationKey of task must not be empty");
    }

    return this.classificationService.getClassification(taskClassificationKey, workbasketDomain);
  }

  private void persistCreatedTask(TaskImpl task)
      throws TaskAlreadyExistException, PersistenceException {
    try {
      this.taskMapper.insert(task);
      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug("Method createTask() created Task '{}'.", task.getId());
      }
    } catch (PersistenceException e) {
      // Error messages:
      // Postgres: Cause: org.postgresql.util.PSQLException:
      //                  ERROR: duplicate key value violates unique constraint "uc_external_id"
      // DB/2:     Cause: com.ibm.db2.jcc.am.SqlIntegrityConstraintViolationException:
      //                  DB2 SQL Error: SQLCODE=-803, SQLSTATE=23505, SQLERRMC=2;KADAI.TASK,
      //                  DRIVER=4.22.29
      // H2:       Cause: org.h2.jdbc.JdbcSQLIntegrityConstraintViolationException: Unique index or
      //                  primary key violation: "UC_EXTERNAL_ID_INDEX_2 ON KADAI.TASK(EXTERNAL_ID)
      boolean isExternalIdViolation =
          Optional.ofNullable(e.getMessage())
              .map(String::toLowerCase)
              .filter(msg ->
                  (msg.contains("org.postgresql.util.psqlexception")
                          && msg.contains("uc_external_id"))
                      || (msg.contains(
                              "com.ibm.db2.jcc.am.sqlintegrityconstraintviolationexception")
                          && msg.contains("sqlcode=-803"))
                      || (msg.contains("org.h2.jdbc.jdbcsqlintegrityconstraintviolationexception")
                          && msg.contains("uc_external_id_index")))
              .isPresent();
      if (isExternalIdViolation) {
        throw new TaskAlreadyExistException(task.getExternalId());
      }
      throw e;
    }
  }

  private static boolean taskIsNotClaimed(TaskSummary task) {
    return task.getClaimed() == null || !task.getState().isClaimedState();
  }

  private Pair<List<MinimalTaskSummary>, BulkLog> filterOutTasksWhichAreInInvalidState(
      Collection<MinimalTaskSummary> minimalTaskSummaries) {
    List<MinimalTaskSummary> filteredTasks = new ArrayList<>(minimalTaskSummaries.size());
    BulkLog bulkLog = new BulkLog();

    for (MinimalTaskSummary taskSummary : minimalTaskSummaries) {
      if (!taskSummary.getTaskState().in(READY, READY_FOR_REVIEW)) {
        bulkLog.addError(
            taskSummary.getTaskId(),
            new InvalidTaskStateException(
                taskSummary.getTaskId(), taskSummary.getTaskState(), READY, READY_FOR_REVIEW));
      } else {
        filteredTasks.add(taskSummary);
      }
    }
    return Pair.of(filteredTasks, bulkLog);
  }

  private List<TaskSummaryImpl> appendComplexAttributesToTaskSummariesWithoutPartitioning(
      List<TaskSummaryImpl> taskSummaries) {
    Set<String> taskIds =
        taskSummaries.stream().map(TaskSummaryImpl::getId).collect(Collectors.toSet());

    if (taskIds.isEmpty()) {
      taskIds = null;
    }

    if (LOGGER.isDebugEnabled()) {
      LOGGER.debug(
          "augmentTaskSummariesByContainedSummariesWithoutPartitioning() with sublist {} "
              + "about to query for attachmentSummaries ",
          taskSummaries);
    }

    List<AttachmentSummaryImpl> attachmentSummaries =
        attachmentMapper.findAttachmentSummariesByTaskIds(taskIds);
    Map<String, ClassificationSummary> classificationSummariesById =
        findClassificationsForTasksAndAttachments(taskSummaries, attachmentSummaries);
    addClassificationSummariesToAttachments(attachmentSummaries, classificationSummariesById);
    addClassificationSummariesToTaskSummaries(taskSummaries, classificationSummariesById);
    addAttachmentSummariesToTaskSummaries(taskSummaries, attachmentSummaries);
    Map<String, WorkbasketSummary> workbasketSummariesById = findWorkbasketsForTasks(taskSummaries);
    List<ObjectReferenceImpl> objectReferences =
        objectReferenceMapper.findObjectReferencesByTaskIds(taskIds);

    addWorkbasketSummariesToTaskSummaries(taskSummaries, workbasketSummariesById);
    addObjectReferencesToTaskSummaries(taskSummaries, objectReferences);

    return taskSummaries;
  }

  private BulkOperationResults<String, KadaiException> completeTasks(
      List<String> taskIds, boolean forced) throws InvalidArgumentException {
    try {
      kadaiEngine.openConnection();
      if (taskIds == null) {
        throw new InvalidArgumentException("TaskIds can't be used as NULL-Parameter.");
      }
      BulkOperationResults<String, KadaiException> bulkLog = new BulkOperationResults<>();

      String userId = kadaiEngine.getEngine().getCurrentUserContext().getUserId();
      String userLongName = null;
      if (forced && kadaiEngine.getEngine().getConfiguration().isAddAdditionalUserInfo()) {
        User user = userMapper.findById(userId);
        if (user != null) {
          userLongName = user.getLongName();
        }
      }

      List<String> remainingTaskIds = taskIds.stream().distinct().toList();
      for (int attempt = 1; !remainingTaskIds.isEmpty(); attempt++) {
        List<TaskSummaryImpl> taskSummaries =
            selectTasksToComplete(remainingTaskIds, forced, bulkLog);
        remainingTaskIds =
            selectTaskIdsToRetry(
                updateTasksToBeCompleted(taskSummaries, forced, userId, userLongName),
                attempt,
                bulkLog,
                "complete");
      }

      return bulkLog;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  private List<TaskSummaryImpl> selectTasksToComplete(
      List<String> taskIds, boolean forced, BulkOperationResults<String, KadaiException> bulkLog) {
    Stream<TaskSummaryImpl> filteredSummaries =
        filterNotExistingTaskIds(taskIds, bulkLog)
            .filter(task -> task.getState() != TaskState.COMPLETED)
            .filter(
                addErrorToBulkLog(TaskServiceImpl::checkIfTaskIsTerminatedOrCancelled, bulkLog));
    if (!forced) {
      filteredSummaries =
          filteredSummaries.filter(
              addErrorToBulkLog(this::checkPreconditionsForCompleteTask, bulkLog));
    } else {
      filteredSummaries =
          filteredSummaries.filter(
              addErrorToBulkLog(
                  summary -> {
                    if (taskIsNotClaimed(summary)) {
                      checkPreconditionsForClaimTask(summary, true);
                    }
                  },
                  bulkLog));
    }
    return filteredSummaries.toList();
  }

  /**
   * Determines which of the Tasks that have been modified concurrently during a bulk update are to
   * be updated in another attempt. If the maximum number of attempts has been reached, a {@link
   * ConcurrencyException} is added to the bulk log for each of them instead.
   *
   * @param concurrentlyModifiedTaskIds the ids of the Tasks which have not been updated, because
   *     they have been modified concurrently
   * @param attempt the number of the attempt which has just been made
   * @param bulkLog the bulk log to add the errors to
   * @param operation a description of the update for logging
   * @return the ids of the Tasks to update in another attempt
   */
  static List<String> selectTaskIdsToRetry(
      List<String> concurrentlyModifiedTaskIds,
      int attempt,
      BulkOperationResults<String, KadaiException> bulkLog,
      String operation) {
    if (concurrentlyModifiedTaskIds.isEmpty()) {
      return concurrentlyModifiedTaskIds;
    }
    if (attempt >= TaskModifiedTimestamps.MAX_UPDATE_ATTEMPTS) {
      concurrentlyModifiedTaskIds.forEach(
          id -> bulkLog.addError(id, new ConcurrencyException(id)));
      return List.of();
    }
    LOGGER.debug(
        "Tasks {} were modified concurrently. Retrying to {} them.",
        concurrentlyModifiedTaskIds,
        operation);
    return concurrentlyModifiedTaskIds;
  }

  private Stream<TaskSummaryImpl> filterNotExistingTaskIds(
      List<String> taskIds, BulkOperationResults<String, KadaiException> bulkLog) {

    Map<String, TaskSummaryImpl> taskSummaryMap =
        getTasksToChange(taskIds).stream()
            .collect(Collectors.toMap(TaskSummary::getId, TaskSummaryImpl.class::cast));
    return taskIds.stream()
        .map(id -> Pair.of(id, taskSummaryMap.get(id)))
        .filter(pair -> {
          if (pair.getRight() != null) {
            return true;
          }
          String taskId = pair.getLeft();
          bulkLog.addError(taskId, new TaskNotFoundException(taskId));
          return false;
        })
        .map(Pair::getRight);
  }

  private void checkConcurrencyAndSetModified(TaskImpl newTaskImpl, TaskImpl oldTaskImpl)
      throws ConcurrencyException {
    // Every write of MODIFIED moves it forward by at least 1ms (see TaskModifiedTimestamps). Thus,
    // a Task modified after the caller read it has a different MODIFIED, even within the same
    // millisecond. Modifications after oldTaskImpl was read are detected by the guarded UPDATE.
    if (oldTaskImpl.getModified() != null
            && !oldTaskImpl.getModified().equals(newTaskImpl.getModified())
        || !Objects.equals(oldTaskImpl.getClaimed(), newTaskImpl.getClaimed())
        || !Objects.equals(oldTaskImpl.getState(), newTaskImpl.getState())) {
      throw new ConcurrencyException(newTaskImpl.getId());
    }
    newTaskImpl.setModified(TaskModifiedTimestamps.next(Instant.now(), oldTaskImpl.getModified()));
  }

  private void verifyServerOwnedTaskFieldsUnchanged(
      TaskImpl oldTaskImpl, TaskImpl candidateTaskImpl) {
    if (!Objects.equals(oldTaskImpl.getCompleted(), candidateTaskImpl.getCompleted())
        || oldTaskImpl.isTransferred() != candidateTaskImpl.isTransferred()
        || oldTaskImpl.isReopened() != candidateTaskImpl.isReopened()
        || oldTaskImpl.getNumberOfComments() != candidateTaskImpl.getNumberOfComments()) {
      throw new InvalidArgumentException(
          "Server-owned task metadata cannot be changed via update of the task");
    }
  }

  /**
   * Overwrites fields that TaskMapper::update never persists with their stored values.
   * Changes to these fields have always been ignored on update, so rejecting them would break
   * callers that send stale read-only or derived values (e.g. an outdated ownerLongName after an
   * owner change). Restoring them keeps the returned task and the change history consistent with
   * the database.
   *
   * @param oldTaskImpl the currently persisted task
   * @param newTaskImpl the task to be updated; its non-persisted fields are overwritten
   */
  private void restoreFieldsNotUpdatedByTaskMapper(
      TaskImpl oldTaskImpl, TaskImpl newTaskImpl) {
    newTaskImpl.setCreated(oldTaskImpl.getCreated());
    newTaskImpl.setCreator(oldTaskImpl.getCreator());
    newTaskImpl.setCreatorLongName(oldTaskImpl.getCreatorLongName());
    newTaskImpl.setOwnerLongName(oldTaskImpl.getOwnerLongName());
    newTaskImpl.setCallbackState(oldTaskImpl.getCallbackState());
    newTaskImpl.setGroupByCount(oldTaskImpl.getGroupByCount());
  }

  private Task claim(String taskId, boolean forceClaim)
      throws TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          ConcurrencyException {
    try {
      kadaiEngine.openConnection();
      for (int attempt = 1; ; attempt++) {
        TaskImpl task = (TaskImpl) getTask(taskId);
        final ExpectedTaskModification expected = ExpectedTaskModification.of(task);

        final TaskImpl oldTask = duplicateTaskExactly(task);
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        checkPreconditionsForClaimTask(task, forceClaim);

        String userId = kadaiEngine.getEngine().getCurrentUserContext().getUserId();
        String userLongName = null;
        if (kadaiEngine.getEngine().getConfiguration().isAddAdditionalUserInfo()) {
          User user = userMapper.findById(userId);
          if (user != null) {
            userLongName = user.getLongName();
          }
        }

        claimActionsOnTask(
            task, userId, userLongName, now, TaskModifiedTimestamps.next(now, task.getModified()));
        if (taskMapper.updateClaimIfUnmodified(task, expected) > 0) {
          if (LOGGER.isDebugEnabled()) {
            LOGGER.debug("Task '{}' claimed by user '{}'.", task.getId(), userId);
          }
          publishClaimedEvent(oldTask, task);
          return task;
        }
        TaskModifiedTimestamps.checkRetry(taskId, attempt, "claim");
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  /**
   * Updates all updatable columns of the given Task, if it has not been modified since it was
   * read.
   *
   * @param task the Task to update
   * @param expected the expected modification state of the Task, taken when it was read
   * @return true, if the Task has been updated; false, if it was modified concurrently
   */
  private boolean isUpdatedIfUnmodified(TaskImpl task, ExpectedTaskModification expected) {
    return taskMapper.updateIfUnmodified(
            task,
            expected,
            expected.isPriorityChangedIn(task),
            expected.isClassificationCategoryChangedIn(task))
        > 0;
  }

  private void publishClaimedEvent(TaskImpl oldTask, TaskImpl task) {
    if (Set.of(READY_FOR_REVIEW, IN_REVIEW).contains(task.getState())) {
      eventPublisher.publishing(() ->
          new TaskClaimedReviewEvent(
              IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
              task,
              ObjectAttributeChangeDetector.determineChangesInAttributes(oldTask, task)));
    } else {
      eventPublisher.publishing(() ->
          new TaskClaimedEvent(
              IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
              task,
              ObjectAttributeChangeDetector.determineChangesInAttributes(oldTask, task)));
    }
  }

  private Task requestReview(String taskId, String workbasketId, String ownerId, boolean force)
      throws TaskNotFoundException,
          InvalidTaskStateException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    String userId = kadaiEngine.getEngine().getCurrentUserContext().getUserId();
    TaskImpl task;
    try {
      kadaiEngine.openConnection();
      ExpectedTaskModification expected;
      TaskImpl oldTask;
      for (int attempt = 1; ; attempt++) {
        task = (TaskImpl) getTask(taskId);
        task = (TaskImpl) beforeRequestReviewManager.beforeRequestReview(task);
        // the SPI may have modified the Task itself and returns it as stored then
        expected = ExpectedTaskModification.of(task);

        oldTask = duplicateTaskExactly(task);

        final TaskState[] allowedStates =
            force ? EnumUtil.allValuesExceptFor(END_STATES) : CLAIMED_STATES;
        if (task.getState().isEndState() || (!force && taskIsNotClaimed(task))) {
          throw new InvalidTaskStateException(task.getId(), task.getState(), allowedStates);
        }
        if (!force && !task.getOwner().equals(userId)) {
          throw new InvalidOwnerException(userId, task.getId());
        }

        task.setState(READY_FOR_REVIEW);
        task.setOwner(ownerId);
        task.setModified(TaskModifiedTimestamps.next(Instant.now(), expected.getModifiedFrom()));

        if (taskMapper.updateStateAndOwnerIfUnmodified(task, expected) > 0) {
          break;
        }
        TaskModifiedTimestamps.checkRetry(taskId, attempt, "request a review for");
      }
      final TaskImpl finalOldTask = oldTask;
      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug("Requested review for Task '{}' by user '{}'.", task.getId(), userId);
      }

      final TaskImpl eventTask = task;
      eventPublisher.publishing(() ->
          new TaskRequestReviewEvent(
              IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
              eventTask,
              ObjectAttributeChangeDetector.determineChangesInAttributes(
                  finalOldTask, eventTask)));

      task = (TaskImpl) afterRequestReviewManager.afterRequestReview(task, workbasketId, ownerId);
    } finally {
      kadaiEngine.returnConnection();
    }
    return task;
  }

  private Task requestChanges(String taskId, String workbasketId, String ownerId, boolean force)
      throws InvalidTaskStateException,
          TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          ConcurrencyException {
    String userId = kadaiEngine.getEngine().getCurrentUserContext().getUserId();
    TaskImpl task;
    try {
      kadaiEngine.openConnection();
      ExpectedTaskModification expected;
      TaskImpl oldTask;
      for (int attempt = 1; ; attempt++) {
        task = (TaskImpl) getTask(taskId);
        task = (TaskImpl) beforeRequestChangesManager.beforeRequestChanges(task);
        // the SPI may have modified the Task itself and returns it as stored then
        expected = ExpectedTaskModification.of(task);

        oldTask = duplicateTaskExactly(task);

        if (force && task.getState().isEndState()) {
          throw new InvalidTaskStateException(
              task.getId(), task.getState(), EnumUtil.allValuesExceptFor(END_STATES));
        }
        if (!force && task.getState() != IN_REVIEW) {
          throw new InvalidTaskStateException(task.getId(), task.getState(), IN_REVIEW);
        }
        if (!force && !task.getOwner().equals(userId)) {
          throw new InvalidOwnerException(userId, task.getId());
        }

        task.setState(READY);
        task.setOwner(ownerId);
        task.setModified(TaskModifiedTimestamps.next(Instant.now(), expected.getModifiedFrom()));

        if (taskMapper.updateStateAndOwnerIfUnmodified(task, expected) > 0) {
          break;
        }
        TaskModifiedTimestamps.checkRetry(taskId, attempt, "request changes for");
      }
      final TaskImpl finalOldTask = oldTask;
      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug("Requested changes for Task '{}' by user '{}'.", task.getId(), userId);
      }

      final TaskImpl eventTask = task;
      eventPublisher.publishing(() ->
          new TaskRequestChangesEvent(
              IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
              eventTask,
              ObjectAttributeChangeDetector.determineChangesInAttributes(
                  finalOldTask, eventTask)));

      task = (TaskImpl) afterRequestChangesManager.afterRequestChanges(task, workbasketId, ownerId);
    } finally {
      kadaiEngine.returnConnection();
    }
    return task;
  }

  private void checkPreconditionsForClaimTask(TaskSummary task, boolean forced)
      throws InvalidOwnerException, InvalidTaskStateException, NotAuthorizedOnWorkbasketException {
    TaskState state = task.getState();
    if (state.isEndState()) {
      throw new InvalidTaskStateException(
          task.getId(), task.getState(), EnumUtil.allValuesExceptFor(END_STATES));
    }

    String userId = kadaiEngine.getEngine().getCurrentUserContext().getUserId();
    if (!forced && state.isClaimedState() && !task.getOwner().equals(userId)) {
      throw new InvalidOwnerException(userId, task.getId());
    }
    if (!checkEditTasksPerm(task)) {
      throw new NotAuthorizedOnWorkbasketException(
          kadaiEngine.getEngine().getCurrentUserContext().getUserId(),
          task.getWorkbasketSummary().getId(),
          WorkbasketPermission.EDITTASKS);
    }
  }

  private void checkPreconditionsForCompleteTask(TaskSummary task)
      throws InvalidOwnerException, InvalidTaskStateException, NotAuthorizedOnWorkbasketException {
    if (taskIsNotClaimed(task)) {
      throw new InvalidTaskStateException(task.getId(), task.getState(), CLAIMED_STATES);
    } else if (!kadaiEngine
            .getEngine()
            .getCurrentUserContext()
            .getAccessIds()
            .contains(task.getOwner())
        && !kadaiEngine.getEngine().isUserInRole(KadaiRole.ADMIN)) {
      throw new InvalidOwnerException(
          kadaiEngine.getEngine().getCurrentUserContext().getUserId(), task.getId());
    }
    if (!checkEditTasksPerm(task)) {
      throw new NotAuthorizedOnWorkbasketException(
          kadaiEngine.getEngine().getCurrentUserContext().getUserId(),
          task.getWorkbasketSummary().getId(),
          WorkbasketPermission.EDITTASKS);
    }
  }

  private Task cancelClaim(String taskId, boolean forceUnclaim, boolean keepOwner)
      throws TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          ConcurrencyException {
    String userId = kadaiEngine.getEngine().getCurrentUserContext().getUserId();
    try {
      kadaiEngine.openConnection();
      for (int attempt = 1; ; attempt++) {
        TaskImpl task = (TaskImpl) getTask(taskId);
        final TaskImpl oldTask = duplicateTaskExactly(task);
        final ExpectedTaskModification expected = ExpectedTaskModification.of(task);

        TaskState state = task.getState();
        if (!checkEditTasksPerm(task)) {
          throw new NotAuthorizedOnWorkbasketException(
              kadaiEngine.getEngine().getCurrentUserContext().getUserId(),
              task.getWorkbasketSummary().getId(),
              WorkbasketPermission.EDITTASKS);
        }
        if (state.isEndState()) {
          throw new InvalidTaskStateException(
              taskId, state, EnumUtil.allValuesExceptFor(END_STATES));
        }
        if (state.isClaimedState() && !forceUnclaim && !userId.equals(task.getOwner())) {
          throw new InvalidOwnerException(userId, taskId);
        }
        cancelClaimActionsOnTask(
            task, TaskModifiedTimestamps.next(Instant.now(), task.getModified()), keepOwner);
        if (taskMapper.updateClaimIfUnmodified(task, expected) > 0) {
          if (LOGGER.isDebugEnabled()) {
            LOGGER.debug("Task '{}' unclaimed by user '{}'.", task.getId(), userId);
          }

          eventPublisher.publishing(() ->
              new TaskClaimCancelledEvent(
                  IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
                  task,
                  ObjectAttributeChangeDetector.determineChangesInAttributes(oldTask, task)));
          return task;
        }
        TaskModifiedTimestamps.checkRetry(taskId, attempt, "cancel the claim of");
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  private Task completeTask(String taskId, boolean isForced)
      throws TaskNotFoundException,
          InvalidOwnerException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          ConcurrencyException {
    String userId = kadaiEngine.getEngine().getCurrentUserContext().getUserId();
    try {
      kadaiEngine.openConnection();
      for (int attempt = 1; ; attempt++) {
        TaskImpl task = (TaskImpl) this.getTask(taskId);
        if (reviewRequiredManager.reviewRequired(task)) {
          return requestReview(taskId);
        }

        if (task.getState() == TaskState.COMPLETED) {
          return task;
        }

        checkIfTaskIsTerminatedOrCancelled(task);

        if (!isForced) {
          checkPreconditionsForCompleteTask(task);
        } else if (taskIsNotClaimed(task)) {
          task = (TaskImpl) this.forceClaim(taskId);
        }
        final ExpectedTaskModification expected = ExpectedTaskModification.of(task);

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        completeActionsOnTask(
            task, userId, now, TaskModifiedTimestamps.next(now, task.getModified()));
        task = (TaskImpl) taskEndstatePreprocessorManager.processTaskBeforeEndstate(task);
        if (isUpdatedIfUnmodified(task, expected)) {
          if (LOGGER.isDebugEnabled()) {
            LOGGER.debug("Task '{}' completed by user '{}'.", task.getId(), userId);
          }
          final TaskImpl finalTask = task;
          eventPublisher.publishing(() ->
              new TaskCompletedEvent(
                  IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
                  finalTask));
          return task;
        }
        TaskModifiedTimestamps.checkRetry(taskId, attempt, "complete");
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  private void deleteTask(String taskId, boolean forceDelete)
      throws TaskNotFoundException,
          NotAuthorizedException,
          NotAuthorizedOnWorkbasketException,
          InvalidTaskStateException,
          InvalidCallbackStateException {
    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.ADMIN);
    TaskImpl task;
    try {
      kadaiEngine.openConnection();
      task = (TaskImpl) getTask(taskId);

      if (!task.getState().isEndState() && !forceDelete) {
        throw new InvalidTaskStateException(taskId, task.getState(), END_STATES);
      }
      if (!task.getState().in(TERMINATED, CANCELLED)
          && CallbackState.CALLBACK_PROCESSING_REQUIRED.equals(task.getCallbackState())) {
        throw new InvalidCallbackStateException(
            taskId,
            task.getCallbackState(),
            EnumUtil.allValuesExceptFor(CallbackState.CALLBACK_PROCESSING_REQUIRED));
      }

      attachmentMapper.deleteMultipleByTaskIds(Collections.singletonList(taskId));
      objectReferenceMapper.deleteMultipleByTaskIds(Collections.singletonList(taskId));
      taskMapper.delete(taskId);

      eventPublisher.publishing(() ->
          new TaskDeletedEvent(
              IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT),
              newTask().asSummary(),
              taskId));

      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug("Task {} deleted.", task.getId());
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  static void removeInvalidTasksForTaskDeletionById(
      BulkOperationResults<String, KadaiException> bulkLog,
      List<String> taskIds,
      List<MinimalTaskSummary> taskSummaries) {
    Map<String, MinimalTaskSummary> taskSummariesById = HashMap.newHashMap(taskSummaries.size());
    taskSummaries.forEach(
        taskSummary -> taskSummariesById.putIfAbsent(taskSummary.getTaskId(), taskSummary));

    Iterator<String> taskIdIterator = taskIds.iterator();
    while (taskIdIterator.hasNext()) {
      removeSingleTaskForTaskDeletionById(bulkLog, taskSummariesById, taskIdIterator);
    }
  }

  private static void removeSingleTaskForTaskDeletionById(
      BulkOperationResults<String, KadaiException> bulkLog,
      Map<String, MinimalTaskSummary> taskSummariesById,
      Iterator<String> taskIdIterator) {
    String currentTaskId = taskIdIterator.next();
    if (currentTaskId == null || currentTaskId.isEmpty()) {
      bulkLog.addError("", new TaskNotFoundException(null));
      taskIdIterator.remove();
    } else {
      MinimalTaskSummary foundSummary = taskSummariesById.get(currentTaskId);
      if (foundSummary == null) {
        bulkLog.addError(currentTaskId, new TaskNotFoundException(currentTaskId));
        taskIdIterator.remove();
      } else if (!foundSummary.getTaskState().isEndState()) {
        bulkLog.addError(
            currentTaskId,
            new InvalidTaskStateException(currentTaskId, foundSummary.getTaskState(), END_STATES));
        taskIdIterator.remove();
      } else {
        if (!foundSummary.getTaskState().in(CANCELLED, TERMINATED)
            && CallbackState.CALLBACK_PROCESSING_REQUIRED.equals(foundSummary.getCallbackState())) {
          bulkLog.addError(
              currentTaskId,
              new InvalidCallbackStateException(
                  currentTaskId,
                  foundSummary.getCallbackState(),
                  EnumUtil.allValuesExceptFor(CallbackState.CALLBACK_PROCESSING_REQUIRED)));
          taskIdIterator.remove();
        }
      }
    }
  }

  private void removeSingleTaskForCallbackStateByExternalId(
      BulkOperationResults<String, KadaiException> bulkLog,
      List<MinimalTaskSummary> taskSummaries,
      Iterator<String> externalIdIterator,
      CallbackState desiredCallbackState) {
    String currentExternalId = externalIdIterator.next();
    if (currentExternalId == null || currentExternalId.isEmpty()) {
      bulkLog.addError("", new TaskNotFoundException(null));
      externalIdIterator.remove();
    } else {
      Optional<MinimalTaskSummary> foundSummary =
          taskSummaries.stream()
              .filter(taskSummary -> currentExternalId.equals(taskSummary.getExternalId()))
              .findFirst();
      if (foundSummary.isPresent()) {
        Optional<KadaiException> invalidStateException =
            desiredCallbackStateCanBeSetForFoundSummary(foundSummary.get(), desiredCallbackState);
        if (invalidStateException.isPresent()) {
          bulkLog.addError(currentExternalId, invalidStateException.get());
          externalIdIterator.remove();
        }
      } else {
        bulkLog.addError(currentExternalId, new TaskNotFoundException(currentExternalId));
        externalIdIterator.remove();
      }
    }
  }

  private Optional<KadaiException> desiredCallbackStateCanBeSetForFoundSummary(
      MinimalTaskSummary foundSummary, CallbackState desiredCallbackState) {

    CallbackState currentTaskCallbackState = foundSummary.getCallbackState();
    TaskState currentTaskState = foundSummary.getTaskState();

    switch (desiredCallbackState) {
      case CALLBACK_PROCESSING_COMPLETED:
        if (!currentTaskState.isEndState()) {
          return Optional.of(
              new InvalidTaskStateException(
                  foundSummary.getTaskId(), foundSummary.getTaskState(), END_STATES));
        }
        break;
      case CLAIMED:
        if (!currentTaskState.equals(CLAIMED)) {
          return Optional.of(
              new InvalidTaskStateException(
                  foundSummary.getTaskId(), foundSummary.getTaskState(), CLAIMED));
        }
        if (!currentTaskCallbackState.equals(CallbackState.CALLBACK_PROCESSING_REQUIRED)) {
          return Optional.of(
              new InvalidCallbackStateException(
                  foundSummary.getTaskId(),
                  currentTaskCallbackState,
                  CallbackState.CALLBACK_PROCESSING_REQUIRED));
        }
        break;
      case CALLBACK_PROCESSING_REQUIRED:
        if (currentTaskCallbackState.equals(CallbackState.CALLBACK_PROCESSING_COMPLETED)) {
          return Optional.of(
              new InvalidCallbackStateException(
                  foundSummary.getTaskId(),
                  currentTaskCallbackState,
                  EnumUtil.allValuesExceptFor(CallbackState.CALLBACK_PROCESSING_COMPLETED)));
        }
        break;
      default:
        return Optional.of(
            new InvalidCallbackStateException(
                foundSummary.getTaskId(),
                currentTaskCallbackState,
                CallbackState.CALLBACK_PROCESSING_COMPLETED,
                CallbackState.CLAIMED,
                CallbackState.CALLBACK_PROCESSING_REQUIRED));
    }
    return Optional.empty();
  }

  private void applyTaskSettingsOnTaskCreation(TaskImpl taskToCreate, Classification classification)
      throws ServiceLevelViolationException,
          ClassificationNotFoundException,
          AttachmentPersistenceException,
          ObjectReferencePersistenceException {
    final Instant now = Instant.now();
    taskToCreate.setId(IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK));
    if (taskToCreate.getExternalId() == null) {
      taskToCreate.setExternalId(IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_EXT_TASK));
    }
    taskToCreate.setState(READY);
    taskToCreate.setCreated(now);
    taskToCreate.setModified(now);
    taskToCreate.setClaimed(null);
    taskToCreate.setCompleted(null);
    taskToCreate.setRead(false);
    taskToCreate.setTransferred(false);
    taskToCreate.setReopened(false);
    taskToCreate.setNumberOfComments(0);

    String creator = kadaiEngine.getEngine().getCurrentUserContext().getUserId();
    if (kadaiEngine.getEngine().getConfiguration().isSecurityEnabled() && creator == null) {
      throw new SystemException(
          "KadaiSecurity is enabled, but the current UserId is NULL while creating a Task.");
    }
    taskToCreate.setCreator(creator);

    // if no business process id is provided, a unique id is created.
    if (taskToCreate.getBusinessProcessId() == null) {
      taskToCreate.setBusinessProcessId(
          IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_BUSINESS_PROCESS));
    }
    // null in case of manual tasks
    if (taskToCreate.getPlanned() == null
        && (classification == null || taskToCreate.getDue() == null)) {
      taskToCreate.setPlanned(now);
    }
    if (taskToCreate.getName() == null && classification != null) {
      taskToCreate.setName(classification.getName());
    }
    if (taskToCreate.getDescription() == null && classification != null) {
      taskToCreate.setDescription(classification.getDescription());
    }
    if (kadaiEngine.getEngine().getConfiguration().isAddAdditionalUserInfo()) {
      addOwnerAndCreatorLongNames(taskToCreate);
    }
    setDefaultTaskReceivedDateFromAttachments(taskToCreate);

    attachmentHandler.insertNewAttachmentsOnTaskCreation(taskToCreate);
    objectReferenceHandler.insertNewSecondaryObjectReferencesOnTaskCreation(taskToCreate);
    // This has to be called after the AttachmentHandler because the AttachmentHandler fetches
    // the Classifications of the Attachments.
    // This is necessary to guarantee that the following calculation is correct.
    serviceLevelHandler.updatePrioPlannedDueOfTask(taskToCreate, null);

    setCallbackStateOnTaskCreation(taskToCreate);
    priorityServiceManager
        .calculatePriorityOfTask(taskToCreate)
        .ifPresent(taskToCreate::setPriority);
  }

  private void setDefaultTaskReceivedDateFromAttachments(TaskImpl task) {
    if (task.getReceived() == null) {
      task.getAttachments().stream()
          .map(AttachmentSummary::getReceived)
          .filter(Objects::nonNull)
          .min(Instant::compareTo)
          .ifPresent(task::setReceived);
    }
  }

  private void setCallbackStateOnTaskCreation(TaskImpl task) throws InvalidArgumentException {
    Map<String, String> callbackInfo = task.getCallbackInfo();
    if (callbackInfo != null && callbackInfo.containsKey(Task.CALLBACK_STATE)) {
      String value = callbackInfo.get(Task.CALLBACK_STATE);
      if (value != null && !value.isEmpty()) {
        try {
          CallbackState state = CallbackState.valueOf(value);
          task.setCallbackState(state);
        } catch (Exception e) {
          LOGGER.warn(
              "Attempted to determine callback state from {} and caught exception", value, e);
          throw new InvalidArgumentException(
              String.format("Attempted to set callback state for task %s.", task.getId()), e);
        }
      }
    }
  }

  /**
   * Completes the given Tasks unless they have been modified since they were read. If forced, the
   * Tasks which are not claimed are claimed by the current user as well.
   *
   * @param taskSummaries the Tasks to complete, as they were read
   * @param forced whether the completion is forced
   * @param userId the id of the user who completes the Tasks
   * @param userLongName the long name of the user who completes the Tasks
   * @return the ids of the Tasks which were modified concurrently and therefore not completed
   */
  private List<String> updateTasksToBeCompleted(
      List<TaskSummaryImpl> taskSummaries, boolean forced, String userId, String userLongName) {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    List<GuardedCompletion> completions =
        taskSummaries.stream()
            .map(summary -> {
              ExpectedTaskModification expected =
                  ExpectedTaskModification.of(summary.getId(), summary.getModified());
              Instant modified = TaskModifiedTimestamps.next(now, summary.getModified());
              boolean claimed = forced && taskIsNotClaimed(summary);
              if (claimed) {
                claimActionsOnTask(summary, userId, userLongName, now, modified);
              }
              completeActionsOnTask(summary, userId, now, modified);
              return new GuardedCompletion(summary, expected, claimed);
            })
            .toList();

    Set<String> completedTaskIds =
        GuardedTaskBatchUpdate.execute(
            kadaiEngine,
            completions,
            (mapper, completion) ->
                mapper.updateCompletionIfUnmodified(
                    completion.task(), completion.claimed(), completion.expected()));

    if (!completedTaskIds.isEmpty()) {
      createTasksCompletedEvents(
          taskSummaries.stream().filter(t -> completedTaskIds.contains(t.getId())).toList());
    }
    return taskSummaries.stream()
        .map(TaskSummary::getId)
        .filter(not(completedTaskIds::contains))
        .toList();
  }

  /**
   * Terminates the given Tasks unless they have been modified since they were read.
   *
   * @param taskSummaries the Tasks to terminate, as they were read
   * @return the ids of the Tasks which were modified concurrently and therefore not terminated
   */
  private List<String> updateTasksToBeTerminated(List<TaskSummaryImpl> taskSummaries) {
    Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
    List<Pair<TaskSummaryImpl, ExpectedTaskModification>> terminations =
        taskSummaries.stream()
            .map(summary -> {
              final ExpectedTaskModification expected =
                  ExpectedTaskModification.of(summary.getId(), summary.getModified());
              summary.setModified(TaskModifiedTimestamps.next(now, summary.getModified()));
              summary.setCompleted(now);
              summary.setState(TERMINATED);
              return Pair.of(summary, expected);
            })
            .toList();

    Set<String> terminatedTaskIds =
        GuardedTaskBatchUpdate.execute(
            kadaiEngine,
            terminations,
            (mapper, termination) ->
                mapper.updateTerminationIfUnmodified(
                    termination.getLeft(), termination.getRight()));

    if (!terminatedTaskIds.isEmpty()) {
      createTasksTerminatedEvents(
          taskSummaries.stream().filter(t -> terminatedTaskIds.contains(t.getId())).toList());
    }
    return taskSummaries.stream()
        .map(TaskSummary::getId)
        .filter(not(terminatedTaskIds::contains))
        .toList();
  }

  /**
   * The completion of a Task in bulk.
   *
   * @param task the completed Task
   * @param expected the expected modification state of the Task, taken when it was read
   * @param claimed whether the Task has been claimed by the completion
   */
  private record GuardedCompletion(
      TaskSummaryImpl task, ExpectedTaskModification expected, boolean claimed) {}

  private void createTasksTerminatedEvents(List<? extends TaskSummary> taskSummaries) {
    eventPublisher.publishingAll(() ->
        taskSummaries.stream()
            .map(task ->
                new TaskTerminatedEvent(
                    IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT), task))
            .collect(toList()));
  }

  private RoutingTarget calculateWorkbasketDuringTaskCreation(TaskImpl task) {
    RoutingTarget routingTarget;
    if (!kadaiEngine.getEngine().getConfiguration().isIncludeOwnerWhenRouting()) {
      String workbasketId = kadaiEngine.getTaskRoutingManager().determineWorkbasketId(task);
      if (workbasketId == null) {
        throw new InvalidArgumentException("Cannot create a Task outside a Workbasket");
      }
      routingTarget = new RoutingTarget(workbasketId);
    } else {
      routingTarget =
          kadaiEngine
              .getTaskRoutingManager()
              .determineRoutingTarget(task)
              .orElseThrow(() ->
                  new InvalidArgumentException("Cannot create a Task in an empty RoutingTarget"));
    }
    return routingTarget;
  }

  private Map<String, WorkbasketSummary> findWorkbasketsForTasks(
      List<? extends TaskSummary> taskSummaries) {
    if (taskSummaries == null || taskSummaries.isEmpty()) {
      return Collections.emptyMap();
    }

    Set<String> workbasketIds =
        taskSummaries.stream()
            .map(TaskSummary::getWorkbasketSummary)
            .map(WorkbasketSummary::getId)
            .collect(Collectors.toSet());

    return queryWorkbasketsForTasks(workbasketIds).stream()
        .collect(Collectors.toMap(WorkbasketSummary::getId, Function.identity()));
  }

  private Map<String, ClassificationSummary> findClassificationsForTasksAndAttachments(
      List<? extends TaskSummary> taskSummaries,
      List<? extends AttachmentSummaryImpl> attachmentSummaries) {
    if (taskSummaries == null || taskSummaries.isEmpty()) {
      return Collections.emptyMap();
    }

    Set<String> classificationIds =
        Stream.concat(
                taskSummaries.stream().map(TaskSummary::getClassificationSummary),
                attachmentSummaries.stream().map(AttachmentSummary::getClassificationSummary))
            .map(ClassificationSummary::getId)
            .collect(Collectors.toSet());

    return queryClassificationsForTasksAndAttachments(classificationIds).stream()
        .collect(Collectors.toMap(ClassificationSummary::getId, Function.identity()));
  }

  private Map<String, ClassificationSummary> findClassificationForTaskImplAndAttachments(
      TaskImpl task, List<AttachmentImpl> attachmentImpls) {
    return findClassificationsForTasksAndAttachments(
        Collections.singletonList(task), attachmentImpls);
  }

  private List<ClassificationSummary> queryClassificationsForTasksAndAttachments(
      Set<String> classificationIds) {

    if (LOGGER.isDebugEnabled()) {
      LOGGER.debug(
          "queryClassificationsForTasksAndAttachments() about to query classifications and exit");
    }
    return this.classificationService
        .createClassificationQuery()
        .idIn(classificationIds.toArray(new String[0]))
        .list();
  }

  private List<WorkbasketSummary> queryWorkbasketsForTasks(Set<String> workbasketIds) {

    if (LOGGER.isDebugEnabled()) {
      LOGGER.debug("queryWorkbasketsForTasks() about to query workbaskets and exit");
    }
    // perform classification query
    return this.workbasketService
        .createWorkbasketQuery()
        .idIn(workbasketIds.toArray(new String[0]))
        .list();
  }

  private void addClassificationSummariesToTaskSummaries(
      List<TaskSummaryImpl> tasks, Map<String, ClassificationSummary> classificationSummaryById) {

    if (tasks == null || tasks.isEmpty()) {
      return;
    }

    for (TaskSummaryImpl task : tasks) {
      String classificationId = task.getClassificationSummary().getId();
      ClassificationSummary classificationSummary = classificationSummaryById.get(classificationId);
      if (classificationSummary == null) {
        throw new SystemException(
            "Did not find a Classification for task (Id="
                + task.getId()
                + ",Classification="
                + task.getClassificationSummary().getId()
                + ")");
      }
      task.setClassificationSummary(classificationSummary);
    }
  }

  private void addWorkbasketSummariesToTaskSummaries(
      List<TaskSummaryImpl> tasks, Map<String, WorkbasketSummary> workbasketSummaryById) {
    if (tasks == null || tasks.isEmpty()) {
      return;
    }

    for (TaskSummaryImpl task : tasks) {
      String workbasketId = task.getWorkbasketSummary().getId();
      WorkbasketSummary workbasketSummary = workbasketSummaryById.get(workbasketId);
      if (workbasketSummary == null) {
        throw new SystemException(
            "Did not find a Workbasket for task (Id="
                + task.getId()
                + ",Workbasket="
                + task.getWorkbasketSummary().getId()
                + ")");
      }
      task.setWorkbasketSummary(workbasketSummary);
    }
  }

  private void addAttachmentSummariesToTaskSummaries(
      List<TaskSummaryImpl> taskSummaries, List<AttachmentSummaryImpl> attachmentSummaries) {

    if (taskSummaries == null || taskSummaries.isEmpty()) {
      return;
    }

    Map<String, TaskSummaryImpl> taskSummariesById =
        taskSummaries.stream()
            .collect(
                Collectors.toMap(
                    TaskSummary::getId,
                    Function.identity(),
                    // Currently, we still have a bug (TSK-1204), where the TaskQuery#list function
                    // returns the same task multiple times when that task has more than one
                    // attachment...Therefore, this MergeFunction is necessary.
                    (a, b) -> b));

    for (AttachmentSummaryImpl attachmentSummary : attachmentSummaries) {
      String taskId = attachmentSummary.getTaskId();
      TaskSummaryImpl taskSummary = taskSummariesById.get(taskId);
      if (taskSummary != null) {
        taskSummary.addAttachmentSummary(attachmentSummary);
      }
    }
  }

  private void addClassificationSummariesToAttachments(
      List<? extends AttachmentSummaryImpl> attachments,
      Map<String, ClassificationSummary> classificationSummariesById) {

    if (attachments == null || attachments.isEmpty()) {
      return;
    }

    for (AttachmentSummaryImpl attachment : attachments) {
      String classificationId = attachment.getClassificationSummary().getId();
      ClassificationSummary classificationSummary =
          classificationSummariesById.get(classificationId);

      if (classificationSummary == null) {
        throw new SystemException("Could not find a Classification for attachment " + attachment);
      }
      attachment.setClassificationSummary(classificationSummary);
    }
  }

  private void addObjectReferencesToTaskSummaries(
      List<TaskSummaryImpl> taskSummaries, List<ObjectReferenceImpl> objectReferences) {
    if (taskSummaries == null || taskSummaries.isEmpty()) {
      return;
    }

    Map<String, TaskSummaryImpl> taskSummariesById =
        taskSummaries.stream()
            .collect(
                Collectors.toMap(
                    TaskSummary::getId,
                    Function.identity(),
                    // The TaskQuery#list function
                    // returns the same task multiple times when that task has more than one
                    // object reference...Therefore, this MergeFunction is necessary.
                    (a, b) -> b));

    for (ObjectReferenceImpl objectReference : objectReferences) {
      String taskId = objectReference.getTaskId();
      TaskSummaryImpl taskSummary = taskSummariesById.get(taskId);
      if (taskSummary != null) {
        taskSummary.addSecondaryObjectReference(objectReference);
      }
    }
  }

  private TaskImpl initUpdatedTask(
      Map<TaskCustomField, String> customFieldsToUpdate, TaskCustomPropertySelector fieldSelector) {

    TaskImpl newTask = new TaskImpl();
    newTask.setModified(Instant.now());

    for (Entry<TaskCustomField, String> entry : customFieldsToUpdate.entrySet()) {
      TaskCustomField key = entry.getKey();
      fieldSelector.setCustomProperty(key, true);
      newTask.setCustomField(key, entry.getValue());
    }
    return newTask;
  }

  private void validateCustomFields(Map<TaskCustomField, String> customFieldsToUpdate)
      throws InvalidArgumentException {

    if (customFieldsToUpdate == null || customFieldsToUpdate.isEmpty()) {
      throw new InvalidArgumentException(
          "The customFieldsToUpdate argument to updateTasks must not be empty.");
    }
  }

  private List<TaskSummary> getTasksToChange(List<String> taskIds) {
    return createTaskQuery().idIn(taskIds.toArray(new String[0])).list();
  }

  private List<TaskSummary> getTasksToChange(ObjectReference selectionCriteria) {
    return createTaskQuery()
        .primaryObjectReferenceCompanyIn(selectionCriteria.getCompany())
        .primaryObjectReferenceSystemIn(selectionCriteria.getSystem())
        .primaryObjectReferenceSystemInstanceIn(selectionCriteria.getSystemInstance())
        .primaryObjectReferenceTypeIn(selectionCriteria.getType())
        .primaryObjectReferenceValueIn(selectionCriteria.getValue())
        .list();
  }

  private void standardUpdateActions(TaskImpl oldTaskImpl, TaskImpl newTaskImpl)
      throws ServiceLevelViolationException,
          ClassificationNotFoundException,
          InvalidTaskStateException {

    if (oldTaskImpl.getExternalId() == null
        || !oldTaskImpl.getExternalId().equals(newTaskImpl.getExternalId())) {
      throw new InvalidArgumentException(
          "A task's external Id cannot be changed via update of the task");
    }

    String newWorkbasketKey = newTaskImpl.getWorkbasketKey();
    if (newWorkbasketKey != null && !newWorkbasketKey.equals(oldTaskImpl.getWorkbasketKey())) {
      throw new InvalidArgumentException(
          "A task's Workbasket cannot be changed via update of the task");
    }

    if (newTaskImpl.getClassificationSummary() == null) {
      newTaskImpl.setClassificationSummary(oldTaskImpl.getClassificationSummary());
    }

    setDefaultTaskReceivedDateFromAttachments(newTaskImpl);

    updateClassificationSummary(newTaskImpl, oldTaskImpl);

    TaskImpl newTaskImpl1 =
        serviceLevelHandler.updatePrioPlannedDueOfTask(newTaskImpl, oldTaskImpl);

    // if no business process id is provided, use the id of the old task.
    if (newTaskImpl1.getBusinessProcessId() == null) {
      newTaskImpl1.setBusinessProcessId(oldTaskImpl.getBusinessProcessId());
    }

    // owner can only be changed if task is either in state ready or ready_for_review
    boolean isOwnerChanged = !Objects.equals(newTaskImpl1.getOwner(), oldTaskImpl.getOwner());
    if (isOwnerChanged && !oldTaskImpl.getState().in(READY, READY_FOR_REVIEW)) {
      throw new InvalidTaskStateException(
          oldTaskImpl.getId(), oldTaskImpl.getState(), READY, READY_FOR_REVIEW);
    }
    if (isOwnerChanged && kadaiEngine.getEngine().getConfiguration().isAddAdditionalUserInfo()) {
      addOwnerAndCreatorLongNames(newTaskImpl);
    }
  }

  private void updateClassificationSummary(TaskImpl newTaskImpl, TaskImpl oldTaskImpl)
      throws ClassificationNotFoundException {
    ClassificationSummary oldClassificationSummary = oldTaskImpl.getClassificationSummary();
    ClassificationSummary newClassificationSummary = newTaskImpl.getClassificationSummary();
    if (newClassificationSummary == null
        || Objects.equals(oldClassificationSummary.getKey(), newClassificationSummary.getKey())) {
      // A same-key update may carry incomplete or caller-modified metadata. Use the DB-loaded
      // summary before calculating service level and priority.
      newTaskImpl.setClassificationSummary(oldClassificationSummary);
      return;
    }

    Classification newClassification =
        this.classificationService.getClassification(
            newClassificationSummary.getKey(), newTaskImpl.getWorkbasketSummary().getDomain());
    newTaskImpl.setClassificationSummary(newClassification.asSummary());
  }

  private void addOwnerAndCreatorLongNames(TaskSummaryImpl task) {
    addOwnerLongName(task);
    addCreatorLongName(task);
  }

  private void addOwnerLongName(TaskSummaryImpl task) {
    if (task.getOwner() != null && !task.getOwner().isEmpty()) {
      User owner = userMapper.findById(task.getOwner());
      if (owner != null) {
        task.setOwnerLongName(owner.getLongName());
      }
    }
  }

  private void addCreatorLongName(TaskSummaryImpl task) {
    if (task.getCreator() == null || task.getCreator().isEmpty()) {
      return;
    }
    if (Objects.equals(task.getOwner(), task.getCreator())) {
      task.setCreatorLongName(task.getOwnerLongName());
      return;
    }

    User creator = userMapper.findById(task.getCreator());
    if (creator != null) {
      task.setCreatorLongName(creator.getLongName());
    }
  }

  private void createTasksCompletedEvents(List<? extends TaskSummary> taskSummaries) {
    eventPublisher.publishingAll(() ->
        taskSummaries.stream()
            .map(task ->
                new TaskCompletedEvent(
                    IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_TASK_HISTORY_EVENT), task))
            .collect(toList()));
  }

  private TaskImpl duplicateTaskExactly(TaskImpl task) {
    TaskImpl oldTask = task.copy();
    oldTask.setId(task.getId());
    oldTask.setExternalId(task.getExternalId());
    oldTask.setAttachments(task.getAttachments());
    oldTask.setSecondaryObjectReferences(task.getSecondaryObjectReferences());
    return oldTask;
  }

  private boolean checkEditTasksPerm(TaskSummary task) {
    WorkbasketQueryImpl query = (WorkbasketQueryImpl) workbasketService.createWorkbasketQuery();
    String workbasketId = task.getWorkbasketSummary().getId();
    WorkbasketSummary workbasket =
        query.idIn(workbasketId).callerHasPermissions(WorkbasketPermission.EDITTASKS).single();
    return workbasket != null;
  }
}
