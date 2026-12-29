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

package io.kadai.user.internal;

import static io.kadai.common.internal.util.SqlProviderUtil.CLOSING_SCRIPT_TAG;
import static io.kadai.common.internal.util.SqlProviderUtil.CLOSING_WHERE_TAG;
import static io.kadai.common.internal.util.SqlProviderUtil.DB2_WITH_UR_FOR_COLUMN_QUERY;
import static io.kadai.common.internal.util.SqlProviderUtil.OPENING_SCRIPT_TAG;
import static io.kadai.common.internal.util.SqlProviderUtil.OPENING_WHERE_TAG;

public class UserQuerySqlProvider {

  private UserQuerySqlProvider() {}

  @SuppressWarnings("unused")
  public static String queryUsers() {
    return OPENING_SCRIPT_TAG
        + "SELECT USER_ID, FIRST_NAME, LAST_NAME, FULL_NAME, LONG_NAME, E_MAIL, PHONE, "
        + "MOBILE_PHONE, ORG_LEVEL_4, ORG_LEVEL_3, ORG_LEVEL_2, ORG_LEVEL_1, DATA "
        + "FROM USER_INFO "
        + userInfoWhereStatement()
        + "<if test='!orderBy.isEmpty()'>ORDER BY "
        + "<foreach item='item' collection='orderBy' separator=',' >${item}</foreach></if> "
        + CLOSING_SCRIPT_TAG;
  }

  @SuppressWarnings("unused")
  public static String countQueryUsers() {
    return OPENING_SCRIPT_TAG
        + "SELECT COUNT(*) FROM USER_INFO "
        + userInfoWhereStatement()
        + CLOSING_SCRIPT_TAG;
  }

  @SuppressWarnings("unused")
  public static String queryUserColumnValues() {
    return OPENING_SCRIPT_TAG
        + "<choose>"
        // Db2 rejects DISTINCT and ORDER BY on a CLOB, UserQueryImpl does both for DATA instead
        + "<when test=\"_databaseId == 'db2' and columnName.name() == 'DATA'\">"
        + "SELECT DATA FROM USER_INFO "
        + userInfoWhereStatement()
        + "</when>"
        + "<otherwise>"
        + "SELECT DISTINCT ${columnName} FROM "
        + "<choose>"
        + "<when test=\"columnName.name() == 'GROUPS'\">"
        + rowsOfMatchingUsers("GROUP_INFO")
        + "</when>"
        + "<when test=\"columnName.name() == 'PERMISSIONS'\">"
        + rowsOfMatchingUsers("PERMISSION_INFO")
        + "</when>"
        + "<otherwise>USER_INFO "
        + userInfoWhereStatement()
        + "</otherwise>"
        + "</choose>"
        + "<if test='!orderBy.isEmpty()'>ORDER BY "
        + "<foreach item='item' collection='orderBy' separator=',' >${item}</foreach></if> "
        + "</otherwise>"
        + "</choose>"
        + DB2_WITH_UR_FOR_COLUMN_QUERY
        + CLOSING_SCRIPT_TAG;
  }

  // Groups and permissions have their own tables, the filters of the query apply to USER_INFO.
  private static String rowsOfMatchingUsers(String table) {
    return table
        + " WHERE USER_ID IN (SELECT USER_ID FROM USER_INFO "
        + userInfoWhereStatement()
        + ") ";
  }

  private static String userInfoWhereStatement() {
    return OPENING_WHERE_TAG
        + "<if test='idIn != null'>AND USER_ID IN"
        + "(<foreach item='item' collection='idIn' separator=',' >#{item}</foreach>)</if> "
        + "<if test='orgLevel1In != null'>AND ORG_LEVEL_1 IN"
        + "(<foreach item='item' collection='orgLevel1In' separator=',' >#{item}</foreach>)</if> "
        + "<if test='orgLevel2In != null'>AND ORG_LEVEL_2 IN"
        + "(<foreach item='item' collection='orgLevel2In' separator=',' >#{item}</foreach>)</if> "
        + "<if test='orgLevel3In != null'>AND ORG_LEVEL_3 IN"
        + "(<foreach item='item' collection='orgLevel3In' separator=',' >#{item}</foreach>)</if> "
        + "<if test='orgLevel4In != null'>AND ORG_LEVEL_4 IN"
        + "(<foreach item='item' collection='orgLevel4In' separator=',' >#{item}</foreach>)</if> "
        + CLOSING_WHERE_TAG;
  }
}
