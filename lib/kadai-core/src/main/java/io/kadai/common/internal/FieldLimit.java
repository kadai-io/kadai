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

import java.util.Locale;

/**
 * The maximum length of a field, as given by the database column the field is stored in.
 *
 * <p>Implemented by one enum per database table. Each constant is named after its column, so the
 * column and, unless they differ, the name of the field follow from the name of the constant.
 *
 * @param <T> the type of the object holding the field
 */
public interface FieldLimit<T> {

  /**
   * Returns the name of the constant, which is the name of the column.
   *
   * @return the name of the column without its table
   */
  String name();

  /**
   * Returns what the constant declares about the field.
   *
   * @return the specification of the limit
   */
  FieldLimitSpec<T> spec();

  /**
   * Returns the name of the entity as the API calls it, e.g. {@code Task}.
   *
   * @return the name of the entity
   */
  default String entity() {
    return spec().entity();
  }

  /**
   * Returns the database table the field is stored in.
   *
   * @return the name of the table
   */
  default String table() {
    return spec().table();
  }

  /**
   * Returns the length of the column, i.e. {@code n} of {@code VARCHAR(n)}.
   *
   * @return the maximum length of the field
   */
  default int maxLength() {
    return spec().maxLength();
  }

  /**
   * Extracts the value of the field.
   *
   * @param object the object holding the field
   * @return the value, may be null
   */
  default String getValue(T object) {
    return spec().getter().apply(object);
  }

  /**
   * Returns the name of the field as the API calls it. It is part of the error clients get. Unless
   * the constant declares another name, it follows from the column, e.g. {@code parentId} for
   * {@code PARENT_ID}.
   *
   * @return the name of the field
   */
  default String field() {
    if (spec().field() != null) {
      return spec().field();
    }
    String[] words = name().toLowerCase(Locale.ROOT).split("_");
    StringBuilder field = new StringBuilder(words[0]);
    for (int i = 1; i < words.length; i++) {
      field.append(words[i].substring(0, 1).toUpperCase(Locale.ROOT)).append(words[i].substring(1));
    }
    return field.toString();
  }
}
