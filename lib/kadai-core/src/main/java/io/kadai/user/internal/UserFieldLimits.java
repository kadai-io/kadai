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

import io.kadai.common.internal.FieldLengthValidator;
import io.kadai.common.internal.FieldLimit;
import io.kadai.user.api.models.User;
import java.util.Collection;
import java.util.List;

/**
 * The maximum lengths of the fields of users. They have to match the columns of the database
 * schemas.
 *
 * <p>A user is persisted from two shapes: a {@linkplain User} on create and update, and a
 * {@linkplain UserRefreshState} during the LDAP refresh. Both are checked against the same columns.
 */
public final class UserFieldLimits {

  public static final String USER_ENTITY = "User";

  public static final FieldLimit<String> GROUP_ID =
      FieldLimit.ofValue("groups", "GROUP_INFO.GROUP_ID", 256);
  public static final FieldLimit<String> PERMISSION_ID =
      FieldLimit.ofValue("permissions", "PERMISSION_INFO.PERMISSION_ID", 256);

  public static final List<FieldLimit<User>> USER =
      List.of(
          FieldLimit.of("id", "USER_INFO.USER_ID", 32, User::getId),
          FieldLimit.of("firstName", "USER_INFO.FIRST_NAME", 32, User::getFirstName),
          FieldLimit.of("lastName", "USER_INFO.LAST_NAME", 32, User::getLastName),
          FieldLimit.of("fullName", "USER_INFO.FULL_NAME", 64, User::getFullName),
          FieldLimit.of("longName", "USER_INFO.LONG_NAME", 64, User::getLongName),
          FieldLimit.of("email", "USER_INFO.E_MAIL", 64, User::getEmail),
          FieldLimit.of("phone", "USER_INFO.PHONE", 32, User::getPhone),
          FieldLimit.of("mobilePhone", "USER_INFO.MOBILE_PHONE", 32, User::getMobilePhone),
          FieldLimit.of("orgLevel1", "USER_INFO.ORG_LEVEL_1", 32, User::getOrgLevel1),
          FieldLimit.of("orgLevel2", "USER_INFO.ORG_LEVEL_2", 32, User::getOrgLevel2),
          FieldLimit.of("orgLevel3", "USER_INFO.ORG_LEVEL_3", 32, User::getOrgLevel3),
          FieldLimit.of("orgLevel4", "USER_INFO.ORG_LEVEL_4", 32, User::getOrgLevel4));

  public static final List<FieldLimit<UserRefreshState>> USER_REFRESH_STATE =
      List.of(
          FieldLimit.of("id", "USER_INFO.USER_ID", 32, UserRefreshState::id),
          FieldLimit.of("firstName", "USER_INFO.FIRST_NAME", 32, UserRefreshState::firstName),
          FieldLimit.of("lastName", "USER_INFO.LAST_NAME", 32, UserRefreshState::lastName),
          FieldLimit.of("fullName", "USER_INFO.FULL_NAME", 64, UserRefreshState::fullName),
          FieldLimit.of("longName", "USER_INFO.LONG_NAME", 64, UserRefreshState::longName),
          FieldLimit.of("email", "USER_INFO.E_MAIL", 64, UserRefreshState::email),
          FieldLimit.of("phone", "USER_INFO.PHONE", 32, UserRefreshState::phone),
          FieldLimit.of("mobilePhone", "USER_INFO.MOBILE_PHONE", 32, UserRefreshState::mobilePhone),
          FieldLimit.of("orgLevel1", "USER_INFO.ORG_LEVEL_1", 32, UserRefreshState::orgLevel1),
          FieldLimit.of("orgLevel2", "USER_INFO.ORG_LEVEL_2", 32, UserRefreshState::orgLevel2),
          FieldLimit.of("orgLevel3", "USER_INFO.ORG_LEVEL_3", 32, UserRefreshState::orgLevel3),
          FieldLimit.of("orgLevel4", "USER_INFO.ORG_LEVEL_4", 32, UserRefreshState::orgLevel4));

  private UserFieldLimits() {}

  static void validate(FieldLengthValidator validator, User user) {
    validator.validate(USER_ENTITY, user, USER);
    validateAccessIds(validator, user.getGroups(), user.getPermissions());
  }

  static void validate(FieldLengthValidator validator, UserRefreshState state) {
    validator.validate(USER_ENTITY, state, USER_REFRESH_STATE);
    validateAccessIds(validator, state.groups(), state.permissions());
  }

  private static void validateAccessIds(
      FieldLengthValidator validator, Collection<String> groups, Collection<String> permissions) {
    if (groups != null) {
      groups.forEach(group -> validator.validateValue(USER_ENTITY, GROUP_ID, group));
    }
    if (permissions != null) {
      permissions.forEach(
          permission -> validator.validateValue(USER_ENTITY, PERMISSION_ID, permission));
    }
  }
}
