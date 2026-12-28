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

package acceptance.validation;

import static io.kadai.testapi.DefaultTestEntities.defaultTestClassification;
import static io.kadai.testapi.DefaultTestEntities.defaultTestObjectReference;
import static io.kadai.testapi.DefaultTestEntities.defaultTestWorkbasket;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.kadai.classification.api.ClassificationService;
import io.kadai.classification.api.models.Classification;
import io.kadai.classification.api.models.ClassificationSummary;
import io.kadai.common.api.KadaiEngine;
import io.kadai.common.api.LengthUnit;
import io.kadai.common.api.exceptions.InvalidArgumentException;
import io.kadai.common.api.exceptions.InvalidFieldLengthException;
import io.kadai.common.internal.configuration.DB;
import io.kadai.spi.task.api.TaskEndstatePreprocessor;
import io.kadai.task.api.TaskCustomField;
import io.kadai.task.api.TaskPatchBuilder;
import io.kadai.task.api.TaskService;
import io.kadai.task.api.TaskState;
import io.kadai.task.api.models.Attachment;
import io.kadai.task.api.models.Task;
import io.kadai.task.api.models.TaskComment;
import io.kadai.testapi.KadaiInject;
import io.kadai.testapi.KadaiIntegrationTest;
import io.kadai.testapi.WithServiceProvider;
import io.kadai.testapi.builder.TaskBuilder;
import io.kadai.testapi.builder.TaskCommentBuilder;
import io.kadai.testapi.builder.UserBuilder;
import io.kadai.testapi.builder.WorkbasketAccessItemBuilder;
import io.kadai.testapi.security.WithAccessId;
import io.kadai.user.api.UserService;
import io.kadai.user.api.models.User;
import io.kadai.workbasket.api.WorkbasketPermission;
import io.kadai.workbasket.api.WorkbasketService;
import io.kadai.workbasket.api.WorkbasketType;
import io.kadai.workbasket.api.models.Workbasket;
import io.kadai.workbasket.api.models.WorkbasketAccessItem;
import io.kadai.workbasket.api.models.WorkbasketSummary;
import java.sql.Connection;
import java.util.List;
import java.util.Set;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;

/**
 * Values that exceed the length of their database column are rejected with an {@linkplain
 * InvalidFieldLengthException} before anything is written, instead of failing in the database.
 */
@KadaiIntegrationTest
class FieldLengthValidationAccTest {

  @KadaiInject KadaiEngine kadaiEngine;
  @KadaiInject TaskService taskService;
  @KadaiInject ClassificationService classificationService;
  @KadaiInject WorkbasketService workbasketService;
  @KadaiInject UserService userService;

  ClassificationSummary classification;
  WorkbasketSummary workbasket;
  WorkbasketSummary destinationWorkbasket;
  DB database;

  @WithAccessId(user = "admin")
  @BeforeAll
  void setup() throws Exception {
    classification = defaultTestClassification().buildAndStoreAsSummary(classificationService);
    workbasket = defaultTestWorkbasket().buildAndStoreAsSummary(workbasketService);
    destinationWorkbasket = defaultTestWorkbasket().buildAndStoreAsSummary(workbasketService);
    try (Connection connection = kadaiEngine.getConfiguration().getDataSource().getConnection()) {
      database = DB.getDB(connection);
    }
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectTask_When_NameExceedsMaxLength() {
    Task task = newTask();
    task.setName("x".repeat(256));

    assertFieldLengthViolation(() -> taskService.createTask(task), "Task", "name", 255);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_CreateTask_When_ValuesHaveMaxLength() throws Exception {
    Task task = newTask();
    task.setName("x".repeat(255));
    task.setNote("x".repeat(4096));
    task.setCustomField(TaskCustomField.CUSTOM_16, "x".repeat(1023));

    Task createdTask = taskService.createTask(task);

    assertThat(taskService.getTask(createdTask.getId()).getName()).isEqualTo("x".repeat(255));
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectTask_When_PrimaryObjectReferenceValueExceedsMaxLength() {
    Task task = newTask();
    task.getPrimaryObjRef().setValue("x".repeat(129));

    assertFieldLengthViolation(
        () -> taskService.createTask(task), "Task", "primaryObjRef.value", 128);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectTask_When_SecondaryObjectReferenceTypeExceedsMaxLength() {
    Task task = newTask();
    task.addSecondaryObjectReference("company", "system", "instance", "x".repeat(33), "value");

    assertFieldLengthViolation(() -> taskService.createTask(task), "ObjectReference", "type", 32);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectTask_When_AttachmentChannelExceedsMaxLength() {
    Task task = newTask();
    Attachment attachment = newAttachment();
    attachment.setChannel("x".repeat(65));
    task.addAttachment(attachment);

    assertFieldLengthViolation(() -> taskService.createTask(task), "Attachment", "channel", 64);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_NotPersistAttachment_When_UpdatedNoteExceedsMaxLength() throws Exception {
    Task task = taskService.getTask(storeTask().getId());
    task.addAttachment(newAttachment());
    task.setNote("x".repeat(4097));

    assertFieldLengthViolation(() -> taskService.updateTask(task), "Task", "note", 4096);
    assertThat(taskService.getTask(task.getId()).getAttachments()).isEmpty();
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectBulkUpdate_When_CustomFieldExceedsMaxLength() throws Exception {
    Task task = storeTask();

    assertFieldLengthViolation(
        () ->
            taskService.bulkUpdateTasks(
                List.of(task.getId()), new TaskPatchBuilder().custom7("x".repeat(1024)).build()),
        "Task",
        "custom7",
        1023);
    assertThat(taskService.getTask(task.getId()).getCustomField(TaskCustomField.CUSTOM_7)).isNull();
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectOwner_When_SettingOwnerThatExceedsMaxLength() throws Exception {
    Task task = storeTask();

    assertFieldLengthViolation(
        () -> taskService.setOwnerOfTasks("x".repeat(33), List.of(task.getId())),
        "Task",
        "owner",
        32);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectOwner_When_TransferringWithOwnerThatExceedsMaxLength() throws Exception {
    Task task = storeTask();

    assertFieldLengthViolation(
        () ->
            taskService.transferWithOwner(
                task.getId(), destinationWorkbasket.getId(), "x".repeat(33)),
        "Task",
        "owner",
        32);
    assertThat(taskService.getTask(task.getId()).getWorkbasketSummary().getId())
        .isEqualTo(workbasket.getId());
  }

  @WithAccessId(user = "admin")
  @Test
  void should_MeasureLengthLikeTheDatabase_When_ValueContainsMultiByteCharacters()
      throws Exception {
    Task task = newTask();
    // 255 characters, but 510 bytes in UTF-8
    task.setName("ü".repeat(255));

    if (database == DB.DB2) {
      // Db2 VARCHAR(n) holds n bytes, see FieldLengthValidator
      assertThatThrownBy(() -> taskService.createTask(task))
          .isInstanceOfSatisfying(
              InvalidFieldLengthException.class,
              e -> assertThat(e.getLengthUnit()).isEqualTo(LengthUnit.UTF8_BYTES));
      // 128 characters and exactly 255 bytes fit
      Task fittingTask = newTask();
      fittingTask.setName("ü".repeat(127) + "x");
      Task createdTask = taskService.createTask(fittingTask);
      assertThat(taskService.getTask(createdTask.getId()).getName())
          .isEqualTo("ü".repeat(127) + "x");
    } else {
      Task createdTask = taskService.createTask(task);

      assertThat(taskService.getTask(createdTask.getId()).getName()).isEqualTo("ü".repeat(255));
    }
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectTaskComment_When_TextFieldExceedsMaxLength() throws Exception {
    TaskComment taskComment = taskService.newTaskComment(storeTask().getId());
    taskComment.setTextField("x".repeat(1025));

    assertFieldLengthViolation(
        () -> taskService.createTaskComment(taskComment), "TaskComment", "textField", 1024);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectTaskCommentUpdate_When_TextFieldExceedsMaxLength() throws Exception {
    TaskComment taskComment =
        TaskCommentBuilder.newTaskComment()
            .taskId(storeTask().getId())
            .textField("text")
            .buildAndStore(taskService);
    taskComment.setTextField("x".repeat(1025));

    assertFieldLengthViolation(
        () -> taskService.updateTaskComment(taskComment), "TaskComment", "textField", 1024);
    assertThat(taskService.getTaskComment(taskComment.getId()).getTextField()).isEqualTo("text");
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectClassification_When_NameExceedsMaxLength() {
    Classification newClassification =
        classificationService.newClassification("TOO_LONG_NAME", "DOMAIN_A", "TASK");
    newClassification.setName("x".repeat(256));

    assertFieldLengthViolation(
        () -> classificationService.createClassification(newClassification),
        "Classification",
        "name",
        255);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectClassificationUpdate_When_ApplicationEntryPointExceedsMaxLength()
      throws Exception {
    Classification existingClassification =
        classificationService.getClassification(classification.getId());
    existingClassification.setApplicationEntryPoint("x".repeat(512));

    assertFieldLengthViolation(
        () -> classificationService.updateClassification(existingClassification),
        "Classification",
        "applicationEntryPoint",
        511);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectWorkbasket_When_NameExceedsMaxLength() {
    Workbasket newWorkbasket = workbasketService.newWorkbasket("TOO_LONG_NAME", "DOMAIN_A");
    newWorkbasket.setType(WorkbasketType.PERSONAL);
    newWorkbasket.setName("x".repeat(256));

    assertFieldLengthViolation(
        () -> workbasketService.createWorkbasket(newWorkbasket), "Workbasket", "name", 255);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectWorkbasketUpdate_When_DescriptionExceedsMaxLength() throws Exception {
    Workbasket existingWorkbasket = workbasketService.getWorkbasket(workbasket.getId());
    existingWorkbasket.setDescription("x".repeat(256));

    assertFieldLengthViolation(
        () -> workbasketService.updateWorkbasket(existingWorkbasket),
        "Workbasket",
        "description",
        255);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectWorkbasketAccessItem_When_AccessNameExceedsMaxLength() {
    WorkbasketAccessItem accessItem =
        workbasketService.newWorkbasketAccessItem(workbasket.getId(), "user-1-1");
    accessItem.setAccessName("x".repeat(256));

    assertFieldLengthViolation(
        () -> workbasketService.createWorkbasketAccessItem(accessItem),
        "WorkbasketAccessItem",
        "accessName",
        255);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_KeepExistingAccessItems_When_ReplacementContainsTooLongAccessName() throws Exception {
    WorkbasketSummary otherWorkbasket =
        defaultTestWorkbasket().buildAndStoreAsSummary(workbasketService);
    WorkbasketAccessItem existingItem =
        WorkbasketAccessItemBuilder.newWorkbasketAccessItem()
            .workbasketId(otherWorkbasket.getId())
            .accessId("user-1-1")
            .permission(WorkbasketPermission.READ)
            .buildAndStore(workbasketService);
    WorkbasketAccessItem tooLongItem =
        workbasketService.newWorkbasketAccessItem(otherWorkbasket.getId(), "user-1-2");
    tooLongItem.setAccessName("x".repeat(256));

    assertFieldLengthViolation(
        () ->
            workbasketService.setWorkbasketAccessItems(
                otherWorkbasket.getId(), List.of(existingItem, tooLongItem)),
        "WorkbasketAccessItem",
        "accessName",
        255);
    assertThat(workbasketService.getWorkbasketAccessItems(otherWorkbasket.getId()))
        .extracting(WorkbasketAccessItem::getAccessId)
        .containsExactly("user-1-1");
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectUser_When_EmailExceedsMaxLength() {
    User user = userService.newUser();
    user.setId("too-long-email");
    user.setFirstName("first");
    user.setLastName("last");
    user.setEmail("x".repeat(65));

    assertFieldLengthViolation(() -> userService.createUser(user), "User", "email", 64);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectUser_When_IdExceedsMaxLength() {
    User user = userService.newUser();
    user.setId("x".repeat(33));
    user.setFirstName("first");
    user.setLastName("last");

    assertFieldLengthViolation(() -> userService.createUser(user), "User", "id", 32);
  }

  @WithAccessId(user = "admin")
  @Test
  void should_RejectUserUpdate_When_GroupExceedsMaxLength() throws Exception {
    User user =
        UserBuilder.newUser()
            .id("too-long-group")
            .firstName("first")
            .lastName("last")
            .buildAndStore(userService);
    user.setGroups(Set.of("x".repeat(257)));

    assertFieldLengthViolation(() -> userService.updateUser(user), "User", "groups", 256);
    assertThat(userService.getUser("too-long-group").getGroups()).isEmpty();
  }

  @Nested
  @TestInstance(Lifecycle.PER_CLASS)
  @WithServiceProvider(
      serviceProviderInterface = TaskEndstatePreprocessor.class,
      serviceProviders = SetTooLongNote.class)
  class EndstatePreprocessorSetsTooLongNote {

    @KadaiInject TaskService taskServiceWithPreprocessor;

    @WithAccessId(user = "admin")
    @Test
    void should_NotCancelTask_When_PreprocessorSetsTooLongNote() throws Exception {
      Task task = storeTask();

      assertFieldLengthViolation(
          () -> taskServiceWithPreprocessor.cancelTask(task.getId()), "Task", "note", 4096);
      assertThat(taskServiceWithPreprocessor.getTask(task.getId()).getState())
          .isEqualTo(TaskState.READY);
    }
  }

  static class SetTooLongNote implements TaskEndstatePreprocessor {
    @Override
    public Task processTaskBeforeEndstate(Task task) {
      task.setNote("x".repeat(4097));
      return task;
    }
  }

  private void assertFieldLengthViolation(
      ThrowingCallable call, String entity, String field, int maxLength) {
    assertThatThrownBy(call)
        .isInstanceOf(InvalidArgumentException.class)
        .isInstanceOfSatisfying(
            InvalidFieldLengthException.class,
            e -> {
              assertThat(e.getEntity()).isEqualTo(entity);
              assertThat(e.getField()).isEqualTo(field);
              assertThat(e.getMaxLength()).isEqualTo(maxLength);
              assertThat(e.getErrorCode().getKey()).isEqualTo(InvalidArgumentException.ERROR_KEY);
              assertThat(e.getErrorCode().getMessageVariables())
                  .containsEntry("entity", entity)
                  .containsEntry("field", field)
                  .containsEntry("maxLength", maxLength);
            });
  }

  private Task newTask() {
    Task task = taskService.newTask(workbasket.getId());
    task.setClassificationKey(classification.getKey());
    task.setPrimaryObjRef(defaultTestObjectReference().build());
    return task;
  }

  private Attachment newAttachment() {
    Attachment attachment = taskService.newAttachment();
    attachment.setClassificationSummary(classification);
    attachment.setObjectReference(defaultTestObjectReference().build());
    return attachment;
  }

  private Task storeTask() throws Exception {
    return TaskBuilder.newTask()
        .classificationSummary(classification)
        .workbasketSummary(workbasket)
        .primaryObjRef(defaultTestObjectReference().build())
        .buildAndStore(taskService);
  }
}
