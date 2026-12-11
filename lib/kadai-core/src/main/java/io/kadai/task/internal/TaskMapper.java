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

import io.kadai.common.internal.persistence.InstantTypeHandler;
import io.kadai.common.internal.persistence.MapTypeHandler;
import io.kadai.common.internal.util.Pair;
import io.kadai.task.api.CallbackState;
import io.kadai.task.api.models.TaskSummary;
import io.kadai.task.internal.models.MinimalTaskSummary;
import io.kadai.task.internal.models.TaskImpl;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** This class is the mybatis mapping of task. */
@SuppressWarnings("checkstyle:LineLength")
public interface TaskMapper {

  @Select(
      "<script>SELECT ID, EXTERNAL_ID, CREATED, CLAIMED, COMPLETED, MODIFIED, PLANNED, RECEIVED, DUE, NAME, CREATOR, DESCRIPTION, NOTE, PRIORITY, MANUAL_PRIORITY, STATE, CLASSIFICATION_CATEGORY, CLASSIFICATION_KEY, CLASSIFICATION_ID, WORKBASKET_ID, WORKBASKET_KEY, DOMAIN, BUSINESS_PROCESS_ID, PARENT_BUSINESS_PROCESS_ID, OWNER, POR_COMPANY, POR_SYSTEM, POR_INSTANCE, POR_TYPE, POR_VALUE, IS_READ, IS_TRANSFERRED, IS_REOPENED, CALLBACK_INFO, CALLBACK_STATE, CUSTOM_ATTRIBUTES, "
          + "CUSTOM_1, CUSTOM_2, CUSTOM_3, CUSTOM_4, CUSTOM_5, CUSTOM_6, CUSTOM_7, CUSTOM_8, CUSTOM_9, CUSTOM_10, CUSTOM_11, CUSTOM_12, CUSTOM_13, CUSTOM_14, CUSTOM_15, CUSTOM_16, "
          + "CUSTOM_INT_1, CUSTOM_INT_2, CUSTOM_INT_3, CUSTOM_INT_4, CUSTOM_INT_5, CUSTOM_INT_6, CUSTOM_INT_7, CUSTOM_INT_8, NUMBER_OF_COMMENTS "
          + "FROM TASK "
          + "WHERE ID = #{id} "
          + "</script>")
  @Result(property = "id", column = "ID")
  @Result(property = "externalId", column = "EXTERNAL_ID")
  @Result(property = "created", column = "CREATED")
  @Result(property = "claimed", column = "CLAIMED")
  @Result(property = "completed", column = "COMPLETED")
  @Result(property = "modified", column = "MODIFIED")
  @Result(property = "planned", column = "PLANNED")
  @Result(property = "received", column = "RECEIVED")
  @Result(property = "due", column = "DUE")
  @Result(property = "name", column = "NAME")
  @Result(property = "creator", column = "CREATOR")
  @Result(property = "description", column = "DESCRIPTION")
  @Result(property = "note", column = "NOTE")
  @Result(property = "priority", column = "PRIORITY")
  @Result(property = "manualPriority", column = "MANUAL_PRIORITY")
  @Result(property = "state", column = "STATE")
  @Result(property = "workbasketSummaryImpl.id", column = "WORKBASKET_ID")
  @Result(property = "workbasketSummaryImpl.key", column = "WORKBASKET_KEY")
  @Result(property = "classificationSummaryImpl.category", column = "CLASSIFICATION_CATEGORY")
  @Result(property = "classificationSummaryImpl.id", column = "CLASSIFICATION_ID")
  @Result(property = "classificationSummaryImpl.key", column = "CLASSIFICATION_KEY")
  @Result(property = "domain", column = "DOMAIN")
  @Result(property = "businessProcessId", column = "BUSINESS_PROCESS_ID")
  @Result(property = "parentBusinessProcessId", column = "PARENT_BUSINESS_PROCESS_ID")
  @Result(property = "owner", column = "OWNER")
  @Result(property = "primaryObjRefImpl.company", column = "POR_COMPANY")
  @Result(property = "primaryObjRefImpl.system", column = "POR_SYSTEM")
  @Result(property = "primaryObjRefImpl.systemInstance", column = "POR_INSTANCE")
  @Result(property = "primaryObjRefImpl.type", column = "POR_TYPE")
  @Result(property = "primaryObjRefImpl.value", column = "POR_VALUE")
  @Result(property = "isRead", column = "IS_READ")
  @Result(property = "isTransferred", column = "IS_TRANSFERRED")
  @Result(property = "isReopened", column = "IS_REOPENED")
  @Result(
      property = "callbackInfo",
      column = "CALLBACK_INFO",
      javaType = Map.class,
      typeHandler = MapTypeHandler.class)
  @Result(property = "callbackState", column = "CALLBACK_STATE")
  @Result(
      property = "customAttributes",
      column = "CUSTOM_ATTRIBUTES",
      javaType = Map.class,
      typeHandler = MapTypeHandler.class)
  @Result(property = "custom1", column = "CUSTOM_1")
  @Result(property = "custom2", column = "CUSTOM_2")
  @Result(property = "custom3", column = "CUSTOM_3")
  @Result(property = "custom4", column = "CUSTOM_4")
  @Result(property = "custom5", column = "CUSTOM_5")
  @Result(property = "custom6", column = "CUSTOM_6")
  @Result(property = "custom7", column = "CUSTOM_7")
  @Result(property = "custom8", column = "CUSTOM_8")
  @Result(property = "custom9", column = "CUSTOM_9")
  @Result(property = "custom10", column = "CUSTOM_10")
  @Result(property = "custom11", column = "CUSTOM_11")
  @Result(property = "custom12", column = "CUSTOM_12")
  @Result(property = "custom13", column = "CUSTOM_13")
  @Result(property = "custom14", column = "CUSTOM_14")
  @Result(property = "custom15", column = "CUSTOM_15")
  @Result(property = "custom16", column = "CUSTOM_16")
  @Result(property = "customInt1", column = "CUSTOM_INT_1")
  @Result(property = "customInt2", column = "CUSTOM_INT_2")
  @Result(property = "customInt3", column = "CUSTOM_INT_3")
  @Result(property = "customInt4", column = "CUSTOM_INT_4")
  @Result(property = "customInt5", column = "CUSTOM_INT_5")
  @Result(property = "customInt6", column = "CUSTOM_INT_6")
  @Result(property = "customInt7", column = "CUSTOM_INT_7")
  @Result(property = "customInt8", column = "CUSTOM_INT_8")
  @Result(property = "numberOfComments", column = "NUMBER_OF_COMMENTS")
  TaskImpl findById(@Param("id") String id);

  @Insert(
      "INSERT INTO TASK(ID, EXTERNAL_ID, CREATED, CLAIMED, COMPLETED, MODIFIED, PLANNED, RECEIVED, DUE, NAME, CREATOR, DESCRIPTION, NOTE, PRIORITY, MANUAL_PRIORITY, STATE, CLASSIFICATION_CATEGORY, CLASSIFICATION_KEY, CLASSIFICATION_ID, WORKBASKET_ID, WORKBASKET_KEY, DOMAIN, BUSINESS_PROCESS_ID, PARENT_BUSINESS_PROCESS_ID, OWNER, POR_COMPANY, "
          + "POR_SYSTEM, POR_INSTANCE, POR_TYPE, POR_VALUE, IS_READ, IS_TRANSFERRED, IS_REOPENED, CALLBACK_INFO, CALLBACK_STATE, CUSTOM_ATTRIBUTES, CUSTOM_1, CUSTOM_2, CUSTOM_3, CUSTOM_4, CUSTOM_5, CUSTOM_6, CUSTOM_7, CUSTOM_8, "
          + "CUSTOM_9, CUSTOM_10, CUSTOM_11,  CUSTOM_12,  CUSTOM_13,  CUSTOM_14,  CUSTOM_15,  CUSTOM_16, CUSTOM_INT_1, CUSTOM_INT_2, CUSTOM_INT_3, CUSTOM_INT_4, CUSTOM_INT_5, CUSTOM_INT_6, CUSTOM_INT_7, CUSTOM_INT_8, NUMBER_OF_COMMENTS) "
          + "VALUES(#{id},#{externalId}, #{created}, #{claimed}, #{completed}, #{modified}, #{planned}, #{received}, #{due}, #{name}, #{creator}, #{description}, #{note}, #{priority}, #{manualPriority}, #{state}, #{classificationSummary.category}, "
          + "#{classificationSummary.key}, #{classificationSummary.id}, #{workbasketSummary.id}, #{workbasketSummary.key}, #{workbasketSummary.domain}, #{businessProcessId}, "
          + "#{parentBusinessProcessId}, #{owner}, #{primaryObjRef.company}, #{primaryObjRef.system}, #{primaryObjRef.systemInstance}, #{primaryObjRef.type}, #{primaryObjRef.value}, "
          + "#{isRead}, #{isTransferred}, #{isReopened}, #{callbackInfo,jdbcType=CLOB,javaType=java.util.Map,typeHandler=io.kadai.common.internal.persistence.MapTypeHandler}, #{callbackState}, "
          + "#{customAttributes,jdbcType=CLOB,javaType=java.util.Map,typeHandler=io.kadai.common.internal.persistence.MapTypeHandler}, "
          + "#{custom1}, #{custom2}, #{custom3}, #{custom4}, #{custom5}, #{custom6}, #{custom7}, #{custom8}, #{custom9}, #{custom10}, "
          + "#{custom11}, #{custom12}, #{custom13}, #{custom14}, #{custom15},  #{custom16}, #{customInt1}, #{customInt2}, #{customInt3}, #{customInt4}, #{customInt5}, #{customInt6}, #{customInt7}, #{customInt8}, #{numberOfComments})")
  @Options(keyProperty = "id", keyColumn = "ID")
  void insert(TaskImpl task);

  /**
   * The condition which a Task row must fulfill to be updated by a guarded update: it must still
   * have the {@code MODIFIED} timestamp which was read before, see {@link
   * ExpectedTaskModification}. Must be used inside a script with the {@link
   * ExpectedTaskModification} bound to "expected".
   *
   * <p>One would normally compare with {@code MODIFIED = ?}. A range is needed instead, because
   * Tasks hold their timestamps truncated to milliseconds while the database may store {@code
   * MODIFIED} with a higher precision. See {@link TaskModifiedTimestamps}.
   */
  String EXPECTED_MODIFIED_CONDITION =
      "ID = #{expected.taskId} AND "
          + "<choose><when test='expected.modifiedFrom == null'>MODIFIED IS NULL</when>"
          + "<otherwise>MODIFIED &gt;= #{expected.modifiedFrom} "
          + "AND MODIFIED &lt; #{expected.modifiedUntil}</otherwise></choose>";

  /**
   * Sets {@code MODIFIED} of every updated row to the value of the parameter "now", but at least
   * one millisecond after the {@code MODIFIED} the row had before. This is what {@link
   * TaskModifiedTimestamps#next(Instant, Instant)} does for guarded updates, computed by the
   * database for updates which do not read the Tasks before. It ensures that every write is
   * detected by guarded updates, see {@link TaskModifiedTimestamps}. "now" has to be truncated to
   * milliseconds. Must be used inside a script.
   */
  String SET_NEXT_MODIFIED =
      "MODIFIED = CASE WHEN MODIFIED &gt;= #{now} THEN "
          + "<choose>"
          + "<when test=\"_databaseId == 'db2'\">MODIFIED + 1000 MICROSECONDS</when>"
          + "<when test=\"_databaseId == 'postgres'\">MODIFIED + INTERVAL '1 millisecond'</when>"
          + "<otherwise>DATEADD(MILLISECOND, 1, MODIFIED)</otherwise>"
          + "</choose> ELSE #{now} END";

  /**
   * Updates all updatable columns of the given Task, if it has not been modified since it was
   * read.
   *
   * <p>{@code PRIORITY} and {@code CLASSIFICATION_CATEGORY} are only written if they are to be
   * changed: some writers (e.g. the priority job) change them without changing {@code MODIFIED}.
   * Such a change is not detected by the guard and must not be overwritten with the value read
   * before.
   *
   * @param task the Task to update
   * @param expected the expected modification state of the Task
   * @param writePriority whether to write {@code PRIORITY}
   * @param writeClassificationCategory whether to write {@code CLASSIFICATION_CATEGORY}
   * @return the number of updated rows, which is 0 if the Task was modified concurrently
   */
  @Update(
      "<script>UPDATE TASK SET CLAIMED = #{task.claimed}, COMPLETED = #{task.completed}, MODIFIED = #{task.modified}, PLANNED = #{task.planned}, RECEIVED = #{task.received}, DUE = #{task.due}, NAME = #{task.name}, DESCRIPTION = #{task.description}, NOTE = #{task.note}, "
          + "<if test='writePriority'>PRIORITY = #{task.priority}, </if>"
          + "<if test='writeClassificationCategory'>CLASSIFICATION_CATEGORY = #{task.classificationSummary.category}, </if>"
          + "MANUAL_PRIORITY = #{task.manualPriority}, STATE = #{task.state}, CLASSIFICATION_KEY = #{task.classificationSummary.key}, CLASSIFICATION_ID = #{task.classificationSummary.id}, "
          + "WORKBASKET_ID = #{task.workbasketSummary.id}, WORKBASKET_KEY = #{task.workbasketSummary.key}, DOMAIN = #{task.workbasketSummary.domain}, "
          + "BUSINESS_PROCESS_ID = #{task.businessProcessId}, PARENT_BUSINESS_PROCESS_ID = #{task.parentBusinessProcessId}, OWNER = #{task.owner}, POR_COMPANY = #{task.primaryObjRef.company}, POR_SYSTEM = #{task.primaryObjRef.system}, "
          + "POR_INSTANCE = #{task.primaryObjRef.systemInstance}, POR_TYPE = #{task.primaryObjRef.type}, POR_VALUE = #{task.primaryObjRef.value}, IS_READ = #{task.isRead}, IS_TRANSFERRED = #{task.isTransferred}, IS_REOPENED = #{task.isReopened}, "
          + "CALLBACK_INFO = #{task.callbackInfo,jdbcType=CLOB,javaType=java.util.Map,typeHandler=io.kadai.common.internal.persistence.MapTypeHandler}, "
          + "CUSTOM_ATTRIBUTES = #{task.customAttributes,jdbcType=CLOB,javaType=java.util.Map,typeHandler=io.kadai.common.internal.persistence.MapTypeHandler}, CUSTOM_1 = #{task.custom1}, CUSTOM_2 = #{task.custom2}, "
          + "CUSTOM_3 = #{task.custom3}, CUSTOM_4 = #{task.custom4}, CUSTOM_5 = #{task.custom5}, CUSTOM_6 = #{task.custom6}, CUSTOM_7 = #{task.custom7}, CUSTOM_8 = #{task.custom8}, "
          + "CUSTOM_9 = #{task.custom9}, CUSTOM_10 = #{task.custom10}, CUSTOM_11 = #{task.custom11}, CUSTOM_12 = #{task.custom12}, CUSTOM_13 = #{task.custom13}, CUSTOM_14 = #{task.custom14}, CUSTOM_15 = #{task.custom15}, CUSTOM_16 = #{task.custom16}, "
          + "CUSTOM_INT_1 = #{task.customInt1}, CUSTOM_INT_2 = #{task.customInt2}, CUSTOM_INT_3 = #{task.customInt3}, CUSTOM_INT_4 = #{task.customInt4}, CUSTOM_INT_5 = #{task.customInt5}, CUSTOM_INT_6 = #{task.customInt6}, CUSTOM_INT_7 = #{task.customInt7}, CUSTOM_INT_8 = #{task.customInt8} "
          + "WHERE "
          + EXPECTED_MODIFIED_CONDITION
          + "</script>")
  int updateIfUnmodified(
      @Param("task") TaskImpl task,
      @Param("expected") ExpectedTaskModification expected,
      @Param("writePriority") boolean writePriority,
      @Param("writeClassificationCategory") boolean writeClassificationCategory);

  /**
   * Updates the columns which are changed by claiming a Task or cancelling a claim, if the Task has
   * not been modified since it was read.
   *
   * @param task the Task to update
   * @param expected the expected modification state of the Task
   * @return the number of updated rows, which is 0 if the Task was modified concurrently
   */
  @Update(
      "<script>UPDATE TASK SET CLAIMED = #{task.claimed}, MODIFIED = #{task.modified}, STATE = #{task.state}, OWNER = #{task.owner}, IS_READ = #{task.isRead} "
          + "WHERE "
          + EXPECTED_MODIFIED_CONDITION
          + "</script>")
  int updateClaimIfUnmodified(
      @Param("task") TaskSummary task, @Param("expected") ExpectedTaskModification expected);

  /**
   * Updates the columns which are changed by completing a Task, if the Task has not been modified
   * since it was read. If the Task has been claimed by the completion, the columns changed by the
   * claim are updated as well.
   *
   * @param task the Task to update
   * @param claimed whether the Task has been claimed by the completion
   * @param expected the expected modification state of the Task
   * @return the number of updated rows, which is 0 if the Task was modified concurrently
   */
  @Update(
      "<script>UPDATE TASK SET COMPLETED = #{task.completed}, MODIFIED = #{task.modified}, STATE = #{task.state}, OWNER = #{task.owner} "
          + "<if test='claimed'>, CLAIMED = #{task.claimed}, IS_READ = #{task.isRead} </if>"
          + "WHERE "
          + EXPECTED_MODIFIED_CONDITION
          + "</script>")
  int updateCompletionIfUnmodified(
      @Param("task") TaskSummary task,
      @Param("claimed") boolean claimed,
      @Param("expected") ExpectedTaskModification expected);

  /**
   * Updates the columns which are changed by terminating a Task in bulk, if the Task has not been
   * modified since it was read.
   *
   * @param task the Task to update
   * @param expected the expected modification state of the Task
   * @return the number of updated rows, which is 0 if the Task was modified concurrently
   */
  @Update(
      "<script>UPDATE TASK SET COMPLETED = #{task.completed}, MODIFIED = #{task.modified}, STATE = #{task.state} "
          + "WHERE "
          + EXPECTED_MODIFIED_CONDITION
          + "</script>")
  int updateTerminationIfUnmodified(
      @Param("task") TaskSummary task, @Param("expected") ExpectedTaskModification expected);

  /**
   * Updates the columns which are changed by transferring a Task, if the Task has not been
   * modified since it was read.
   *
   * @param task the Task to update
   * @param expected the expected modification state of the Task
   * @return the number of updated rows, which is 0 if the Task was modified concurrently
   */
  @Update(
      "<script>UPDATE TASK SET MODIFIED = #{task.modified}, STATE = #{task.state}, WORKBASKET_KEY = #{task.workbasketSummary.key}, WORKBASKET_ID = #{task.workbasketSummary.id}, "
          + "DOMAIN = #{task.domain}, OWNER = #{task.owner}, IS_READ = #{task.isRead}, IS_TRANSFERRED = #{task.isTransferred} "
          + "WHERE "
          + EXPECTED_MODIFIED_CONDITION
          + "</script>")
  int updateTransferIfUnmodified(
      @Param("task") TaskSummary task, @Param("expected") ExpectedTaskModification expected);

  /**
   * Updates state and owner of a Task, e.g. when requesting a review or changes, if the Task has not
   * been modified since it was read.
   *
   * @param task the Task to update
   * @param expected the expected modification state of the Task
   * @return the number of updated rows, which is 0 if the Task was modified concurrently
   */
  @Update(
      "<script>UPDATE TASK SET MODIFIED = #{task.modified}, STATE = #{task.state}, OWNER = #{task.owner} "
          + "WHERE "
          + EXPECTED_MODIFIED_CONDITION
          + "</script>")
  int updateStateAndOwnerIfUnmodified(
      @Param("task") TaskSummary task, @Param("expected") ExpectedTaskModification expected);

  /**
   * Updates the owner of a Task, if the Task has not been modified since it was read.
   *
   * @param owner the new owner
   * @param modified the new modified timestamp
   * @param expected the expected modification state of the Task
   * @return the number of updated rows, which is 0 if the Task was modified concurrently
   */
  @Update(
      "<script>UPDATE TASK SET OWNER = #{owner}, MODIFIED = #{modified} "
          + "WHERE "
          + EXPECTED_MODIFIED_CONDITION
          + "</script>")
  int updateOwnerIfUnmodified(
      @Param("owner") String owner,
      @Param("modified") Instant modified,
      @Param("expected") ExpectedTaskModification expected);

  /**
   * Sets the read flag of a Task. Only {@code IS_READ} and {@code MODIFIED} are written, therefore
   * no concurrent modification can be overwritten.
   *
   * @param id the id of the Task
   * @param isRead the new value of the read flag
   * @param now the current time, truncated to milliseconds
   * @return the number of updated rows
   */
  @Update("<script>UPDATE TASK SET IS_READ = #{isRead}, " + SET_NEXT_MODIFIED + " WHERE ID = #{id}</script>")
  int setRead(@Param("id") String id, @Param("isRead") boolean isRead, @Param("now") Instant now);

  @Delete("DELETE FROM TASK WHERE ID = #{id}")
  void delete(String id);

  @Delete(
      "<script>DELETE FROM TASK WHERE ID IN(<foreach item='item' collection='ids' separator=',' >#{item}</foreach>)</script>")
  void deleteMultiple(@Param("ids") List<String> ids);

  @Update(
      "<script>UPDATE TASK SET CALLBACK_STATE = #{state} WHERE EXTERNAL_ID IN(<foreach item='item' collection='externalIds' separator=',' >#{item}</foreach>)</script>")
  void setCallbackStateMultiple(
      @Param("externalIds") List<String> externalIds, @Param("state") CallbackState state);

  @Select(
      "<script>SELECT ID, EXTERNAL_ID, STATE, WORKBASKET_ID, OWNER, MODIFIED, CLASSIFICATION_ID, "
          + "PLANNED, DUE, CALLBACK_STATE, MANUAL_PRIORITY FROM TASK "
          + "<where> "
          + "<if test='taskIds != null'>ID IN(<foreach item='item' collection='taskIds' separator=',' >#{item}</foreach>)</if> "
          + "<if test='externalIds != null'>EXTERNAL_ID IN(<foreach item='item' collection='externalIds' separator=',' >#{item}</foreach>)</if> "
          + "</where> "
          + "</script>")
  @Result(property = "taskId", column = "ID")
  @Result(property = "externalId", column = "EXTERNAL_ID")
  @Result(property = "workbasketId", column = "WORKBASKET_ID")
  @Result(property = "classificationId", column = "CLASSIFICATION_ID")
  @Result(property = "owner", column = "OWNER")
  @Result(property = "taskState", column = "STATE")
  @Result(property = "modified", column = "MODIFIED")
  @Result(property = "due", column = "DUE")
  @Result(property = "planned", column = "PLANNED")
  @Result(property = "callbackState", column = "CALLBACK_STATE")
  @Result(property = "manualPriority", column = "MANUAL_PRIORITY")
  List<MinimalTaskSummary> findExistingTasks(
      @Param("taskIds") Collection<String> taskIds, @Param("externalIds") List<String> externalIds);

  @Update(
      "<script>"
          + " UPDATE TASK SET CLASSIFICATION_CATEGORY = #{newCategory} "
          + " WHERE ID IN <foreach item='taskId' index='index' separator=',' open='(' close=')' collection='taskIds'>#{taskId}</foreach>"
          + "</script>")
  void updateClassificationCategoryOnChange(
      @Param("taskIds") List<String> taskIds, @Param("newCategory") String newCategory);

  @Update(
      "<script>UPDATE TASK SET  "
          + "<if test='fields.custom1'>CUSTOM_1 = #{task.custom1}, </if> "
          + "<if test='fields.custom2'>CUSTOM_2 = #{task.custom2}, </if> "
          + "<if test='fields.custom3'>CUSTOM_3 = #{task.custom3}, </if> "
          + "<if test='fields.custom4'>CUSTOM_4 = #{task.custom4}, </if> "
          + "<if test='fields.custom5'>CUSTOM_5 = #{task.custom5}, </if> "
          + "<if test='fields.custom6'>CUSTOM_6 = #{task.custom6}, </if> "
          + "<if test='fields.custom7'>CUSTOM_7 = #{task.custom7}, </if> "
          + "<if test='fields.custom8'>CUSTOM_8 = #{task.custom8}, </if> "
          + "<if test='fields.custom9'>CUSTOM_9 = #{task.custom9}, </if> "
          + "<if test='fields.custom10'>CUSTOM_10 = #{task.custom10}, </if> "
          + "<if test='fields.custom11'>CUSTOM_11 = #{task.custom11}, </if> "
          + "<if test='fields.custom12'>CUSTOM_12 = #{task.custom12}, </if> "
          + "<if test='fields.custom13'>CUSTOM_13 = #{task.custom13}, </if> "
          + "<if test='fields.custom14'>CUSTOM_14 = #{task.custom14}, </if> "
          + "<if test='fields.custom15'>CUSTOM_15 = #{task.custom15}, </if> "
          + "<if test='fields.custom16'>CUSTOM_16 = #{task.custom16}, </if> "
          + SET_NEXT_MODIFIED
          + " WHERE ID IN(<foreach item='item' collection='taskIds' separator=',' >#{item}</foreach>) "
          + "</script>")
  void updateTasks(
      @Param("taskIds") List<String> taskIds,
      @Param("task") TaskImpl task,
      @Param("fields") TaskCustomPropertySelector fields,
      @Param("now") Instant now);

  @Update(
      "<script>"
          + "<if test='taskSummaries != null'> "
          + "UPDATE TASK SET "
          + SET_NEXT_MODIFIED
          + ", PLANNED = #{referenceTask.planned}, DUE = #{referenceTask.due} "
          + "WHERE ID IN(<foreach item='taskSummary' collection='taskSummaries' separator=',' >#{taskSummary.taskId}</foreach>) "
          + "</if> "
          + "</script>")
  void updateTaskDueDates(
      @Param("taskSummaries") List<MinimalTaskSummary> taskSummaries,
      @Param("referenceTask") TaskImpl referenceTask,
      @Param("now") Instant now);

  @Update(
      "<script>"
          + "<if test='taskIds != null'> "
          + "UPDATE TASK SET "
          + SET_NEXT_MODIFIED
          + ", PRIORITY = #{referenceTask.priority} "
          + "WHERE ID IN(<foreach item='item' collection='taskIds' separator=',' >#{item}</foreach>) "
          + "</if> "
          + "</script>")
  void updatePriorityOfTasks(
      @Param("taskIds") List<String> taskIds,
      @Param("referenceTask") TaskImpl referenceTask,
      @Param("now") Instant now);

  @Select(
      "<script>SELECT ID, PLANNED, STATE FROM TASK "
          + "WHERE ID IN(<foreach item='item' collection='taskIds' separator=',' >#{item}</foreach>) "
          + "AND STATE IN ( 'READY','CLAIMED') "
          + "</script>")
  @Result(property = "left", column = "ID")
  @Result(
      property = "right",
      column = "PLANNED",
      javaType = Instant.class,
      typeHandler = InstantTypeHandler.class)
  List<Pair<String, Instant>> filterTaskIdsForReadyAndClaimed(
      @Param("taskIds") List<String> taskIds);

  @Select(
      "<script> "
          + "<choose>"
          + "<when  test='accessIds == null'>"
          + "SELECT NULL LIMIT 0 "
          + "</when>"
          + "<otherwise>"
          + "SELECT t.ID, t.WORKBASKET_ID FROM TASK t WHERE t.ID IN(<foreach item='taskSummary' collection='taskSummaries' separator=',' >#{taskSummary.taskId}</foreach>)"
          + "AND NOT (t.WORKBASKET_ID IN ( "
          + "<choose>"
          + "<when test=\"_databaseId == 'db2'\">"
          + "SELECT WID from (SELECT WORKBASKET_ID as WID, MAX(PERM_READ) as MAX_READ FROM WORKBASKET_ACCESS_LIST s where "
          + "</when>"
          + "<otherwise>"
          + "SELECT WID from (SELECT WORKBASKET_ID as WID, MAX(PERM_READ::int) as MAX_READ FROM WORKBASKET_ACCESS_LIST s where "
          + "</otherwise>"
          + "</choose>"
          + "ACCESS_ID IN (<foreach item='item' collection='accessIds' separator=',' >#{item}</foreach>) "
          + "group by WORKBASKET_ID ) f WHERE max_read = 1 )) "
          + "</otherwise>"
          + "</choose>"
          + "</script>")
  @Result(property = "left", column = "ID")
  @Result(property = "right", column = "WORKBASKET_ID")
  List<Pair<String, String>> getTaskAndWorkbasketIdsNotAuthorizedFor(
      @Param("taskSummaries") List<MinimalTaskSummary> taskSummaries,
      @Param("accessIds") List<String> accessIds);

  @Update(
      "<script>UPDATE TASK SET "
          + SET_NEXT_MODIFIED
          + ", NUMBER_OF_COMMENTS = NUMBER_OF_COMMENTS+1 WHERE ID = #{id}</script>")
  void incrementNumberOfComments(@Param("id") String id, @Param("now") Instant now);

  @Update(
      "<script>UPDATE TASK SET "
          + SET_NEXT_MODIFIED
          + ", NUMBER_OF_COMMENTS = NUMBER_OF_COMMENTS-1 WHERE ID = #{id}</script>")
  void decrementNumberOfComments(@Param("id") String id, @Param("now") Instant now);

  @Select(
      "<script>SELECT ID FROM TASK "
          + "WHERE COMPLETED &lt;= #{completedBefore} "
          + "</script>")
  List<String> findTasksCompletedBefore(@Param("completedBefore") Instant completedBefore);

  @Select(
      "<script>"
          + "<foreach collection='completedBeforeByDomain' index='domain' item='completedBefore' separator=' UNION ALL '>"
          + "SELECT t.ID FROM TASK t WHERE t.DOMAIN = #{domain} AND t.COMPLETED &lt;= #{completedBefore}"
          + "</foreach> "
          + "UNION ALL "
          + "SELECT t.ID FROM TASK t WHERE (t.DOMAIN IS NULL OR t.DOMAIN NOT IN "
          + "<foreach collection='completedBeforeByDomain' index='domain' item='completedBefore' open='(' separator=',' close=')'>#{domain}</foreach>) "
          + "AND t.COMPLETED &lt;= #{defaultCompletedBefore} "
          + "</script>")
  List<String> findTasksCompletedBeforeByDomain(
      @Param("defaultCompletedBefore") Instant defaultCompletedBefore,
      @Param("completedBeforeByDomain") Map<String, Instant> completedBeforeByDomain);

  @Select(
      "<script>"
          + "WITH TASKS_WITH_PARENT_COMPLETION AS ("
          + "SELECT ID, COMPLETED, "
          + "COUNT(*) OVER (PARTITION BY PARENT_BUSINESS_PROCESS_ID) AS PARENT_TASK_COUNT, "
          + "COUNT(COMPLETED) OVER (PARTITION BY PARENT_BUSINESS_PROCESS_ID) "
          + "AS PARENT_COMPLETED_TASK_COUNT, "
          + "MAX(COMPLETED) OVER (PARTITION BY PARENT_BUSINESS_PROCESS_ID) "
          + "AS PARENT_MAX_COMPLETED "
          + "FROM TASK "
          + "WHERE PARENT_BUSINESS_PROCESS_ID IS NOT NULL "
          + "AND CHARACTER_LENGTH(PARENT_BUSINESS_PROCESS_ID) &gt; 0"
          + ") "
          + "SELECT ID "
          + "FROM TASKS_WITH_PARENT_COMPLETION "
          + "WHERE COMPLETED &lt;= #{completedBefore} "
          + "AND PARENT_TASK_COUNT = PARENT_COMPLETED_TASK_COUNT "
          + "AND PARENT_MAX_COMPLETED &lt;= #{completedBefore} "
          + "UNION ALL "
          + "SELECT t.ID "
          + "FROM TASK t "
          + "WHERE t.COMPLETED &lt;= #{completedBefore} "
          + "AND (t.PARENT_BUSINESS_PROCESS_ID IS NULL "
          + "OR CHARACTER_LENGTH(t.PARENT_BUSINESS_PROCESS_ID) = 0) "
          + "</script>")
  List<String> findTasksCompletedBeforeWithParentBusinessProcessConstraint(
      @Param("completedBefore") Instant completedBefore);

  @Select(
      "<script>"
          + "WITH TASKS_WITH_PARENT_CLEANUP_ELIGIBILITY AS ("
          + "SELECT t.ID, "
          + "COUNT(*) OVER (PARTITION BY t.PARENT_BUSINESS_PROCESS_ID) AS PARENT_TASK_COUNT, "
          + "SUM(CASE WHEN ("
          + "<foreach collection='completedBeforeByDomain' index='domain' item='completedBefore' separator=' OR '>(t.DOMAIN = #{domain} AND t.COMPLETED &lt;= #{completedBefore})</foreach> "
          + "OR ((t.DOMAIN IS NULL OR t.DOMAIN NOT IN "
          + "<foreach collection='completedBeforeByDomain' index='domain' item='completedBefore' open='(' separator=',' close=')'>#{domain}</foreach>) "
          + "AND t.COMPLETED &lt;= #{defaultCompletedBefore})"
          + ") THEN 1 ELSE 0 END) OVER (PARTITION BY t.PARENT_BUSINESS_PROCESS_ID) "
          + "AS PARENT_ELIGIBLE_TASK_COUNT "
          + "FROM TASK t WHERE t.PARENT_BUSINESS_PROCESS_ID IS NOT NULL "
          + "AND CHARACTER_LENGTH(t.PARENT_BUSINESS_PROCESS_ID) &gt; 0"
          + ") "
          + "SELECT ID FROM TASKS_WITH_PARENT_CLEANUP_ELIGIBILITY "
          + "WHERE PARENT_TASK_COUNT = PARENT_ELIGIBLE_TASK_COUNT "
          + "UNION ALL "
          + "SELECT t.ID FROM TASK t "
          + "WHERE (t.PARENT_BUSINESS_PROCESS_ID IS NULL "
          + "OR CHARACTER_LENGTH(t.PARENT_BUSINESS_PROCESS_ID) = 0) "
          + "AND ("
          + "<foreach collection='completedBeforeByDomain' index='domain' item='completedBefore' separator=' OR '>(t.DOMAIN = #{domain} AND t.COMPLETED &lt;= #{completedBefore})</foreach> "
          + "OR ((t.DOMAIN IS NULL OR t.DOMAIN NOT IN "
          + "<foreach collection='completedBeforeByDomain' index='domain' item='completedBefore' open='(' separator=',' close=')'>#{domain}</foreach>) "
          + "AND t.COMPLETED &lt;= #{defaultCompletedBefore})"
          + ") "
          + "</script>")
  List<String> findTasksCompletedBeforeByDomainWithParentBusinessProcessConstraint(
      @Param("defaultCompletedBefore") Instant defaultCompletedBefore,
      @Param("completedBeforeByDomain") Map<String, Instant> completedBeforeByDomain);
}
