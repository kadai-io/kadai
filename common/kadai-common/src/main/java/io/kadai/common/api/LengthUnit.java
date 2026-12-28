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

package io.kadai.common.api;

/**
 * The unit in which KADAI measures the length of a value against the length of its database column.
 */
public enum LengthUnit {
  /** Characters of the value, used for H2 and PostgreSQL. */
  CHARACTERS("characters"),
  /**
   * Bytes of the value's UTF-8 encoding, used for Db2. KADAI assumes a Db2 database created with
   * the UTF-8 code set and the default string units, where {@code VARCHAR(n)} holds {@code n}
   * bytes.
   */
  UTF8_BYTES("bytes (UTF-8)");

  private final String description;

  LengthUnit(String description) {
    this.description = description;
  }

  public String getDescription() {
    return description;
  }
}
