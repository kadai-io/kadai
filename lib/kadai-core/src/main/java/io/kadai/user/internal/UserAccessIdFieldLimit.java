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

/**
 * The limits of the groups and permissions of users. Each of them is a plain value in a table of
 * its own.
 */
public enum UserAccessIdFieldLimit implements FieldLimit<String> {
  GROUP_ID("GROUP_INFO", "groups", 256),
  PERMISSION_ID("PERMISSION_INFO", "permissions", 256);

  private final String table;
  private final String field;
  private final int maxLength;

  UserAccessIdFieldLimit(String table, String field, int maxLength) {
    this.table = table;
    this.field = field;
    this.maxLength = maxLength;
  }

  @Override
  public String entity() {
    return "User";
  }

  @Override
  public String table() {
    return table;
  }

  @Override
  public String field() {
    return field;
  }

  @Override
  public int maxLength() {
    return maxLength;
  }

  @Override
  public String getValue(String accessId) {
    return accessId;
  }
}
