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

package io.kadai.common.internal;

import static org.assertj.core.api.Assertions.assertThat;

import io.kadai.classification.internal.ClassificationFieldLimit;
import io.kadai.common.internal.configuration.DB;
import io.kadai.task.internal.AttachmentFieldLimit;
import io.kadai.task.internal.ObjectReferenceFieldLimit;
import io.kadai.task.internal.TaskCommentFieldLimit;
import io.kadai.task.internal.TaskFieldLimit;
import io.kadai.user.internal.UserAccessIdFieldLimit;
import io.kadai.user.internal.UserFieldLimit;
import io.kadai.workbasket.internal.WorkbasketAccessItemFieldLimit;
import io.kadai.workbasket.internal.WorkbasketFieldLimit;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Ensures that the declared {@linkplain FieldLimit field limits} match the database schemas of all
 * supported databases, and that no client writable string column lacks a limit.
 */
class FieldLimitsMatchDatabaseSchemaTest {

  private static final List<FieldLimit<?>> ALL_LIMITS =
      Stream.<FieldLimit<?>[]>of(
              TaskFieldLimit.values(),
              ObjectReferenceFieldLimit.values(),
              AttachmentFieldLimit.values(),
              TaskCommentFieldLimit.values(),
              ClassificationFieldLimit.values(),
              WorkbasketFieldLimit.values(),
              WorkbasketAccessItemFieldLimit.values(),
              UserFieldLimit.values(),
              UserAccessIdFieldLimit.values())
          .<FieldLimit<?>>flatMap(Arrays::stream)
          .toList();

  /** The tables whose client writable string columns must all be limited. */
  private static final Set<String> VALIDATED_TABLES =
      Set.of(
          "TASK",
          "OBJECT_REFERENCE",
          "ATTACHMENT",
          "TASK_COMMENT",
          "CLASSIFICATION",
          "WORKBASKET",
          "WORKBASKET_ACCESS_LIST",
          "USER_INFO",
          "GROUP_INFO",
          "PERMISSION_INFO");

  /**
   * String columns of the validated tables that need no limit, because KADAI sets them itself or
   * copies them from an entity that has already been validated or looked up.
   */
  private static final Set<String> COLUMNS_WITHOUT_LIMIT =
      Set.of(
          "TASK.ID",
          "TASK.STATE",
          "TASK.CALLBACK_STATE",
          "TASK.CREATOR",
          "TASK.DOMAIN",
          "TASK.CLASSIFICATION_ID",
          "TASK.CLASSIFICATION_KEY",
          "TASK.CLASSIFICATION_CATEGORY",
          "TASK.WORKBASKET_ID",
          "TASK.WORKBASKET_KEY",
          "OBJECT_REFERENCE.TASK_ID",
          "ATTACHMENT.TASK_ID",
          "ATTACHMENT.CLASSIFICATION_ID",
          "ATTACHMENT.CLASSIFICATION_KEY",
          "TASK_COMMENT.ID",
          "TASK_COMMENT.TASK_ID",
          "TASK_COMMENT.CREATOR",
          "CLASSIFICATION.ID",
          "WORKBASKET.TYPE",
          "WORKBASKET_ACCESS_LIST.ID",
          "WORKBASKET_ACCESS_LIST.WORKBASKET_ID",
          "GROUP_INFO.USER_ID",
          "PERMISSION_INFO.USER_ID");

  private static final Pattern CREATE_TABLE =
      Pattern.compile("CREATE TABLE\\s+(\\w+)\\s*\\((.*?)\\);", Pattern.DOTALL);
  private static final Pattern STRING_COLUMN =
      Pattern.compile(
          "^\\s*(\\w+)\\s+(?:VARCHAR_IGNORECASE|CHARACTER VARYING|VARCHAR)\\s*\\(\\s*(\\d+)\\s*\\)",
          Pattern.MULTILINE);

  @ParameterizedTest
  @EnumSource(DB.class)
  void should_MatchColumnLength_For_EveryFieldLimit(DB db) throws Exception {
    Map<String, Integer> columnLengths = readStringColumnLengths(db);

    SoftAssertions softly = new SoftAssertions();
    for (FieldLimit<?> limit : ALL_LIMITS) {
      softly
          .assertThat(columnLengths)
          .as("length of %s in the %s schema", columnOf(limit), db)
          .containsEntry(columnOf(limit), limit.maxLength());
    }
    softly.assertAll();
  }

  @ParameterizedTest
  @EnumSource(DB.class)
  void should_LimitEveryClientWritableStringColumn_For_ValidatedTables(DB db) throws Exception {
    Set<String> limitedColumns =
        ALL_LIMITS.stream()
            .map(FieldLimitsMatchDatabaseSchemaTest::columnOf)
            .collect(Collectors.toSet());

    Set<String> unlimitedColumns =
        readStringColumnLengths(db).keySet().stream()
            .filter(column -> VALIDATED_TABLES.contains(column.substring(0, column.indexOf('.'))))
            .filter(column -> !limitedColumns.contains(column))
            .collect(Collectors.toSet());

    assertThat(unlimitedColumns).containsExactlyInAnyOrderElementsOf(COLUMNS_WITHOUT_LIMIT);
  }

  /** Clients see these names in errors, so renaming a constant must not change them by accident. */
  @Test
  void should_NameFieldsLikeTheApi_For_EveryFieldLimit() {
    assertThat(ALL_LIMITS)
        .extracting(limit -> limit.entity() + "." + limit.field())
        .containsExactlyInAnyOrder(
            "Task.businessProcessId",
            "Task.custom1",
            "Task.custom2",
            "Task.custom3",
            "Task.custom4",
            "Task.custom5",
            "Task.custom6",
            "Task.custom7",
            "Task.custom8",
            "Task.custom9",
            "Task.custom10",
            "Task.custom11",
            "Task.custom12",
            "Task.custom13",
            "Task.custom14",
            "Task.custom15",
            "Task.custom16",
            "Task.description",
            "Task.externalId",
            "Task.name",
            "Task.note",
            "Task.owner",
            "Task.parentBusinessProcessId",
            "Task.primaryObjRef.company",
            "Task.primaryObjRef.system",
            "Task.primaryObjRef.systemInstance",
            "Task.primaryObjRef.type",
            "Task.primaryObjRef.value",
            "ObjectReference.company",
            "ObjectReference.id",
            "ObjectReference.system",
            "ObjectReference.systemInstance",
            "ObjectReference.type",
            "ObjectReference.value",
            "Attachment.channel",
            "Attachment.id",
            "Attachment.objectReference.company",
            "Attachment.objectReference.system",
            "Attachment.objectReference.systemInstance",
            "Attachment.objectReference.type",
            "Attachment.objectReference.value",
            "TaskComment.textField",
            "Classification.applicationEntryPoint",
            "Classification.category",
            "Classification.custom1",
            "Classification.custom2",
            "Classification.custom3",
            "Classification.custom4",
            "Classification.custom5",
            "Classification.custom6",
            "Classification.custom7",
            "Classification.custom8",
            "Classification.description",
            "Classification.domain",
            "Classification.key",
            "Classification.name",
            "Classification.parentId",
            "Classification.parentKey",
            "Classification.serviceLevel",
            "Classification.type",
            "Workbasket.custom1",
            "Workbasket.custom2",
            "Workbasket.custom3",
            "Workbasket.custom4",
            "Workbasket.custom5",
            "Workbasket.custom6",
            "Workbasket.custom7",
            "Workbasket.custom8",
            "Workbasket.description",
            "Workbasket.domain",
            "Workbasket.id",
            "Workbasket.key",
            "Workbasket.name",
            "Workbasket.orgLevel1",
            "Workbasket.orgLevel2",
            "Workbasket.orgLevel3",
            "Workbasket.orgLevel4",
            "Workbasket.owner",
            "WorkbasketAccessItem.accessId",
            "WorkbasketAccessItem.accessName",
            "User.email",
            "User.firstName",
            "User.fullName",
            "User.groups",
            "User.id",
            "User.lastName",
            "User.longName",
            "User.mobilePhone",
            "User.orgLevel1",
            "User.orgLevel2",
            "User.orgLevel3",
            "User.orgLevel4",
            "User.permissions",
            "User.phone");
  }

  private static String columnOf(FieldLimit<?> limit) {
    return limit.table() + "." + limit.name();
  }

  private static Map<String, Integer> readStringColumnLengths(DB db) throws IOException {
    String schema;
    try (InputStream stream = DB.class.getResourceAsStream(db.schemaScript)) {
      assertThat(stream).as("schema script %s", db.schemaScript).isNotNull();
      schema = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
    }
    Map<String, Integer> columnLengths = new HashMap<>();
    Matcher table = CREATE_TABLE.matcher(schema);
    while (table.find()) {
      String tableName = table.group(1).toUpperCase(Locale.ROOT);
      Matcher column = STRING_COLUMN.matcher(table.group(2));
      while (column.find()) {
        columnLengths.put(
            tableName + "." + column.group(1).toUpperCase(Locale.ROOT),
            Integer.parseInt(column.group(2)));
      }
    }
    assertThat(columnLengths.keySet())
        .as("parsed tables of the %s schema", db)
        .extracting(column -> column.substring(0, column.indexOf('.')))
        .containsAll(VALIDATED_TABLES);
    return columnLengths;
  }
}
