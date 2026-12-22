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

package acceptance.query;

import static org.assertj.core.api.Assertions.assertThatCode;

import acceptance.AbstractAccTest;
import io.kadai.simplehistory.classification.api.ClassificationHistoryQueryColumnName;
import io.kadai.simplehistory.task.api.TaskHistoryQueryColumnName;
import io.kadai.simplehistory.workbasket.api.WorkbasketHistoryQueryColumnName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Calls {@code listValues} for every constant of every {@code QueryColumnName} enum of the history,
 * so that a constant pointing to a column which does not exist in the database fails the build.
 */
class QueryHistoryColumnNameAccTest extends AbstractAccTest {

  @ParameterizedTest
  @EnumSource(TaskHistoryQueryColumnName.class)
  void should_ListValues_For_EveryTaskHistoryQueryColumnName(
      TaskHistoryQueryColumnName columnName) {
    assertThatCode(() -> taskHistoryService.createTaskHistoryQuery().listValues(columnName, null))
        .doesNotThrowAnyException();
  }

  @ParameterizedTest
  @EnumSource(WorkbasketHistoryQueryColumnName.class)
  void should_ListValues_For_EveryWorkbasketHistoryQueryColumnName(
      WorkbasketHistoryQueryColumnName columnName) {
    assertThatCode(() ->
            workbasketHistoryService.createWorkbasketHistoryQuery().listValues(columnName, null))
        .doesNotThrowAnyException();
  }

  @ParameterizedTest
  @EnumSource(ClassificationHistoryQueryColumnName.class)
  void should_ListValues_For_EveryClassificationHistoryQueryColumnName(
      ClassificationHistoryQueryColumnName columnName) {
    assertThatCode(() ->
            classificationHistoryService
                .createClassificationHistoryQuery()
                .listValues(columnName, null))
        .doesNotThrowAnyException();
  }
}
