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

package io.kadai.workbasket.rest;

import static io.kadai.common.internal.util.CheckedFunction.wrapping;

import io.kadai.common.api.exceptions.ConcurrencyException;
import io.kadai.common.api.exceptions.DomainNotFoundException;
import io.kadai.common.api.exceptions.InvalidArgumentException;
import io.kadai.common.api.exceptions.LogicalDuplicateInPayloadException;
import io.kadai.common.api.exceptions.NotAuthorizedException;
import io.kadai.common.rest.RestEndpoints;
import io.kadai.common.rest.util.RequestBodyValidator;
import io.kadai.workbasket.api.WorkbasketQuery;
import io.kadai.workbasket.api.WorkbasketService;
import io.kadai.workbasket.api.exceptions.NotAuthorizedOnWorkbasketException;
import io.kadai.workbasket.api.exceptions.WorkbasketAccessItemAlreadyExistException;
import io.kadai.workbasket.api.exceptions.WorkbasketAlreadyExistException;
import io.kadai.workbasket.api.exceptions.WorkbasketNotFoundException;
import io.kadai.workbasket.api.models.Workbasket;
import io.kadai.workbasket.api.models.WorkbasketAccessItem;
import io.kadai.workbasket.api.models.WorkbasketSummary;
import io.kadai.workbasket.internal.models.WorkbasketImpl;
import io.kadai.workbasket.rest.assembler.WorkbasketAccessItemRepresentationModelAssembler;
import io.kadai.workbasket.rest.assembler.WorkbasketDefinitionRepresentationModelAssembler;
import io.kadai.workbasket.rest.assembler.WorkbasketRepresentationModelAssembler;
import io.kadai.workbasket.rest.models.WorkbasketAccessItemRepresentationModel;
import io.kadai.workbasket.rest.models.WorkbasketDefinitionCollectionRepresentationModel;
import io.kadai.workbasket.rest.models.WorkbasketDefinitionRepresentationModel;
import io.kadai.workbasket.rest.models.WorkbasketRepresentationModel;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.config.EnableHypermediaSupport;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Controller for all {@link WorkbasketDefinitionRepresentationModel} related endpoints. */
@RestController
@EnableHypermediaSupport(type = EnableHypermediaSupport.HypermediaType.HAL)
public class WorkbasketDefinitionController implements WorkbasketDefinitionApi {

  private final WorkbasketService workbasketService;
  private final WorkbasketDefinitionRepresentationModelAssembler workbasketDefinitionAssembler;
  private final WorkbasketRepresentationModelAssembler workbasketAssembler;
  private final WorkbasketAccessItemRepresentationModelAssembler accessItemAssembler;
  private final JsonMapper jsonMapper;

  @Autowired
  WorkbasketDefinitionController(
      WorkbasketService workbasketService,
      WorkbasketDefinitionRepresentationModelAssembler workbasketDefinitionAssembler,
      WorkbasketRepresentationModelAssembler workbasketAssembler,
      WorkbasketAccessItemRepresentationModelAssembler accessItemAssembler,
      JsonMapper jsonMapper) {
    this.workbasketService = workbasketService;
    this.workbasketDefinitionAssembler = workbasketDefinitionAssembler;
    this.workbasketAssembler = workbasketAssembler;
    this.accessItemAssembler = accessItemAssembler;
    this.jsonMapper = jsonMapper;
  }

  @GetMapping(path = RestEndpoints.URL_WORKBASKET_DEFINITIONS)
  public ResponseEntity<WorkbasketDefinitionCollectionRepresentationModel> exportWorkbaskets(
      @RequestParam(value = "domain", required = false) String[] domain) {
    WorkbasketQuery query = workbasketService.createWorkbasketQuery();
    Optional.ofNullable(domain).ifPresent(query::domainIn);

    List<WorkbasketSummary> workbasketSummaryList = query.list();

    WorkbasketDefinitionCollectionRepresentationModel pageModel =
        workbasketSummaryList.stream()
            .map(WorkbasketSummary::getId)
            .map(wrapping(workbasketService::getWorkbasket))
            .collect(
                Collectors.collectingAndThen(
                    Collectors.toList(), workbasketDefinitionAssembler::toKadaiCollectionModel));

    return ResponseEntity.ok(pageModel);
  }

  @PostMapping(
      path = RestEndpoints.URL_WORKBASKET_DEFINITIONS,
      consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional(rollbackFor = Exception.class)
  public ResponseEntity<Void> importWorkbaskets(@RequestParam("file") MultipartFile file)
      throws IOException,
          DomainNotFoundException,
          InvalidArgumentException,
          LogicalDuplicateInPayloadException,
          WorkbasketNotFoundException,
          WorkbasketAccessItemAlreadyExistException,
          ConcurrencyException,
          NotAuthorizedOnWorkbasketException,
          NotAuthorizedException {
    WorkbasketDefinitionCollectionRepresentationModel definitions =
        jsonMapper.readValue(file.getInputStream(), new TypeReference<>() {});
    verifyNoMissingObjects(definitions);

    // key: logical ID
    // value: system ID (in database)
    Map<String, String> systemIds =
        workbasketService.createWorkbasketQuery().list().stream()
            .collect(Collectors.toMap(this::logicalId, WorkbasketSummary::getId));
    checkForDuplicates(definitions.getContent());

    // key: old system ID
    // value: system ID
    Map<String, String> idConversion = new HashMap<>();

    // STEP 1: update or create workbaskets from the import
    for (WorkbasketDefinitionRepresentationModel definition : definitions.getContent()) {
      Workbasket importedWb = workbasketAssembler.toEntityModel(definition.getWorkbasket());
      String newId;
      WorkbasketImpl workbasketForImport = (WorkbasketImpl) prepareWorkbasketForImport(importedWb);
      if (systemIds.containsKey(logicalId(importedWb))) {
        Workbasket modifiedWb =
            workbasketService.getWorkbasket(importedWb.getKey(), importedWb.getDomain());
        workbasketForImport.setModified(modifiedWb.getModified());
        workbasketService.updateWorkbasket(workbasketForImport);

        newId = systemIds.get(logicalId(importedWb));
      } else {
        try {
          newId = workbasketService.createWorkbasket(workbasketForImport).getId();
        } catch (WorkbasketAlreadyExistException ignore) {
          // Cannot exist because we previously checked and then updated
          newId = null; // required to appease compilers non-initialized error
        }
      }

      // Since we would have a n² runtime when doing a lookup and updating the access items we
      // decided to
      // simply delete all existing accessItems and create new ones.
      verifyAuthorizationsMatchWorkbasket(definition.getAuthorizations(), importedWb);
      for (WorkbasketAccessItem accessItem : workbasketService.getWorkbasketAccessItems(newId)) {
        workbasketService.deleteWorkbasketAccessItem(accessItem.getId());
      }
      for (WorkbasketAccessItemRepresentationModel authorization : definition.getAuthorizations()) {
        authorization.setWorkbasketId(newId);
        workbasketService.createWorkbasketAccessItem(
            accessItemAssembler.toEntityModel(authorization));
      }
      idConversion.put(importedWb.getId(), newId);
    }

    // STEP 2: update distribution targets
    // This can not be done in step 1 because the system IDs are only known after step 1
    for (WorkbasketDefinitionRepresentationModel definition : definitions.getContent()) {
      List<String> distributionTargets = new ArrayList<>();
      for (String oldId : definition.getDistributionTargets()) {
        if (idConversion.containsKey(oldId)) {
          distributionTargets.add(idConversion.get(oldId));
        } else if (systemIds.containsValue(oldId)) {
          distributionTargets.add(oldId);
        } else {
          throw new InvalidArgumentException(
              String.format(
                  "invalid import state: Workbasket '%s' does not exist in the given import list",
                  oldId));
        }
      }

      workbasketService.setDistributionTargets(
          // no verification necessary since the workbasket was already imported in step 1.
          idConversion.get(definition.getWorkbasket().getWorkbasketId()), distributionTargets);
    }
    return ResponseEntity.noContent().build();
  }

  private static void verifyNoMissingObjects(
      WorkbasketDefinitionCollectionRepresentationModel definitions)
      throws InvalidArgumentException {
    RequestBodyValidator.requireNonNull(definitions, "file");
    RequestBodyValidator.requireNonNullElements(definitions.getContent(), "workbasketDefinitions");
    for (WorkbasketDefinitionRepresentationModel definition : definitions.getContent()) {
      RequestBodyValidator.requireNonNull(definition.getWorkbasket(), "workbasket");
      RequestBodyValidator.requireNonNullElements(definition.getAuthorizations(), "authorizations");
      RequestBodyValidator.requireNonNullElements(
          definition.getDistributionTargets(), "distributionTargets");
    }
  }

  // One matching authorization is enough, the others may omit the reference to the Workbasket.
  private static void verifyAuthorizationsMatchWorkbasket(
      Collection<WorkbasketAccessItemRepresentationModel> authorizations, Workbasket importedWb)
      throws InvalidArgumentException {
    boolean authenticated =
        authorizations.stream()
            .anyMatch(access ->
                access.getWorkbasketId() != null
                    && access.getWorkbasketId().equals(importedWb.getId())
                    && access.getWorkbasketKey() != null
                    && access.getWorkbasketKey().equals(importedWb.getKey()));
    if (authenticated || authorizations.isEmpty()) {
      return;
    }
    for (WorkbasketAccessItemRepresentationModel access : authorizations) {
      RequestBodyValidator.requireNonNull(access.getWorkbasketId(), "authorizations.workbasketId");
      RequestBodyValidator.requireNonNull(
          access.getWorkbasketKey(), "authorizations.workbasketKey");
    }
    throw new InvalidArgumentException(
        "The given Authentications for Workbasket "
            + importedWb.getId()
            + " don't match in WorkbasketId and WorkbasketKey. "
            + "Please provide consistent WorkbasketDefinitions");
  }

  private Workbasket prepareWorkbasketForImport(Workbasket importedWb) {
    WorkbasketRepresentationModel wbRes = workbasketAssembler.toModel(importedWb);
    // Exported system IDs and creation timestamps are mapping metadata, not persistence inputs.
    wbRes.setWorkbasketId(null);
    wbRes.setCreated(null);
    wbRes.setModified(null);
    return workbasketAssembler.toEntityModel(wbRes);
  }

  private void checkForDuplicates(Collection<WorkbasketDefinitionRepresentationModel> definitions)
      throws LogicalDuplicateInPayloadException {
    Set<String> identifiers = new HashSet<>();
    for (WorkbasketDefinitionRepresentationModel definition : definitions) {
      String identifier = logicalId(workbasketAssembler.toEntityModel(definition.getWorkbasket()));
      if (identifiers.contains(identifier)) {
        throw new LogicalDuplicateInPayloadException(
            logicalId(definition.getWorkbasket().getKey(), definition.getWorkbasket().getDomain()));
      }
      identifiers.add(identifier);
    }
  }

  private String logicalId(WorkbasketSummary workbasket) {
    return logicalId(workbasket.getKey(), workbasket.getDomain());
  }

  private String logicalId(String key, String domain) {
    return key + "|" + domain;
  }
}
