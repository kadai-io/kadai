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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.kadai.common.api.LengthUnit;
import io.kadai.common.api.exceptions.InvalidFieldLengthException;
import io.kadai.common.internal.configuration.DB;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class FieldLengthValidatorTest {

  private static final String UMLAUT = "\u00fc"; // 1 UTF-16 code unit, 1 code point, 2 bytes
  private static final String EMOJI = "\uD83D\uDE00"; // 2 UTF-16 code units, 1 code point, 4 bytes

  @Test
  void should_CountUtf16CodeUnits_For_H2() {
    FieldLengthValidator validator = new FieldLengthValidator(DB.H2);

    assertThat(validator.lengthOf(UMLAUT.repeat(3))).isEqualTo(3);
    assertThat(validator.lengthOf(EMOJI.repeat(3))).isEqualTo(6);
    assertThat(validator.unit()).isEqualTo(LengthUnit.CHARACTERS);
  }

  @Test
  void should_CountCodePoints_For_Postgres() {
    FieldLengthValidator validator = new FieldLengthValidator(DB.POSTGRES);

    assertThat(validator.lengthOf(UMLAUT.repeat(3))).isEqualTo(3);
    assertThat(validator.lengthOf(EMOJI.repeat(3))).isEqualTo(3);
    assertThat(validator.unit()).isEqualTo(LengthUnit.CHARACTERS);
  }

  @Test
  void should_CountUtf8Bytes_For_Db2() {
    FieldLengthValidator validator = new FieldLengthValidator(DB.DB2);

    assertThat(validator.lengthOf("abc")).isEqualTo(3);
    assertThat(validator.lengthOf(UMLAUT.repeat(3))).isEqualTo(6);
    assertThat(validator.lengthOf(EMOJI.repeat(3))).isEqualTo(12);
    assertThat(validator.unit()).isEqualTo(LengthUnit.UTF8_BYTES);
  }

  @ParameterizedTest
  @EnumSource(DB.class)
  void should_AcceptValue_When_ItHasMaxLength(DB db) {
    FieldLengthValidator validator = new FieldLengthValidator(db);

    assertThatCode(() -> validator.validateValue(TestLimit.FIRST_NAME, "abcd"))
        .doesNotThrowAnyException();
    assertThatCode(() -> validator.validateValue(TestLimit.FIRST_NAME, null))
        .doesNotThrowAnyException();
  }

  @ParameterizedTest
  @EnumSource(DB.class)
  void should_RejectValue_When_ItExceedsMaxLength(DB db) {
    FieldLengthValidator validator = new FieldLengthValidator(db);

    assertThatThrownBy(() -> validator.validateValue(TestLimit.FIRST_NAME, "abcde"))
        .isInstanceOfSatisfying(
            InvalidFieldLengthException.class,
            e -> {
              assertThat(e.getEntity()).isEqualTo("Entity");
              assertThat(e.getField()).isEqualTo("firstName");
              assertThat(e.getMaxLength()).isEqualTo(4);
              assertThat(e.getLengthUnit()).isEqualTo(validator.unit());
              assertThat(e)
                  .hasMessage(
                      "The value of field 'firstName' of Entity exceeds its maximum length of 4"
                          + " %s.",
                      validator.unit().getDescription());
            });
  }

  @Test
  void should_RejectMultiByteValue_When_ItsUtf8EncodingExceedsMaxLengthOnDb2() {
    String threeUmlauts = UMLAUT.repeat(3);
    FieldLengthValidator h2Validator = new FieldLengthValidator(DB.H2);
    FieldLengthValidator db2Validator = new FieldLengthValidator(DB.DB2);

    assertThatCode(() -> h2Validator.validateValue(TestLimit.FIRST_NAME, threeUmlauts))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> db2Validator.validateValue(TestLimit.FIRST_NAME, threeUmlauts))
        .isInstanceOf(InvalidFieldLengthException.class);
  }

  @Test
  void should_CheckEveryLimit_When_ValidatingAnObject() {
    FieldLengthValidator validator = new FieldLengthValidator(DB.H2);

    assertThatCode(() -> validator.validate(new String[] {"abcd", "ab"}, TestLimit.values()))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> validator.validate(null, TestLimit.values()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> validator.validate(new String[] {"abcd", "abc"}, TestLimit.values()))
        .isInstanceOfSatisfying(
            InvalidFieldLengthException.class, e -> assertThat(e.getField()).isEqualTo("name"));
  }

  private enum TestLimit implements FieldLimit<String[]> {
    FIRST_NAME(4),
    NAME(2);

    private final int maxLength;

    TestLimit(int maxLength) {
      this.maxLength = maxLength;
    }

    @Override
    public String entity() {
      return "Entity";
    }

    @Override
    public String table() {
      return "TABLE";
    }

    @Override
    public int maxLength() {
      return maxLength;
    }

    @Override
    public String getValue(String[] values) {
      return values[ordinal()];
    }
  }
}
