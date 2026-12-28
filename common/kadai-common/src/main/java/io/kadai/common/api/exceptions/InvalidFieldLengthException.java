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

package io.kadai.common.api.exceptions;

import io.kadai.common.api.LengthUnit;
import java.util.Map;
import java.util.Objects;

/**
 * This exception is thrown when the value of a field is longer than the database column it is
 * stored in.
 *
 * <p>It is an {@linkplain InvalidArgumentException} and carries its {@linkplain
 * InvalidArgumentException#ERROR_KEY error key}. The {@linkplain ErrorCode#getMessageVariables()
 * message variables} name the entity, the field, its maximum length and the unit that length is
 * measured in.
 *
 * <p>On H2 and PostgreSQL the maximum length is counted in characters. On Db2 it is counted in
 * bytes of the value's UTF-8 encoding, because KADAI assumes a Db2 database created with the UTF-8
 * code set and the default string units, where {@code VARCHAR(n)} holds {@code n} bytes.
 */
public class InvalidFieldLengthException extends InvalidArgumentException {

  private final String entity;
  private final String field;
  private final int maxLength;
  private final LengthUnit lengthUnit;

  public InvalidFieldLengthException(
      String entity, String field, int maxLength, LengthUnit lengthUnit) {
    super(
        String.format(
            "The value of field '%s' of %s exceeds its maximum length of %d %s.",
            field,
            entity,
            maxLength,
            Objects.requireNonNull(lengthUnit, "lengthUnit").getDescription()),
        Map.of(
            "entity",
            ensureNullIsHandled(entity),
            "field",
            ensureNullIsHandled(field),
            "maxLength",
            maxLength,
            "lengthUnit",
            lengthUnit),
        null);
    this.entity = entity;
    this.field = field;
    this.maxLength = maxLength;
    this.lengthUnit = lengthUnit;
  }

  public String getEntity() {
    return entity;
  }

  public String getField() {
    return field;
  }

  public int getMaxLength() {
    return maxLength;
  }

  public LengthUnit getLengthUnit() {
    return lengthUnit;
  }
}
