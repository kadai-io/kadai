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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import io.kadai.common.api.LengthUnit;
import io.kadai.common.api.exceptions.ErrorCode;
import io.kadai.common.api.exceptions.InvalidArgumentException;
import io.kadai.common.api.exceptions.InvalidFieldLengthException;
import io.kadai.common.api.exceptions.SystemException;
import io.kadai.common.rest.models.ExceptionRepresentationModel;
import java.util.Map;
import org.apache.ibatis.exceptions.PersistenceException;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Profile;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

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

  @Test
  void should_NotRevealExceptionDetails_For_NonKadaiExceptions() {
    ExceptionRepresentationModel model =
        new ExceptionRepresentationModel(
            null,
            HttpStatus.BAD_REQUEST,
            new IllegalStateException("public void io.kadai.Foo.bar(java.lang.String)"),
            request);

    assertThat(model.getException()).isNull();
    assertThat(model.getMessage()).isEqualTo(ExceptionRepresentationModel.GENERIC_ERROR_MESSAGE);
    assertThat(model.getPath()).isEqualTo(PATH);
  }

  @Test
  void should_ReturnServerError_When_AnIllegalArgumentExceptionIsUnexpected() throws Exception {
    MockMvc mockMvc =
        MockMvcBuilders.standaloneSetup(new FailingController())
            .setControllerAdvice(handler)
            .build();

    MockHttpServletResponse response = mockMvc.perform(get("/failing")).andReturn().getResponse();

    assertThat(response.getStatus()).isEqualTo(500);
    assertThat(response.getContentAsString())
        .contains(KadaiRestExceptionHandler.ERROR_KEY_UNKNOWN_ERROR)
        .contains(ExceptionRepresentationModel.INTERNAL_ERROR_MESSAGE)
        .doesNotContain("java.lang", "IllegalArgumentException");
  }

  @Test
  void should_NameInvalidFields_When_RequestBodyIsInvalid() throws Exception {
    MethodParameter parameter =
        new MethodParameter(Endpoint.class.getDeclaredMethod("create", Object.class), 0);
    BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(null, "model");
    bindingResult.addError(new FieldError("model", "taskCount", "must be positive"));

    ResponseEntity<Object> response =
        handler.handleException(
            new MethodArgumentNotValidException(parameter, bindingResult), request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody())
        .isInstanceOfSatisfying(
            ExceptionRepresentationModel.class,
            body -> {
              assertThat(body.getError()).isNull();
              assertThat(body.getException()).isNull();
              assertThat(body.getMessage()).isEqualTo("Invalid request body field(s): 'taskCount'");
            });
  }

  @Test
  void should_NotRevealLibraryMessage_When_UploadExceedsMaximumSize() throws Exception {
    MaxUploadSizeExceededException exception =
        new MaxUploadSizeExceededException(
            1, new IllegalStateException("org.apache.tomcat.util.http.fileupload"));

    ResponseEntity<Object> response = handler.handleException(exception, request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
    assertThat(response.getBody())
        .isInstanceOfSatisfying(
            ExceptionRepresentationModel.class,
            body -> {
              assertThat(body.getError())
                  .isEqualTo(ErrorCode.of(KadaiRestExceptionHandler.ERROR_KEY_PAYLOAD));
              assertThat(body.getException()).isNull();
              assertThat(body.getMessage()).isEqualTo("The upload exceeds the maximum size.");
            });
  }

  interface Endpoint {
    void create(@RequestBody Object body);
  }

  // the profile is never active, so that the component scan of other tests skips this controller
  @Profile("failing-controller")
  @RestController
  static class FailingController {

    @GetMapping("/failing")
    String fail() {
      throw new IllegalArgumentException("No enum constant java.lang.Foo.BAR");
    }
  }
}
