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

package io.kadai.common.rest;

import static org.assertj.core.api.Assertions.assertThat;

import io.kadai.common.api.LengthUnit;
import io.kadai.common.api.exceptions.ErrorCode;
import io.kadai.common.api.exceptions.InvalidArgumentException;
import io.kadai.common.api.exceptions.InvalidFieldLengthException;
import io.kadai.common.api.exceptions.SystemException;
import io.kadai.common.rest.models.ExceptionRepresentationModel;
import java.util.Map;
import org.apache.ibatis.exceptions.PersistenceException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;

class KadaiRestExceptionHandlerTest {

  private static final String PATH = "/kadai/api/v1/tasks";

  private final KadaiRestExceptionHandler handler = new KadaiRestExceptionHandler();
  private final WebRequest request =
      new ServletWebRequest(new MockHttpServletRequest("POST", PATH));

  @Test
  void should_NotRevealExceptionDetails_When_AnUnexpectedExceptionOccurs() {
    PersistenceException exception =
        new PersistenceException(
            "### Error updating database. Cause: org.h2.jdbc.JdbcSQLDataException: "
                + "Value too long for column; SQL statement: INSERT INTO TASK(ID) VALUES (?)");

    ResponseEntity<Object> response = handler.handleGeneralException(exception, request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(response.getBody())
        .isInstanceOfSatisfying(
            ExceptionRepresentationModel.class,
            body -> {
              assertThat(body.getError())
                  .isEqualTo(ErrorCode.of(KadaiRestExceptionHandler.ERROR_KEY_UNKNOWN_ERROR));
              assertThat(body.getStatus()).isEqualTo(500);
              assertThat(body.getException()).isNull();
              assertThat(body.getMessage())
                  .isEqualTo(ExceptionRepresentationModel.INTERNAL_ERROR_MESSAGE);
              assertThat(body.getPath()).isEqualTo(PATH);
              assertThat(body.toString()).doesNotContain("INSERT", "JdbcSQLDataException");
            });
  }

  @Test
  void should_KeepErrorCodeButNotRevealMessage_For_KadaiServerErrors() {
    SystemException exception = new SystemException("could not open a connection to jdbc:h2:mem");

    ResponseEntity<Object> response = handler.handleSystemException(exception, request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(response.getBody())
        .isInstanceOfSatisfying(
            ExceptionRepresentationModel.class,
            body -> {
              assertThat(body.getError()).isEqualTo(exception.getErrorCode());
              assertThat(body.getException()).isNull();
              assertThat(body.getMessage())
                  .isEqualTo(ExceptionRepresentationModel.INTERNAL_ERROR_MESSAGE);
            });
  }

  @Test
  void should_KeepExceptionDetails_For_ClientErrors() {
    InvalidFieldLengthException exception =
        new InvalidFieldLengthException("Task", "name", 255, LengthUnit.CHARACTERS);

    ResponseEntity<Object> response = handler.handleInvalidArgumentException(exception, request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody())
        .isInstanceOfSatisfying(
            ExceptionRepresentationModel.class,
            body -> {
              assertThat(body.getError())
                  .isEqualTo(
                      ErrorCode.of(
                          InvalidArgumentException.ERROR_KEY,
                          Map.of(
                              "entity",
                              "Task",
                              "field",
                              "name",
                              "maxLength",
                              255,
                              "lengthUnit",
                              LengthUnit.CHARACTERS)));
              assertThat(body.getException())
                  .isEqualTo(InvalidFieldLengthException.class.getName());
              assertThat(body.getMessage()).isEqualTo(exception.getMessage());
            });
  }
}
