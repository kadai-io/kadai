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

package io.kadai.workbasket.internal;

import static io.kadai.common.api.SharedConstants.MASTER_DOMAIN;
import static java.util.stream.Collectors.toList;

import io.kadai.common.api.BulkOperationResults;
import io.kadai.common.api.KadaiRole;
import io.kadai.common.api.exceptions.ConcurrencyException;
import io.kadai.common.api.exceptions.DomainNotFoundException;
import io.kadai.common.api.exceptions.InvalidArgumentException;
import io.kadai.common.api.exceptions.KadaiException;
import io.kadai.common.api.exceptions.LogicalDuplicateInPayloadException;
import io.kadai.common.api.exceptions.NotAuthorizedException;
import io.kadai.common.internal.InternalKadaiEngine;
import io.kadai.common.internal.util.IdGenerator;
import io.kadai.common.internal.util.LogSanitizer;
import io.kadai.common.internal.util.ObjectAttributeChangeDetector;
import io.kadai.spi.history.api.KadaiEventPublisher;
import io.kadai.spi.history.api.events.workbasket.WorkbasketAccessItemCreatedEvent;
import io.kadai.spi.history.api.events.workbasket.WorkbasketAccessItemDeletedEvent;
import io.kadai.spi.history.api.events.workbasket.WorkbasketAccessItemUpdatedEvent;
import io.kadai.spi.history.api.events.workbasket.WorkbasketAccessItemsUpdatedEvent;
import io.kadai.spi.history.api.events.workbasket.WorkbasketCreatedEvent;
import io.kadai.spi.history.api.events.workbasket.WorkbasketDeletedEvent;
import io.kadai.spi.history.api.events.workbasket.WorkbasketDistributionTargetAddedEvent;
import io.kadai.spi.history.api.events.workbasket.WorkbasketDistributionTargetRemovedEvent;
import io.kadai.spi.history.api.events.workbasket.WorkbasketDistributionTargetsUpdatedEvent;
import io.kadai.spi.history.api.events.workbasket.WorkbasketHistoryEvent;
import io.kadai.spi.history.api.events.workbasket.WorkbasketMarkedForDeletionEvent;
import io.kadai.spi.history.api.events.workbasket.WorkbasketUpdatedEvent;
import io.kadai.spi.history.internal.KadaiEventBus;
import io.kadai.spi.history.internal.SimpleKadaiEventPublisherImpl;
import io.kadai.task.api.TaskState;
import io.kadai.workbasket.api.WorkbasketAccessItemQuery;
import io.kadai.workbasket.api.WorkbasketPermission;
import io.kadai.workbasket.api.WorkbasketQuery;
import io.kadai.workbasket.api.WorkbasketService;
import io.kadai.workbasket.api.exceptions.NotAuthorizedOnWorkbasketException;
import io.kadai.workbasket.api.exceptions.WorkbasketAccessItemAlreadyExistException;
import io.kadai.workbasket.api.exceptions.WorkbasketAlreadyExistException;
import io.kadai.workbasket.api.exceptions.WorkbasketInUseException;
import io.kadai.workbasket.api.exceptions.WorkbasketMarkedForDeletionException;
import io.kadai.workbasket.api.exceptions.WorkbasketNotFoundException;
import io.kadai.workbasket.api.models.Workbasket;
import io.kadai.workbasket.api.models.WorkbasketAccessItem;
import io.kadai.workbasket.api.models.WorkbasketSummary;
import io.kadai.workbasket.internal.models.WorkbasketAccessItemImpl;
import io.kadai.workbasket.internal.models.WorkbasketImpl;
import io.kadai.workbasket.internal.models.WorkbasketSummaryImpl;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.apache.ibatis.exceptions.PersistenceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** This is the implementation of WorkbasketService. */
public class WorkbasketServiceImpl implements WorkbasketService {

  private static final Logger LOGGER = LoggerFactory.getLogger(WorkbasketServiceImpl.class);

  private final InternalKadaiEngine kadaiEngine;
  private final WorkbasketMapper workbasketMapper;
  private final DistributionTargetMapper distributionTargetMapper;
  private final WorkbasketAccessMapper workbasketAccessMapper;
  private final KadaiEventPublisher<WorkbasketHistoryEvent> eventPublisher;

  public WorkbasketServiceImpl(
      InternalKadaiEngine kadaiEngine,
      KadaiEventBus kadaiEventBus,
      WorkbasketMapper workbasketMapper,
      DistributionTargetMapper distributionTargetMapper,
      WorkbasketAccessMapper workbasketAccessMapper) {
    this.kadaiEngine = kadaiEngine;
    this.workbasketMapper = workbasketMapper;
    this.distributionTargetMapper = distributionTargetMapper;
    this.workbasketAccessMapper = workbasketAccessMapper;
    this.eventPublisher = new SimpleKadaiEventPublisherImpl<>(kadaiEventBus);
  }

  @Override
  public Workbasket getWorkbasket(String workbasketId)
      throws WorkbasketNotFoundException, NotAuthorizedOnWorkbasketException {
    Workbasket result;
    try {
      kadaiEngine.openConnection();
      result = workbasketMapper.findById(workbasketId);

      if (result == null) {
        throw new WorkbasketNotFoundException(workbasketId);
      }

      if (!kadaiEngine
          .getEngine()
          .isUserInRole(
              KadaiRole.ADMIN,
              KadaiRole.BUSINESS_ADMIN,
              KadaiRole.TASK_ADMIN,
              KadaiRole.TASK_ROUTER)) {
        this.checkAuthorization(workbasketId, WorkbasketPermission.READ);
      }
      return result;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public Workbasket getWorkbasket(String workbasketKey, String domain)
      throws WorkbasketNotFoundException, NotAuthorizedOnWorkbasketException {
    if (!kadaiEngine
        .getEngine()
        .isUserInRole(
            KadaiRole.ADMIN,
            KadaiRole.BUSINESS_ADMIN,
            KadaiRole.TASK_ADMIN,
            KadaiRole.TASK_ROUTER)) {
      this.checkAuthorization(workbasketKey, domain, WorkbasketPermission.READ);
    }

    Workbasket workbasket =
        kadaiEngine.executeInDatabaseConnection(
            () -> workbasketMapper.findByKeyAndDomain(workbasketKey, domain));
    if (workbasket == null) {
      throw new WorkbasketNotFoundException(workbasketKey, domain);
    }

    return workbasket;
  }

  @Override
  public Workbasket createWorkbasket(Workbasket newWorkbasket)
      throws InvalidArgumentException,
          WorkbasketAlreadyExistException,
          DomainNotFoundException,
          NotAuthorizedException {
    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);

    WorkbasketImpl workbasket = (WorkbasketImpl) newWorkbasket;
    try {
      kadaiEngine.openConnection();
      Instant now = Instant.now();
      workbasket.setCreated(now);
      workbasket.setModified(now);
      Workbasket existingWorkbasket =
          workbasketMapper.findByKeyAndDomain(newWorkbasket.getKey(), newWorkbasket.getDomain());
      if (existingWorkbasket != null) {
        throw new WorkbasketAlreadyExistException(
            existingWorkbasket.getKey(), existingWorkbasket.getDomain());
      }

      if (workbasket.getId() == null || workbasket.getId().isEmpty()) {
        workbasket.setId(IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET));
      }
      validateWorkbasket(workbasket);
      validateFieldLengths(workbasket);

      workbasketMapper.insert(workbasket);

      eventPublisher.publishing(() -> {
        String details =
            ObjectAttributeChangeDetector.determineChangesInAttributes(
                newWorkbasket("", MASTER_DOMAIN), newWorkbasket);

        return new WorkbasketCreatedEvent(
            IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET_HISTORY_EVENT),
            newWorkbasket,
            details);
      });
      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug("Method createWorkbasket() created Workbasket '{}'", workbasket);
      }
      return workbasket;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public Workbasket updateWorkbasket(Workbasket workbasketToUpdate)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          ConcurrencyException,
          NotAuthorizedException,
          NotAuthorizedOnWorkbasketException {

    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);
    WorkbasketImpl workbasketImplToUpdate = (WorkbasketImpl) workbasketToUpdate;
    validateNameAndType(workbasketToUpdate);

    try {
      kadaiEngine.openConnection();

      Workbasket oldWorkbasket;

      if (workbasketImplToUpdate.getId() == null || workbasketImplToUpdate.getId().isEmpty()) {
        oldWorkbasket =
            getWorkbasket(workbasketImplToUpdate.getKey(), workbasketImplToUpdate.getDomain());
      } else {
        oldWorkbasket = getWorkbasket(workbasketImplToUpdate.getId());
        // changing key or domain is not allowed
        if (!oldWorkbasket.getKey().equals(workbasketToUpdate.getKey())
            || !oldWorkbasket.getDomain().equals(workbasketToUpdate.getDomain())) {
          throw new WorkbasketNotFoundException(
              workbasketToUpdate.getKey(), workbasketToUpdate.getDomain());
        }
      }

      checkModifiedHasNotChanged(oldWorkbasket, workbasketImplToUpdate);
      validateAndPreserveCreated(oldWorkbasket, workbasketImplToUpdate);
      validateFieldLengths(workbasketImplToUpdate);
      workbasketImplToUpdate.setModified(Instant.now());

      if (workbasketImplToUpdate.getId() == null || workbasketImplToUpdate.getId().isEmpty()) {
        workbasketMapper.updateByKeyAndDomain(workbasketImplToUpdate);
      } else {
        workbasketMapper.update(workbasketImplToUpdate);
      }

      eventPublisher.publishing(() -> {
        String details =
            ObjectAttributeChangeDetector.determineChangesInAttributes(
                oldWorkbasket, workbasketToUpdate);

        return new WorkbasketUpdatedEvent(
            IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET_HISTORY_EVENT),
            workbasketToUpdate,
            details);
      });

      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug(
            "Method updateWorkbasket() updated workbasket '{}'", workbasketImplToUpdate.getId());
      }

      return workbasketImplToUpdate;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public WorkbasketAccessItem newWorkbasketAccessItem(String workbasketId, String accessId) {
    WorkbasketAccessItemImpl accessItem = new WorkbasketAccessItemImpl();
    accessItem.setWorkbasketId(workbasketId);
    accessItem.setAccessId(accessId != null ? accessId.toLowerCase() : null);
    return accessItem;
  }

  @Override
  public WorkbasketAccessItem createWorkbasketAccessItem(WorkbasketAccessItem workbasketAccessItem)
      throws InvalidArgumentException,
          WorkbasketNotFoundException,
          WorkbasketAccessItemAlreadyExistException,
          NotAuthorizedException {

    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);
    WorkbasketAccessItemImpl accessItem = (WorkbasketAccessItemImpl) workbasketAccessItem;
    try {
      kadaiEngine.openConnection();
      accessItem.setId(
          IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET_AUTHORIZATION));
      if (workbasketAccessItem.getId() == null
          || workbasketAccessItem.getAccessId() == null
          || workbasketAccessItem.getWorkbasketId() == null) {
        throw new InvalidArgumentException(
            String.format(
                "Checking the preconditions of the current "
                    + "WorkbasketAccessItem failed. WorkbasketAccessItem=%s",
                workbasketAccessItem));
      }
      WorkbasketImpl wb = workbasketMapper.findById(workbasketAccessItem.getWorkbasketId());
      if (wb == null) {
        throw new WorkbasketNotFoundException(workbasketAccessItem.getWorkbasketId());
      }
      accessItem.setWorkbasketKey(wb.getKey());
      validateFieldLengths(accessItem);
      try {
        workbasketAccessMapper.insert(accessItem);

        eventPublisher.publishing(() -> {
          String details =
              ObjectAttributeChangeDetector.determineChangesInAttributes(
                  newWorkbasketAccessItem("", ""), accessItem);

          return new WorkbasketAccessItemCreatedEvent(
              IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET_HISTORY_EVENT),
              wb,
              details);
        });
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug(
              "Method createWorkbasketAccessItem() created workbaskteAccessItem {}", accessItem);
        }
      } catch (PersistenceException e) {
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug(
              "when trying to insert WorkbasketAccessItem {} caught exception", accessItem, e);
        }
        Stream<String> accessItemExistsIdentifier =
            Stream.of(
                "SQLCODE=-803", // DB2
                "uc_accessid_wbid", // POSTGRES
                "UC_ACCESSID_WBID_INDEX_E", // H2
                "ORA-00001" // ORACLE
                );
        if (accessItemExistsIdentifier.anyMatch(e.getMessage()::contains)) {
          throw new WorkbasketAccessItemAlreadyExistException(
              accessItem.getAccessId(), accessItem.getWorkbasketId());
        }
        throw e;
      }
      return accessItem;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public WorkbasketAccessItem updateWorkbasketAccessItem(WorkbasketAccessItem workbasketAccessItem)
      throws InvalidArgumentException, NotAuthorizedException {

    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);
    WorkbasketAccessItemImpl accessItem = (WorkbasketAccessItemImpl) workbasketAccessItem;
    try {
      kadaiEngine.openConnection();
      WorkbasketAccessItem originalItem = workbasketAccessMapper.findById(accessItem.getId());

      if ((originalItem.getAccessId() != null
              && !originalItem.getAccessId().equals(accessItem.getAccessId()))
          || (originalItem.getWorkbasketId() != null
              && !originalItem.getWorkbasketId().equals(accessItem.getWorkbasketId()))) {
        throw new InvalidArgumentException(
            "AccessId and WorkbasketId must not be changed in updateWorkbasketAccessItem calls");
      }
      validateFieldLengths(accessItem);

      workbasketAccessMapper.update(accessItem);

      eventPublisher.publishing(() -> {
        String details =
            ObjectAttributeChangeDetector.determineChangesInAttributes(originalItem, accessItem);

        Workbasket workbasket = workbasketMapper.findById(accessItem.getWorkbasketId());

        return new WorkbasketAccessItemUpdatedEvent(
            IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET_HISTORY_EVENT),
            workbasket,
            details);
      });

      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug(
            "Method updateWorkbasketAccessItem() updated workbasketAccessItem {}", accessItem);
      }
      return accessItem;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public void deleteWorkbasketAccessItem(String accessItemId) throws NotAuthorizedException {
    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);
    try {
      kadaiEngine.openConnection();

      final Optional<WorkbasketAccessItem> accessItemOpt =
          Optional.ofNullable(
              kadaiEngine.getEngine().isHistoryEnabled()
                  ? workbasketAccessMapper.findById(accessItemId)
                  : null);

      workbasketAccessMapper.delete(accessItemId);

      accessItemOpt.ifPresent(accessItem ->
          eventPublisher.publishing(() -> {
            String details =
                ObjectAttributeChangeDetector.determineChangesInAttributes(
                    accessItem, newWorkbasketAccessItem("", ""));
            Workbasket workbasket = workbasketMapper.findById(accessItem.getWorkbasketId());
            return new WorkbasketAccessItemDeletedEvent(
                IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET_HISTORY_EVENT),
                workbasket,
                details);
          }));

      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug(
            "Method deleteWorkbasketAccessItem() deleted workbasketAccessItem wit Id {}",
            accessItemId);
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public void checkAuthorization(String workbasketId, WorkbasketPermission... requestedPermissions)
      throws WorkbasketNotFoundException, NotAuthorizedOnWorkbasketException {
    try {
      kadaiEngine.openConnection();

      if (workbasketMapper.findById(workbasketId) == null) {
        throw new WorkbasketNotFoundException(workbasketId);
      }

      if (skipAuthorizationCheck(requestedPermissions)) {
        return;
      }

      Optional<List<WorkbasketPermission>> grantedPermissions =
          Optional.ofNullable(
                  workbasketAccessMapper.findByWorkbasketAndAccessId(
                      workbasketId, kadaiEngine.getEngine().getCurrentUserContext().getAccessIds()))
              .map(this::getPermissionsFromWorkbasketAccessItem);

      if (grantedPermissions.isEmpty()
          || !new HashSet<>(grantedPermissions.get())
              .containsAll(Arrays.asList(requestedPermissions))) {
        throw new NotAuthorizedOnWorkbasketException(
            kadaiEngine.getEngine().getCurrentUserContext().getUserId(),
            workbasketId,
            requestedPermissions);
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public void checkAuthorization(
      String workbasketKey, String domain, WorkbasketPermission... requestedPermissions)
      throws WorkbasketNotFoundException, NotAuthorizedOnWorkbasketException {
    try {
      kadaiEngine.openConnection();

      if (workbasketMapper.findByKeyAndDomain(workbasketKey, domain) == null) {
        throw new WorkbasketNotFoundException(workbasketKey, domain);
      }
      if (skipAuthorizationCheck(requestedPermissions)) {
        return;
      }

      Optional<List<WorkbasketPermission>> grantedPermissions =
          Optional.ofNullable(
                  workbasketAccessMapper.findByWorkbasketKeyDomainAndAccessId(
                      workbasketKey,
                      domain,
                      kadaiEngine.getEngine().getCurrentUserContext().getAccessIds()))
              .map(this::getPermissionsFromWorkbasketAccessItem);

      if (grantedPermissions.isEmpty()
          || !new HashSet<>(grantedPermissions.get())
              .containsAll(Arrays.asList(requestedPermissions))) {
        throw new NotAuthorizedOnWorkbasketException(
            kadaiEngine.getEngine().getCurrentUserContext().getUserId(),
            workbasketKey,
            domain,
            requestedPermissions);
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public List<WorkbasketAccessItem> getWorkbasketAccessItems(String workbasketId)
      throws NotAuthorizedException {
    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);
    List<WorkbasketAccessItem> result = new ArrayList<>();
    try {
      kadaiEngine.openConnection();
      List<WorkbasketAccessItemImpl> queryResult =
          workbasketAccessMapper.findByWorkbasketId(workbasketId);
      result.addAll(queryResult);
      return result;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public void setWorkbasketAccessItems(
      String workbasketId, List<WorkbasketAccessItem> wbAccessItems)
      throws LogicalDuplicateInPayloadException,
          InvalidArgumentException,
          WorkbasketNotFoundException,
          NotAuthorizedException,
          NotAuthorizedOnWorkbasketException {
    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);

    try {
      kadaiEngine.openConnection();
      // This also verifies that the caller is authorized to update the parent Workbasket.
      Workbasket parentWorkbasket = getWorkbasket(workbasketId);

      // The existing identities are needed to distinguish updates to owned items from attempts to
      // insert a caller-selected identity. Load them before validating the whole replacement.
      List<WorkbasketAccessItemImpl> currentAccessItems =
          workbasketAccessMapper.findByWorkbasketId(workbasketId);
      List<WorkbasketAccessItemImpl> accessItems =
          checkAccessItemsPreconditionsAndSetId(
              workbasketId, parentWorkbasket.getKey(), wbAccessItems, currentAccessItems);
      accessItems.forEach(this::validateFieldLengths);
      final List<WorkbasketAccessItemImpl> originalAccessItems =
          kadaiEngine.getEngine().isHistoryEnabled() ? currentAccessItems : new ArrayList<>();

      // delete all current ones
      workbasketAccessMapper.deleteAllAccessItemsForWorkbasketId(workbasketId);
      accessItems.forEach(workbasketAccessMapper::insert);

      eventPublisher.publishing(() -> {
        String details =
            ObjectAttributeChangeDetector.determineChangesInAttributes(
                originalAccessItems, new ArrayList<>(accessItems));
        Workbasket workbasket = workbasketMapper.findById(workbasketId);
        return new WorkbasketAccessItemsUpdatedEvent(
            IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET_HISTORY_EVENT),
            workbasket,
            details);
      });
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public WorkbasketQuery createWorkbasketQuery() {
    return new WorkbasketQueryImpl(kadaiEngine);
  }

  @Override
  public WorkbasketAccessItemQuery createWorkbasketAccessItemQuery() throws NotAuthorizedException {
    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.ADMIN, KadaiRole.BUSINESS_ADMIN);
    return new WorkbasketAccessItemQueryImpl(this.kadaiEngine);
  }

  @Override
  public Workbasket newWorkbasket(String key, String domain) {
    WorkbasketImpl wb = new WorkbasketImpl();
    wb.setDomain(domain);
    wb.setKey(key);
    return wb;
  }

  @Override
  public List<WorkbasketPermission> getPermissionsForWorkbasket(String workbasketId) {
    WorkbasketAccessItem wbAcc =
        kadaiEngine.executeInDatabaseConnection(() ->
            workbasketAccessMapper.findByWorkbasketAndAccessId(
                workbasketId, kadaiEngine.getEngine().getCurrentUserContext().getAccessIds()));
    return this.getPermissionsFromWorkbasketAccessItem(wbAcc);
  }

  @Override
  public List<WorkbasketSummary> getDistributionTargets(String workbasketId)
      throws WorkbasketNotFoundException, NotAuthorizedOnWorkbasketException {
    List<WorkbasketSummary> result = new ArrayList<>();
    try {
      kadaiEngine.openConnection();
      // check that source workbasket exists
      getWorkbasket(workbasketId);
      if (!kadaiEngine
          .getEngine()
          .isUserInRole(KadaiRole.ADMIN, KadaiRole.BUSINESS_ADMIN, KadaiRole.TASK_ADMIN)) {
        checkAuthorization(workbasketId, WorkbasketPermission.READ);
      }
      List<WorkbasketSummaryImpl> distributionTargets =
          workbasketMapper.findDistributionTargets(workbasketId);
      result.addAll(distributionTargets);
      return result;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public List<WorkbasketSummary> getDistributionTargets(String workbasketKey, String domain)
      throws WorkbasketNotFoundException, NotAuthorizedOnWorkbasketException {

    List<WorkbasketSummary> result = new ArrayList<>();
    try {
      kadaiEngine.openConnection();
      // check that source workbasket exists
      Workbasket workbasket = getWorkbasket(workbasketKey, domain);
      if (!kadaiEngine
          .getEngine()
          .isUserInRole(KadaiRole.ADMIN, KadaiRole.BUSINESS_ADMIN, KadaiRole.TASK_ADMIN)) {
        checkAuthorization(workbasket.getId(), WorkbasketPermission.READ);
      }
      List<WorkbasketSummaryImpl> distributionTargets =
          workbasketMapper.findDistributionTargets(workbasket.getId());
      result.addAll(distributionTargets);
      return result;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public void setDistributionTargets(String sourceWorkbasketId, List<String> targetWorkbasketIds)
      throws WorkbasketNotFoundException,
          NotAuthorizedException,
          NotAuthorizedOnWorkbasketException {

    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);
    try {
      kadaiEngine.openConnection();
      // check existence of source workbasket
      WorkbasketImpl sourceWorkbasket = (WorkbasketImpl) getWorkbasket(sourceWorkbasketId);

      final List<String> originalTargetWorkbasketIds =
          kadaiEngine.getEngine().isHistoryEnabled()
              ? distributionTargetMapper.findBySourceId(sourceWorkbasketId)
              : new ArrayList<>();

      distributionTargetMapper.deleteAllDistributionTargetsBySourceId(sourceWorkbasketId);

      sourceWorkbasket.setModified(Instant.now());
      workbasketMapper.update(sourceWorkbasket);

      if (targetWorkbasketIds != null) {
        for (String targetId : targetWorkbasketIds) {
          // check for existence of target workbasket
          getWorkbasket(targetId);
          distributionTargetMapper.insert(sourceWorkbasketId, targetId);
          if (LOGGER.isDebugEnabled()) {
            LOGGER.debug(
                "Method setDistributionTargets() created distribution target "
                    + "for source '{}' and target {}",
                LogSanitizer.stripLineBreakingChars(sourceWorkbasketId),
                LogSanitizer.stripLineBreakingChars(targetId));
          }
        }

        if (!targetWorkbasketIds.isEmpty()) {
          eventPublisher.publishing(() -> {
            String details =
                ObjectAttributeChangeDetector.determineChangesInAttributes(
                    originalTargetWorkbasketIds, targetWorkbasketIds);

            return new WorkbasketDistributionTargetsUpdatedEvent(
                IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET_HISTORY_EVENT),
                sourceWorkbasket,
                details);
          });
        }
      }

    } finally {
      kadaiEngine.returnConnection();
      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug(
            "setDistributionTargets set {} distribution targets to source workbasket {} ",
            targetWorkbasketIds == null ? 0 : targetWorkbasketIds.size(),
            LogSanitizer.stripLineBreakingChars(sourceWorkbasketId));
      }
    }
  }

  @Override
  public void addDistributionTarget(String sourceWorkbasketId, String targetWorkbasketId)
      throws WorkbasketNotFoundException,
          NotAuthorizedException,
          NotAuthorizedOnWorkbasketException {

    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);
    try {
      kadaiEngine.openConnection();
      // check existence of source workbasket
      WorkbasketImpl sourceWorkbasket = (WorkbasketImpl) getWorkbasket(sourceWorkbasketId);
      // check existence of target workbasket
      getWorkbasket(targetWorkbasketId);
      // check whether the target is already set as target
      int numOfDistTargets =
          distributionTargetMapper.getNumberOfDistributionTargets(
              sourceWorkbasketId, targetWorkbasketId);
      if (numOfDistTargets > 0) {
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug(
              "addDistributionTarget detected that the specified "
                  + "distribution target exists already. Doing nothing.");
        }
      } else {
        distributionTargetMapper.insert(sourceWorkbasketId, targetWorkbasketId);

        eventPublisher.publishing(() -> {
          String details =
              "{\"changes\":{\"newValue\":\"" + targetWorkbasketId + "\",\"oldValue\":\"\"}}";

          return new WorkbasketDistributionTargetAddedEvent(
              IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET_HISTORY_EVENT),
              sourceWorkbasket,
              details);
        });
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug(
              "addDistributionTarget inserted distribution target sourceId = {}, targetId = {}",
              sourceWorkbasketId,
              targetWorkbasketId);
        }
        sourceWorkbasket.setModified(Instant.now());
        workbasketMapper.update(sourceWorkbasket);
      }

    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public void removeDistributionTarget(String sourceWorkbasketId, String targetWorkbasketId)
      throws NotAuthorizedException, NotAuthorizedOnWorkbasketException {

    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);
    try {
      kadaiEngine.openConnection();
      // don't check existence of source / target workbasket to enable cleanup even if the db is
      // corrupted
      // check whether the target is set as target
      int numberOfDistTargets =
          distributionTargetMapper.getNumberOfDistributionTargets(
              sourceWorkbasketId, targetWorkbasketId);
      if (numberOfDistTargets > 0) {
        distributionTargetMapper.delete(sourceWorkbasketId, targetWorkbasketId);

        eventPublisher.tryPublishing(() ->
            Optional.ofNullable(workbasketMapper.findById(sourceWorkbasketId))
                .map(workbasket -> {
                  String details =
                      "{\"changes\":{\"newValue\":\"\",\"oldValue\":\""
                          + targetWorkbasketId
                          + "\"}}";

                  return new WorkbasketDistributionTargetRemovedEvent(
                      IdGenerator.generateWithPrefix(
                          IdGenerator.ID_PREFIX_WORKBASKET_HISTORY_EVENT),
                      workbasket,
                      details);
                }));
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug(
              "removeDistributionTarget deleted distribution target sourceId = {}, targetId = {}",
              LogSanitizer.stripLineBreakingChars(sourceWorkbasketId),
              LogSanitizer.stripLineBreakingChars(targetWorkbasketId));
        }

        try {
          WorkbasketImpl sourceWorkbasket = (WorkbasketImpl) getWorkbasket(sourceWorkbasketId);
          sourceWorkbasket.setModified(Instant.now());
          workbasketMapper.update(sourceWorkbasket);
        } catch (WorkbasketNotFoundException e) {
          if (LOGGER.isDebugEnabled()) {
            LOGGER.debug(
                "removeDistributionTarget found that the source workbasket {} "
                    + "doesn't exist. Ignoring the request... ",
                sourceWorkbasketId);
          }
        }

      } else {
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug(
              "removeDistributionTarget detected that the specified distribution "
                  + "target doesn't exist. Doing nothing...");
        }
      }
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public boolean deleteWorkbasket(String workbasketId)
      throws WorkbasketNotFoundException,
          WorkbasketInUseException,
          InvalidArgumentException,
          NotAuthorizedException,
          NotAuthorizedOnWorkbasketException {
    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);

    validateId(workbasketId);

    try {
      kadaiEngine.openConnection();

      Workbasket workbasketToDelete;
      try {
        workbasketToDelete = this.getWorkbasket(workbasketId);
      } catch (WorkbasketNotFoundException ex) {
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug("Workbasket with workbasketId = {} is already deleted?", workbasketId);
        }
        throw ex;
      }

      long countTasksNotCompletedInWorkbasket =
          kadaiEngine
              .getEngine()
              .runAsAdmin(() -> getCountTasksNotCompletedByWorkbasketId(workbasketId));

      if (countTasksNotCompletedInWorkbasket > 0) {
        throw new WorkbasketInUseException(workbasketId);
      }

      long countTasksInWorkbasket =
          kadaiEngine.getEngine().runAsAdmin(() -> getCountTasksByWorkbasketId(workbasketId));

      boolean canBeDeletedNow = countTasksInWorkbasket == 0;

      if (canBeDeletedNow) {
        workbasketMapper.delete(workbasketId);
        deleteReferencesToWorkbasket(workbasketId);

        eventPublisher.publishing(() -> {
          String details =
              ObjectAttributeChangeDetector.determineChangesInAttributes(
                  workbasketToDelete, newWorkbasket("", MASTER_DOMAIN));

          return new WorkbasketDeletedEvent(
              IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET_HISTORY_EVENT),
              workbasketToDelete,
              details);
        });
      } else {
        markWorkbasketForDeletion(workbasketId);
      }

      return canBeDeletedNow;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  public BulkOperationResults<String, KadaiException> deleteWorkbaskets(List<String> workbasketsIds)
      throws InvalidArgumentException, NotAuthorizedException {

    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);

    try {
      kadaiEngine.openConnection();
      if (workbasketsIds == null || workbasketsIds.isEmpty()) {
        throw new InvalidArgumentException("List of WorkbasketIds must not be null.");
      }
      BulkOperationResults<String, KadaiException> bulkLog = new BulkOperationResults<>();

      Iterator<String> iterator = workbasketsIds.iterator();
      String workbasketIdForDeleting = null;
      while (iterator.hasNext()) {
        try {
          workbasketIdForDeleting = iterator.next();
          if (!deleteWorkbasket(workbasketIdForDeleting)) {
            bulkLog.addError(
                workbasketIdForDeleting,
                new WorkbasketMarkedForDeletionException(workbasketIdForDeleting));
          }
        } catch (KadaiException ex) {
          bulkLog.addError(workbasketIdForDeleting, ex);
        }
      }
      return bulkLog;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public List<WorkbasketSummary> getDistributionSources(String workbasketId)
      throws WorkbasketNotFoundException, NotAuthorizedOnWorkbasketException {
    List<WorkbasketSummary> result = new ArrayList<>();
    try {
      kadaiEngine.openConnection();
      // check that source workbasket exists
      getWorkbasket(workbasketId);
      if (!kadaiEngine.getEngine().isUserInRole(KadaiRole.ADMIN, KadaiRole.BUSINESS_ADMIN)) {
        checkAuthorization(workbasketId, WorkbasketPermission.READ);
      }
      List<WorkbasketSummaryImpl> distributionSources =
          workbasketMapper.findDistributionSources(workbasketId);
      result.addAll(distributionSources);
      return result;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public List<WorkbasketSummary> getDistributionSources(String workbasketKey, String domain)
      throws WorkbasketNotFoundException, NotAuthorizedOnWorkbasketException {

    List<WorkbasketSummary> result = new ArrayList<>();
    try {
      kadaiEngine.openConnection();
      // check that source workbasket exists
      Workbasket workbasket = getWorkbasket(workbasketKey, domain);
      if (!kadaiEngine.getEngine().isUserInRole(KadaiRole.ADMIN, KadaiRole.BUSINESS_ADMIN)) {
        checkAuthorization(workbasket.getId(), WorkbasketPermission.READ);
      }
      List<WorkbasketSummaryImpl> distributionSources =
          workbasketMapper.findDistributionSources(workbasket.getId());
      result.addAll(distributionSources);
      return result;
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  @Override
  public void deleteWorkbasketAccessItemsForAccessId(String accessId)
      throws NotAuthorizedException {
    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);
    try {
      kadaiEngine.openConnection();
      if (accessId != null) {
        accessId = accessId.toLowerCase();
      }

      final List<WorkbasketAccessItemImpl> workbasketAccessItems =
          kadaiEngine.getEngine().isHistoryEnabled()
              ? workbasketAccessMapper.findByAccessId(accessId)
              : new ArrayList<>();

      workbasketAccessMapper.deleteAccessItemsForAccessId(accessId);

      eventPublisher.publishingAll(() ->
          workbasketAccessItems.stream()
              .map(accessItem -> {
                String details =
                    ObjectAttributeChangeDetector.determineChangesInAttributes(
                        accessItem, new WorkbasketAccessItemImpl());
                Workbasket workbasket = workbasketMapper.findById(accessItem.getWorkbasketId());
                return new WorkbasketAccessItemDeletedEvent(
                    IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET_HISTORY_EVENT),
                    workbasket,
                    details);
              })
              .collect(toList()));
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  /**
   * Check if current workbasket is based on the newest (by modified).
   *
   * @param oldWorkbasket the old workbasket in the system
   * @param workbasketImplToUpdate the workbasket to update
   * @throws ConcurrencyException if the workbasket has been modified by some other process; that's
   *     the case if the given modified timestamp differs from the one in the database
   */
  public void checkModifiedHasNotChanged(
      Workbasket oldWorkbasket, WorkbasketImpl workbasketImplToUpdate) throws ConcurrencyException {

    if (!oldWorkbasket.getModified().equals(workbasketImplToUpdate.getModified())) {
      throw new ConcurrencyException(workbasketImplToUpdate.getId());
    }
  }

  private void validateAndPreserveCreated(
      Workbasket oldWorkbasket, WorkbasketImpl workbasketImplToUpdate)
      throws InvalidArgumentException {
    Instant requestedCreated = workbasketImplToUpdate.getCreated();
    if (requestedCreated != null && !requestedCreated.equals(oldWorkbasket.getCreated())) {
      throw new InvalidArgumentException("The Workbasket creation timestamp cannot be changed.");
    }
    workbasketImplToUpdate.setCreated(oldWorkbasket.getCreated());
  }

  private List<WorkbasketAccessItemImpl> checkAccessItemsPreconditionsAndSetId(
      String workbasketId,
      String workbasketKey,
      List<WorkbasketAccessItem> wbAccessItems,
      List<WorkbasketAccessItemImpl> currentAccessItems)
      throws InvalidArgumentException, LogicalDuplicateInPayloadException {
    if (wbAccessItems == null) {
      throw new InvalidArgumentException("Workbasket access items must not be null.");
    }

    Map<String, WorkbasketAccessItemImpl> currentItemsById = new HashMap<>();
    for (WorkbasketAccessItemImpl currentAccessItem : currentAccessItems) {
      currentItemsById.put(currentAccessItem.getId(), currentAccessItem);
    }

    Set<String> ids = new HashSet<>();
    Set<String> accessIds = new HashSet<>();
    List<WorkbasketAccessItemImpl> accessItems = new ArrayList<>();

    for (WorkbasketAccessItem workbasketAccessItem : wbAccessItems) {
      if (workbasketAccessItem == null) {
        throw new InvalidArgumentException("Workbasket access items must not contain null items.");
      }

      WorkbasketAccessItemImpl wbAccessItemImpl = (WorkbasketAccessItemImpl) workbasketAccessItem;
      String suppliedWorkbasketId = wbAccessItemImpl.getWorkbasketId();
      if (suppliedWorkbasketId == null || suppliedWorkbasketId.isEmpty()) {
        wbAccessItemImpl.setWorkbasketId(workbasketId);
      } else if (!suppliedWorkbasketId.equals(workbasketId)) {
        throw new InvalidArgumentException(
            String.format(
                "The WorkbasketAccessItem Workbasket ID '%s' does not match target '%s'.",
                suppliedWorkbasketId, workbasketId));
      }

      String accessId = wbAccessItemImpl.getAccessId();
      if (accessId == null || accessId.isBlank()) {
        throw new InvalidArgumentException(
            String.format(
                "Checking the preconditions of the current WorkbasketAccessItem failed "
                    + "- accessId is null or empty. WorkbasketAccessItem=%s, accessId=%s",
                workbasketAccessItem, accessId));
      }
      accessId = accessId.toLowerCase();
      wbAccessItemImpl.setAccessId(accessId);
      wbAccessItemImpl.setWorkbasketKey(workbasketKey);

      if (!accessIds.add(accessId)) {
        throw new LogicalDuplicateInPayloadException(accessId);
      }

      String accessItemId = wbAccessItemImpl.getId();
      if (accessItemId == null || accessItemId.isEmpty()) {
        wbAccessItemImpl.setId(
            IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET_AUTHORIZATION));
      } else {
        if (!ids.add(accessItemId)) {
          throw new InvalidArgumentException(
              String.format("WorkbasketAccessItem ID '%s' occurs more than once.", accessItemId));
        }
        WorkbasketAccessItemImpl currentItem = currentItemsById.get(accessItemId);
        if (currentItem == null || !workbasketId.equals(currentItem.getWorkbasketId())) {
          throw new InvalidArgumentException(
              String.format(
                  "WorkbasketAccessItem ID '%s' is not owned by Workbasket '%s'.",
                  accessItemId, workbasketId));
        }
        if (!accessId.equals(currentItem.getAccessId().toLowerCase())) {
          throw new InvalidArgumentException(
              String.format(
                  "WorkbasketAccessItem ID '%s' cannot be assigned to a different access ID.",
                  accessItemId));
        }
      }
      accessItems.add(wbAccessItemImpl);
    }
    return accessItems;
  }

  private long getCountTasksByWorkbasketId(String workbasketId) {
    return kadaiEngine
        .getEngine()
        .getTaskService()
        .createTaskQuery()
        .workbasketIdIn(workbasketId)
        .count();
  }

  private long getCountTasksNotCompletedByWorkbasketId(String workbasketId) {
    return kadaiEngine
        .getEngine()
        .getTaskService()
        .createTaskQuery()
        .workbasketIdIn(workbasketId)
        .stateNotIn(TaskState.COMPLETED, TaskState.TERMINATED, TaskState.CANCELLED)
        .count();
  }

  private boolean skipAuthorizationCheck(WorkbasketPermission... requestedPermissions) {

    // Skip permission check if security is not enabled
    if (!kadaiEngine.getEngine().getConfiguration().isSecurityEnabled()) {
      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug("Skipping permissions check since security is disabled.");
      }
      return true;
    }

    if (Arrays.asList(requestedPermissions).contains(WorkbasketPermission.READ)) {

      if (kadaiEngine.getEngine().isUserInRole(KadaiRole.ADMIN)) {
        if (LOGGER.isDebugEnabled()) {
          LOGGER.debug("Skipping read permissions check since user is in role ADMIN");
        }
        return true;
      }
    } else if (kadaiEngine.getEngine().isUserInRole(KadaiRole.ADMIN, KadaiRole.TASK_ADMIN)) {
      if (LOGGER.isDebugEnabled()) {
        LOGGER.debug("Skipping permissions check since user is in role ADMIN or TASK_ADMIN.");
      }
      return true;
    }

    return false;
  }

  private void validateWorkbasket(Workbasket workbasket)
      throws DomainNotFoundException, InvalidArgumentException {
    // check that required properties (database not null) are set
    validateNameAndType(workbasket);

    if (workbasket.getId() == null || workbasket.getId().isEmpty()) {
      throw new InvalidArgumentException("Id must not be null for " + workbasket);
    }
    if (workbasket.getKey() == null || workbasket.getKey().isEmpty()) {
      throw new InvalidArgumentException("Key must not be null for " + workbasket);
    }
    if (workbasket.getDomain() == null) {
      throw new InvalidArgumentException("Domain must not be null for " + workbasket);
    }
    if (MASTER_DOMAIN.equals(workbasket.getDomain())) {
      throw new InvalidArgumentException(
          "Workbaskets can't be created in the master domain: " + workbasket);
    }
    if (!kadaiEngine.domainExists(workbasket.getDomain())) {
      throw new DomainNotFoundException(workbasket.getDomain());
    }
  }

  private void validateFieldLengths(Workbasket workbasket) {
    kadaiEngine
        .getFieldLengthValidator()
        .validate(
            WorkbasketFieldLimits.WORKBASKET_ENTITY, workbasket, WorkbasketFieldLimits.WORKBASKET);
  }

  private void validateFieldLengths(WorkbasketAccessItem accessItem) {
    kadaiEngine
        .getFieldLengthValidator()
        .validate(
            WorkbasketFieldLimits.WORKBASKET_ACCESS_ITEM_ENTITY,
            accessItem,
            WorkbasketFieldLimits.WORKBASKET_ACCESS_ITEM);
  }

  private void validateId(String workbasketId) throws InvalidArgumentException {
    if (workbasketId == null) {
      throw new InvalidArgumentException("The WorkbasketId can't be NULL");
    }
    if (workbasketId.isEmpty()) {
      throw new InvalidArgumentException("The WorkbasketId can't be EMPTY for deleteWorkbasket()");
    }
  }

  private void validateNameAndType(Workbasket workbasket) throws InvalidArgumentException {
    if (workbasket.getName() == null) {
      throw new InvalidArgumentException("Name must not be NULL for " + workbasket);
    }
    if (workbasket.getName().isEmpty()) {
      throw new InvalidArgumentException("Name must not be EMPTY for " + workbasket);
    }
    if (workbasket.getType() == null) {
      throw new InvalidArgumentException("Type must not be NULL for " + workbasket);
    }
  }

  private List<WorkbasketPermission> getPermissionsFromWorkbasketAccessItem(
      WorkbasketAccessItem workbasketAccessItem) {
    List<WorkbasketPermission> permissions = new ArrayList<>();
    if (workbasketAccessItem == null) {
      return permissions;
    }
    for (WorkbasketPermission permission : WorkbasketPermission.values()) {
      if (workbasketAccessItem.getPermission(permission)) {
        permissions.add(permission);
      }
    }
    return permissions;
  }

  private void markWorkbasketForDeletion(String workbasketId)
      throws InvalidArgumentException, NotAuthorizedException {
    kadaiEngine.getEngine().checkRoleMembership(KadaiRole.BUSINESS_ADMIN, KadaiRole.ADMIN);
    try {
      kadaiEngine.openConnection();
      validateId(workbasketId);
      WorkbasketImpl workbasket = workbasketMapper.findById(workbasketId);
      workbasket.setMarkedForDeletion(true);
      workbasketMapper.update(workbasket);

      eventPublisher.publishing(() ->
          new WorkbasketMarkedForDeletionEvent(
              IdGenerator.generateWithPrefix(IdGenerator.ID_PREFIX_WORKBASKET_HISTORY_EVENT),
              workbasket,
              null));
    } finally {
      kadaiEngine.returnConnection();
    }
  }

  private void deleteReferencesToWorkbasket(String workbasketId) {
    // deletes sub-tables workbasket references
    distributionTargetMapper.deleteAllDistributionTargetsBySourceId(workbasketId);
    distributionTargetMapper.deleteAllDistributionTargetsByTargetId(workbasketId);
    workbasketAccessMapper.deleteAllAccessItemsForWorkbasketId(workbasketId);
  }
}
