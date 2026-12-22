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

package acceptance;

import static io.kadai.testapi.DefaultTestEntities.defaultTestClassification;
import static io.kadai.testapi.DefaultTestEntities.defaultTestWorkbasket;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.kadai.classification.api.ClassificationQueryColumnName;
import io.kadai.classification.api.ClassificationService;
import io.kadai.common.api.BaseQuery.SortDirection;
import io.kadai.task.api.ObjectReferenceQueryColumnName;
import io.kadai.task.api.TaskCommentQueryColumnName;
import io.kadai.task.api.TaskQueryColumnName;
import io.kadai.task.api.TaskService;
import io.kadai.testapi.KadaiInject;
import io.kadai.testapi.KadaiIntegrationTest;
import io.kadai.testapi.builder.UserBuilder;
import io.kadai.testapi.builder.WorkbasketAccessItemBuilder;
import io.kadai.testapi.security.WithAccessId;
import io.kadai.user.api.UserQuery;
import io.kadai.user.api.UserQueryColumnName;
import io.kadai.user.api.UserService;
import io.kadai.user.api.models.UserSummary;
import io.kadai.workbasket.api.AccessItemQueryColumnName;
import io.kadai.workbasket.api.WorkbasketQueryColumnName;
import io.kadai.workbasket.api.WorkbasketService;
import io.kadai.workbasket.api.models.WorkbasketSummary;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Calls {@code listValues} for every constant of every {@code QueryColumnName} enum of the core, so
 * that a constant pointing to a column which does not exist in the database fails the build.
 */
@KadaiIntegrationTest
class QueryColumnNameAccTest {

  @KadaiInject ClassificationService classificationService;
  @KadaiInject TaskService taskService;
  @KadaiInject WorkbasketService workbasketService;
  @KadaiInject UserService userService;

  @ParameterizedTest
  @EnumSource(ClassificationQueryColumnName.class)
  @WithAccessId(user = "admin")
  void should_ListValues_For_EveryClassificationQueryColumnName(
      ClassificationQueryColumnName columnName) {
    assertThatCode(
            () -> classificationService.createClassificationQuery().listValues(columnName, null))
        .doesNotThrowAnyException();
  }

  @ParameterizedTest
  @EnumSource(TaskQueryColumnName.class)
  @WithAccessId(user = "admin")
  void should_ListValues_For_EveryTaskQueryColumnName(TaskQueryColumnName columnName) {
    assertThatCode(() -> taskService.createTaskQuery().listValues(columnName, null))
        .doesNotThrowAnyException();
  }

  @ParameterizedTest
  @EnumSource(TaskCommentQueryColumnName.class)
  @WithAccessId(user = "admin")
  void should_ListValues_For_EveryTaskCommentQueryColumnName(
      TaskCommentQueryColumnName columnName) {
    assertThatCode(() -> taskService.createTaskCommentQuery().listValues(columnName, null))
        .doesNotThrowAnyException();
  }

  @ParameterizedTest
  @EnumSource(ObjectReferenceQueryColumnName.class)
  @WithAccessId(user = "admin")
  void should_ListValues_For_EveryObjectReferenceQueryColumnName(
      ObjectReferenceQueryColumnName columnName) {
    assertThatCode(() ->
            taskService.createTaskQuery().createObjectReferenceQuery().listValues(columnName, null))
        .doesNotThrowAnyException();
  }

  @ParameterizedTest
  @EnumSource(WorkbasketQueryColumnName.class)
  @WithAccessId(user = "admin")
  void should_ListValues_For_EveryWorkbasketQueryColumnName(WorkbasketQueryColumnName columnName) {
    assertThatCode(() -> workbasketService.createWorkbasketQuery().listValues(columnName, null))
        .doesNotThrowAnyException();
  }

  @ParameterizedTest
  @EnumSource(AccessItemQueryColumnName.class)
  @WithAccessId(user = "admin")
  void should_ListValues_For_EveryAccessItemQueryColumnName(AccessItemQueryColumnName columnName) {
    assertThatCode(
            () -> workbasketService.createWorkbasketAccessItemQuery().listValues(columnName, null))
        .doesNotThrowAnyException();
  }

  @ParameterizedTest
  @EnumSource(UserQueryColumnName.class)
  @WithAccessId(user = "admin")
  void should_ListValues_For_EveryUserQueryColumnName(UserQueryColumnName columnName) {
    assertThatCode(() -> userService.createUserQuery().listValues(columnName, null))
        .doesNotThrowAnyException();
  }

  @Test
  @WithAccessId(user = "businessadmin")
  void should_ListServiceLevels_When_ListingValuesOfClassifications() throws Exception {
    String[] ids = {
      storeClassificationWithServiceLevel("P2D"),
      storeClassificationWithServiceLevel("P1D"),
      storeClassificationWithServiceLevel("P2D")
    };

    List<String> ascending =
        classificationService
            .createClassificationQuery()
            .idIn(ids)
            .listValues(ClassificationQueryColumnName.SERVICE_LEVEL, null);
    List<String> descending =
        classificationService
            .createClassificationQuery()
            .idIn(ids)
            .listValues(ClassificationQueryColumnName.SERVICE_LEVEL, SortDirection.DESCENDING);

    assertThat(ascending).containsExactly("P1D", "P2D");
    assertThat(descending).containsExactly("P2D", "P1D");
  }

  @Test
  @WithAccessId(user = "businessadmin")
  void should_ListAccessItemIds_When_QueryIsFilteredById() throws Exception {
    WorkbasketSummary workbasket =
        defaultTestWorkbasket().buildAndStoreAsSummary(workbasketService);
    String id =
        WorkbasketAccessItemBuilder.newWorkbasketAccessItem()
            .workbasketId(workbasket.getId())
            .accessId("user-1-1")
            .buildAndStore(workbasketService)
            .getId();

    List<String> values =
        workbasketService
            .createWorkbasketAccessItemQuery()
            .idIn(id)
            .listValues(AccessItemQueryColumnName.ID, null);

    assertThat(values).containsExactly(id);
  }

  @Test
  @WithAccessId(user = "businessadmin")
  void should_ListGroupsAndPermissions_For_UsersMatchingTheQuery() throws Exception {
    userWithName("matching-1")
        .groups(Set.of("group-b", "group-a"))
        .permissions(Set.of("permission-b"))
        .buildAndStore(userService);
    userWithName("matching-2")
        .groups(Set.of("group-a"))
        .permissions(Set.of("permission-a", "permission-b"))
        .buildAndStore(userService);
    userWithName("other")
        .groups(Set.of("group-c"))
        .permissions(Set.of("permission-c"))
        .buildAndStore(userService);

    List<String> groups =
        userService
            .createUserQuery()
            .idIn("matching-1", "matching-2")
            .listValues(UserQueryColumnName.GROUPS, null);
    List<String> permissions =
        userService
            .createUserQuery()
            .idIn("matching-1", "matching-2")
            .listValues(UserQueryColumnName.PERMISSIONS, SortDirection.DESCENDING);

    assertThat(groups).containsExactly("group-a", "group-b");
    assertThat(permissions).containsExactly("permission-b", "permission-a");
  }

  @Test
  @WithAccessId(user = "businessadmin")
  void should_ListDistinctData_For_UsersMatchingTheQuery() throws Exception {
    userWithName("data-1").data("second").buildAndStore(userService);
    userWithName("data-2").data("first").buildAndStore(userService);
    userWithName("data-3").data("second").buildAndStore(userService);
    userWithName("data-4").buildAndStore(userService);
    String[] ids = {"data-1", "data-2", "data-3", "data-4"};

    List<String> ascending =
        userService.createUserQuery().idIn(ids).listValues(UserQueryColumnName.DATA, null);
    List<String> descending =
        userService
            .createUserQuery()
            .idIn(ids)
            .listValues(UserQueryColumnName.DATA, SortDirection.DESCENDING);

    assertThat(ascending).hasSize(3);
    assertThat(descending).hasSize(3);
    // the position of NULL differs between the databases
    ascending.removeIf(Objects::isNull);
    descending.removeIf(Objects::isNull);
    assertThat(ascending).containsExactly("first", "second");
    assertThat(descending).containsExactly("second", "first");
  }

  @Test
  @WithAccessId(user = "businessadmin")
  @EnabledIfEnvironmentVariable(named = "DB", matches = "POSTGRES|DB2")
  void should_ListNullDataLast_When_DatabaseSortsNullAsLargest() throws Exception {
    userWithName("null-1").data("value").buildAndStore(userService);
    userWithName("null-2").buildAndStore(userService);

    List<String> values =
        userService
            .createUserQuery()
            .idIn("null-1", "null-2")
            .listValues(UserQueryColumnName.DATA, null);

    assertThat(values).containsExactly("value", null);
  }

  @Test
  @WithAccessId(user = "businessadmin")
  void should_ListUsers_When_QueryWasUsedToListValuesBefore() throws Exception {
    userWithName("reused").groups(Set.of("group-r")).buildAndStore(userService);
    UserQuery query = userService.createUserQuery().idIn("reused");

    query.listValues(UserQueryColumnName.GROUPS, null);

    assertThat(query.list()).extracting(UserSummary::getId).containsExactly("reused");
  }

  private String storeClassificationWithServiceLevel(String serviceLevel) throws Exception {
    return defaultTestClassification()
        .serviceLevel(serviceLevel)
        .buildAndStore(classificationService)
        .getId();
  }

  private UserBuilder userWithName(String id) {
    return UserBuilder.newUser().id(id).firstName("Max").lastName("Mustermann");
  }
}
