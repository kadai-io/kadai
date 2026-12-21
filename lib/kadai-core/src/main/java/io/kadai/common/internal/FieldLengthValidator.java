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

import io.kadai.common.api.LengthUnit;
import io.kadai.common.api.exceptions.InvalidFieldLengthException;
import io.kadai.common.internal.configuration.DB;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Objects;

/**
 * Checks values against the length of the database columns they are stored in, before they are
 * persisted. Without this check a too long value is rejected by the database, which surfaces as an
 * unspecific persistence error.
 *
 * <p>The length is measured the way the database measures it:
 *
 * <ul>
 *   <li><b>H2</b> counts UTF-16 code units, i.e. {@linkplain String#length()}.
 *   <li><b>PostgreSQL</b> counts characters, i.e. Unicode code points.
 *   <li><b>Db2</b> counts bytes. KADAI assumes a Db2 database created with the UTF-8 code set and
 *       the default string units, where {@code VARCHAR(n)} holds {@code n} bytes, so the length of
 *       a value is the length of its UTF-8 encoding. On a database with character based string
 *       units ({@code CODEUNITS32}) the check is stricter than the database itself.
 * </ul>
 */
public final class FieldLengthValidator {

  private final DB db;

  public FieldLengthValidator(DB db) {
    this.db = Objects.requireNonNull(db, "db");
  }

  /**
   * Checks all limited fields of an object.
   *
   * @param entity the name of the entity as the API calls it, e.g. {@code Task}
   * @param object the object to check; nothing is checked if it is null
   * @param limits the limits of the object's fields
   * @param <T> the type of the object
   * @throws InvalidFieldLengthException if a field exceeds its limit
   */
  public <T> void validate(String entity, T object, Collection<FieldLimit<T>> limits) {
    if (object != null) {
      limits.forEach(limit -> validateValue(entity, limit, limit.valueOf(object)));
    }
  }

  /**
   * Checks a single value against a limit.
   *
   * @param entity the name of the entity as the API calls it, e.g. {@code Task}
   * @param limit the limit of the field the value is stored in
   * @param value the value to check; null is always valid
   * @throws InvalidFieldLengthException if the value exceeds the limit
   */
  public void validateValue(String entity, FieldLimit<?> limit, String value) {
    if (value != null && lengthOf(value) > limit.maxLength()) {
      throw new InvalidFieldLengthException(entity, limit.field(), limit.maxLength(), unit());
    }
  }

  LengthUnit unit() {
    return db == DB.DB2 ? LengthUnit.UTF8_BYTES : LengthUnit.CHARACTERS;
  }

  int lengthOf(String value) {
    return switch (db) {
      case H2 -> value.length();
      case POSTGRES -> value.codePointCount(0, value.length());
      case DB2 -> value.getBytes(StandardCharsets.UTF_8).length;
    };
  }
}
