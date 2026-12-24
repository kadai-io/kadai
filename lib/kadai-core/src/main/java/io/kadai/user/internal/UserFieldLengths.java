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
import io.kadai.user.api.models.User;
import java.util.Collection;

/** Checks the lengths of all fields of a user, including its groups and permissions. */
final class UserFieldLengths {

  private UserFieldLengths() {}

  static void validate(FieldLengthValidator validator, User user) {
    validator.validate(user, UserFieldLimit.values());
    validateAccessIds(validator, user.getGroups(), user.getPermissions());
  }

  static void validate(FieldLengthValidator validator, UserRefreshState state) {
    for (UserFieldLimit limit : UserFieldLimit.values()) {
      validator.validateValue(limit, limit.getValue(state));
    }
    validateAccessIds(validator, state.groups(), state.permissions());
  }

  private static void validateAccessIds(
      FieldLengthValidator validator, Collection<String> groups, Collection<String> permissions) {
    if (groups != null) {
      groups.forEach(group -> validator.validateValue(UserAccessIdFieldLimit.GROUP_ID, group));
    }
    if (permissions != null) {
      permissions.forEach(
          permission -> validator.validateValue(UserAccessIdFieldLimit.PERMISSION_ID, permission));
    }
  }
}
