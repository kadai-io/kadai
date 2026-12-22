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

import io.kadai.common.internal.FieldLimit;
import io.kadai.user.api.models.User;
import java.util.function.Function;

/**
 * The limits of the fields of users that clients can set.
 *
 * <p>A user is persisted from two shapes: a {@linkplain User} on create and update, and a
 * {@linkplain UserRefreshState} during the LDAP refresh. Each limit can read both.
 */
public enum UserFieldLimit implements FieldLimit<User> {
  USER_ID("id", 32, User::getId, UserRefreshState::id),
  FIRST_NAME(32, User::getFirstName, UserRefreshState::firstName),
  LAST_NAME(32, User::getLastName, UserRefreshState::lastName),
  FULL_NAME(64, User::getFullName, UserRefreshState::fullName),
  LONG_NAME(64, User::getLongName, UserRefreshState::longName),
  E_MAIL("email", 64, User::getEmail, UserRefreshState::email),
  PHONE(32, User::getPhone, UserRefreshState::phone),
  MOBILE_PHONE(32, User::getMobilePhone, UserRefreshState::mobilePhone),
  ORG_LEVEL_1(32, User::getOrgLevel1, UserRefreshState::orgLevel1),
  ORG_LEVEL_2(32, User::getOrgLevel2, UserRefreshState::orgLevel2),
  ORG_LEVEL_3(32, User::getOrgLevel3, UserRefreshState::orgLevel3),
  ORG_LEVEL_4(32, User::getOrgLevel4, UserRefreshState::orgLevel4);

  private final String field;
  private final int maxLength;
  private final Function<User, String> getter;
  private final Function<UserRefreshState, String> refreshStateGetter;

  UserFieldLimit(
      int maxLength,
      Function<User, String> getter,
      Function<UserRefreshState, String> refreshStateGetter) {
    this(null, maxLength, getter, refreshStateGetter);
  }

  UserFieldLimit(
      String field,
      int maxLength,
      Function<User, String> getter,
      Function<UserRefreshState, String> refreshStateGetter) {
    this.field = field;
    this.maxLength = maxLength;
    this.getter = getter;
    this.refreshStateGetter = refreshStateGetter;
  }

  @Override
  public String entity() {
    return "User";
  }

  @Override
  public String table() {
    return "USER_INFO";
  }

  @Override
  public String field() {
    return field != null ? field : FieldLimit.super.field();
  }

  @Override
  public int maxLength() {
    return maxLength;
  }

  @Override
  public String getValue(User user) {
    return getter.apply(user);
  }

  String getValue(UserRefreshState state) {
    return refreshStateGetter.apply(state);
  }
}
