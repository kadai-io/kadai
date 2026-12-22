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

package io.kadai.common.rest.util;

import io.kadai.common.api.exceptions.InvalidArgumentException;
import java.util.Collection;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Rejects missing objects in deserialized request bodies and imported files. */
public class RequestBodyValidator {

  private RequestBodyValidator() {
    throw new IllegalStateException("Utility class");
  }

  /**
   * Checks that an object is present.
   *
   * @param object the object to check
   * @param name the name of the object, used in the exception message
   * @throws InvalidArgumentException if the object is null
   */
  public static void requireNonNull(@Nullable Object object, String name)
      throws InvalidArgumentException {
    if (object == null) {
      throw new InvalidArgumentException(String.format("'%s' must not be null", name));
    }
  }

  /**
   * Checks that a collection is present and does not contain null elements.
   *
   * @param collection the collection to check
   * @param name the name of the collection, used in the exception message
   * @throws InvalidArgumentException if the collection or one of its elements is null
   */
  public static void requireNonNullElements(@Nullable Collection<?> collection, String name)
      throws InvalidArgumentException {
    requireNonNull(collection, name);
    // Collection#contains(null) is not an option: immutable collections throw an NPE
    if (collection.stream().anyMatch(Objects::isNull)) {
      throw new InvalidArgumentException(
          String.format("'%s' must not contain null elements", name));
    }
  }
}
