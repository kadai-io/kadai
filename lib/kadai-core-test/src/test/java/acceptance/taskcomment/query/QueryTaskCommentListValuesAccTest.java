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

package acceptance.taskcomment.query;

import static io.kadai.common.api.BaseQuery.SortDirection.ASCENDING;
import static io.kadai.common.api.BaseQuery.SortDirection.DESCENDING;
import static io.kadai.task.api.TaskCommentQueryColumnName.TEXT_FIELD;
import static org.assertj.core.api.Assertions.assertThat;

import io.kadai.KadaiConfiguration;
import io.kadai.classification.api.ClassificationService;
import io.kadai.classification.api.models.Classification;
import io.kadai.task.api.TaskCommentQuery;
import io.kadai.task.api.TaskCommentQueryColumnName;
import io.kadai.task.api.TaskService;
import io.kadai.task.api.models.Task;
import io.kadai.task.api.models.TaskComment;
import io.kadai.testapi.DefaultTestEntities;
import io.kadai.testapi.KadaiConfigurationModifier;
import io.kadai.testapi.KadaiInject;
import io.kadai.testapi.KadaiIntegrationTest;
import io.kadai.testapi.builder.TaskBuilder;
import io.kadai.testapi.builder.TaskCommentBuilder;
import io.kadai.testapi.builder.UserBuilder;
import io.kadai.testapi.builder.WorkbasketAccessItemBuilder;
import io.kadai.testapi.security.WithAccessId;
import io.kadai.user.api.UserService;
import io.kadai.workbasket.api.WorkbasketPermission;
import io.kadai.workbasket.api.WorkbasketService;
import io.kadai.workbasket.api.models.Workbasket;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@KadaiIntegrationTest
class QueryTaskCommentListValuesAccTest implements KadaiConfigurationModifier {

  private static final List<String> TEXTS = List.of("m", "z", "a", "q", "b");
  private static final String[] SORTED_TEXTS = {"a", "b", "m", "q", "z"};
  private static final String[] REVERSED_TEXTS = {"z", "q", "m", "b", "a"};

  @KadaiInject TaskService taskService;
  @KadaiInject ClassificationService classificationService;
  @KadaiInject WorkbasketService workbasketService;
  @KadaiInject UserService userService;

  Task task;

  @Override
  public KadaiConfiguration.Builder modify(KadaiConfiguration.Builder builder) {
    return builder.addAdditionalUserInfo(false);
  }

  @WithAccessId(user = "businessadmin")
  @BeforeAll
  void setup() throws Exception {
    UserBuilder.newUser()
        .id("user-1-1")
        .firstName("Max")
        .lastName("Mustermann")
        .fullName("Mustermann, Max")
        .buildAndStore(userService);
    UserBuilder.newUser()
        .id("user-1-2")
        .firstName("Erika")
        .lastName("Beispiel")
        .fullName("Beispiel, Erika")
        .buildAndStore(userService);

    Classification classification =
        DefaultTestEntities.defaultTestClassification().buildAndStore(classificationService);
    Workbasket workbasket =
        DefaultTestEntities.defaultTestWorkbasket().buildAndStore(workbasketService);
    for (String accessId : List.of("user-1-1", "user-1-2")) {
      WorkbasketAccessItemBuilder.newWorkbasketAccessItem()
          .workbasketId(workbasket.getId())
          .accessId(accessId)
          .permission(WorkbasketPermission.OPEN)
          .permission(WorkbasketPermission.READ)
          .permission(WorkbasketPermission.READTASKS)
          .permission(WorkbasketPermission.APPEND)
          .buildAndStore(workbasketService);
    }

    task =
        TaskBuilder.newTask()
            .classificationSummary(classification.asSummary())
            .workbasketSummary(workbasket.asSummary())
            .primaryObjRef(DefaultTestEntities.defaultTestObjectReference().build())
            .buildAndStore(taskService, "user-1-1");

    Instant base = Instant.parse("2026-01-01T00:00:00Z");
    for (int i = 0; i < TEXTS.size(); i++) {
      Instant timestamp = base.plus(TEXTS.get(i).charAt(0), ChronoUnit.HOURS);
      TaskCommentBuilder.newTaskComment()
          .taskId(task.getId())
          .textField(TEXTS.get(i))
          .created(timestamp)
          .modified(timestamp)
          .buildAndStore(taskService, i % 2 == 0 ? "user-1-1" : "user-1-2");
    }
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_SortValuesAscending_When_SortDirectionIsNull() {
    List<String> values = query().listValues(TEXT_FIELD, null);

    assertThat(values).containsExactly(SORTED_TEXTS);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_SortValuesAscending_When_SortDirectionIsAscending() {
    List<String> values = query().listValues(TEXT_FIELD, ASCENDING);

    assertThat(values).containsExactly(SORTED_TEXTS);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_SortValuesDescending_When_SortDirectionIsDescending() {
    List<String> values = query().listValues(TEXT_FIELD, DESCENDING);

    assertThat(values).containsExactly(REVERSED_TEXTS);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_IgnoreOrderOfQuery_When_ListingValues() {
    List<String> values = query().orderByCreated(ASCENDING).listValues(TEXT_FIELD, DESCENDING);

    assertThat(values).containsExactly(REVERSED_TEXTS);
  }

  @ParameterizedTest
  @EnumSource(TaskCommentQueryColumnName.class)
  @WithAccessId(user = "admin")
  void should_ReverseValues_For_EveryColumnName(TaskCommentQueryColumnName columnName) {
    List<String> ascending = query().listValues(columnName, ASCENDING);
    List<String> descending = query().listValues(columnName, DESCENDING);

    Collections.reverse(descending);
    assertThat(descending).containsExactlyElementsOf(ascending);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_ListTaskComments_When_ValuesWereListedBefore() {
    TaskCommentQuery query = query();

    query.listValues(TaskCommentQueryColumnName.ID, DESCENDING);

    assertThat(query.list())
        .extracting(TaskComment::getTextField)
        .containsExactlyInAnyOrder(SORTED_TEXTS);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_KeepOrderOfList_When_ValuesWereListedBefore() {
    TaskCommentQuery query = query().orderByCreated(ASCENDING);

    query.listValues(TEXT_FIELD, DESCENDING);

    assertThat(query.list()).extracting(TaskComment::getTextField).containsExactly(SORTED_TEXTS);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_NotAddCreatorFullName_When_FullNamesWereListedBefore() {
    TaskCommentQuery query = query();

    query.listValues(TaskCommentQueryColumnName.CREATOR_FULL_NAME, null);

    assertThat(query.list()).extracting(TaskComment::getCreatorFullName).containsOnlyNulls();
  }

  private TaskCommentQuery query() {
    return taskService.createTaskCommentQuery().taskIdIn(task.getId());
  }
}
