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

import java.util.Objects;
import java.util.function.Function;

/**
 * The maximum length of a field, as given by the database column the field is stored in.
 *
 * @param field the name of the field as the API calls it, e.g. {@code primaryObjRef.value}
 * @param column the database column the field is stored in, as {@code TABLE.COLUMN}
 * @param maxLength the length of the column, i.e. {@code n} of {@code VARCHAR(n)}
 * @param getter extracts the value of the field from an object
 * @param <T> the type of the object holding the field
 */
public record FieldLimit<T>(
    String field, String column, int maxLength, Function<? super T, String> getter) {

  public FieldLimit {
    Objects.requireNonNull(field, "field");
    Objects.requireNonNull(column, "column");
    Objects.requireNonNull(getter, "getter");
    if (maxLength <= 0) {
      throw new IllegalArgumentException("maxLength must be positive");
    }
  }

  public static <T> FieldLimit<T> of(
      String field, String column, int maxLength, Function<? super T, String> getter) {
    return new FieldLimit<>(field, column, maxLength, getter);
  }

  /**
   * Creates a limit for a value that is passed on its own, e.g. a method argument.
   *
   * @param field the name of the field
   * @param column the database column, as {@code TABLE.COLUMN}
   * @param maxLength the length of the column
   * @return the limit
   */
  public static FieldLimit<String> ofValue(String field, String column, int maxLength) {
    return new FieldLimit<>(field, column, maxLength, Function.identity());
  }

  String valueOf(T object) {
    return getter.apply(object);
  }
}
