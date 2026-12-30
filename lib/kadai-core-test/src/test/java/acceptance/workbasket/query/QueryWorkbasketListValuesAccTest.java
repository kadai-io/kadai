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

package acceptance.workbasket.query;

import static io.kadai.common.api.BaseQuery.SortDirection.ASCENDING;
import static io.kadai.common.api.BaseQuery.SortDirection.DESCENDING;
import static io.kadai.testapi.DefaultTestEntities.defaultTestWorkbasket;
import static io.kadai.workbasket.api.WorkbasketQueryColumnName.NAME;
import static org.assertj.core.api.Assertions.assertThat;

import io.kadai.testapi.KadaiInject;
import io.kadai.testapi.KadaiIntegrationTest;
import io.kadai.testapi.builder.WorkbasketAccessItemBuilder;
import io.kadai.testapi.security.WithAccessId;
import io.kadai.workbasket.api.WorkbasketCustomField;
import io.kadai.workbasket.api.WorkbasketPermission;
import io.kadai.workbasket.api.WorkbasketQuery;
import io.kadai.workbasket.api.WorkbasketQueryColumnName;
import io.kadai.workbasket.api.WorkbasketService;
import io.kadai.workbasket.api.models.WorkbasketSummary;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@KadaiIntegrationTest
class QueryWorkbasketListValuesAccTest {

  private static final List<String> NAMES = List.of("m", "z", "a", "q", "b");
  private static final String[] SORTED_NAMES = {"a", "b", "m", "q", "z"};
  private static final String[] REVERSED_NAMES = {"z", "q", "m", "b", "a"};

  @KadaiInject WorkbasketService workbasketService;

  String[] ids;

  @WithAccessId(user = "businessadmin")
  @BeforeAll
  void setup() throws Exception {
    List<String> createdIds = new ArrayList<>();
    for (String name : NAMES) {
      String id =
          defaultTestWorkbasket()
              .key("key-" + name)
              .name(name)
              .owner("owner-" + name)
              .customAttribute(WorkbasketCustomField.CUSTOM_1, name)
              .customAttribute(WorkbasketCustomField.CUSTOM_2, name)
              .customAttribute(WorkbasketCustomField.CUSTOM_3, name)
              .customAttribute(WorkbasketCustomField.CUSTOM_4, name)
              .orgLevel1(name)
              .orgLevel2(name)
              .orgLevel3(name)
              .orgLevel4(name)
              .buildAndStore(workbasketService)
              .getId();
      WorkbasketAccessItemBuilder.newWorkbasketAccessItem()
          .workbasketId(id)
          .accessId("user-1-1")
          .permission(WorkbasketPermission.READ)
          .buildAndStore(workbasketService);
      createdIds.add(id);
    }
    ids = createdIds.toArray(String[]::new);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_SortValuesAscending_When_SortDirectionIsNull() {
    List<String> values = query().listValues(NAME, null);

    assertThat(values).containsExactly(SORTED_NAMES);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_SortValuesAscending_When_SortDirectionIsAscending() {
    List<String> values = query().listValues(NAME, ASCENDING);

    assertThat(values).containsExactly(SORTED_NAMES);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_SortValuesDescending_When_SortDirectionIsDescending() {
    List<String> values = query().listValues(NAME, DESCENDING);

    assertThat(values).containsExactly(REVERSED_NAMES);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_IgnoreOrderOfQuery_When_ListingValues() {
    List<String> values = query().orderByKey(ASCENDING).listValues(NAME, DESCENDING);

    assertThat(values).containsExactly(REVERSED_NAMES);
  }

  @ParameterizedTest
  @EnumSource(WorkbasketQueryColumnName.class)
  @WithAccessId(user = "admin")
  void should_ReverseValues_For_EveryColumnName(WorkbasketQueryColumnName columnName) {
    List<String> ascending = query().listValues(columnName, ASCENDING);
    List<String> descending = query().listValues(columnName, DESCENDING);

    Collections.reverse(descending);
    assertThat(descending).containsExactlyElementsOf(ascending);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_ListWorkbaskets_When_ValuesWereListedBefore() {
    WorkbasketQuery query = query();

    query.listValues(WorkbasketQueryColumnName.ID, DESCENDING);

    assertThat(query.list())
        .extracting(WorkbasketSummary::getName)
        .containsExactlyInAnyOrder(SORTED_NAMES);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_KeepOrderOfList_When_ValuesWereListedBefore() {
    WorkbasketQuery query = query().orderByName(ASCENDING);

    query.listValues(NAME, DESCENDING);

    assertThat(query.list()).extracting(WorkbasketSummary::getName).containsExactly(SORTED_NAMES);
  }

  private WorkbasketQuery query() {
    return workbasketService.createWorkbasketQuery().idIn(ids);
  }
}
