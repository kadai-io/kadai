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

import static java.util.function.Predicate.not;

import io.kadai.classification.api.exceptions.ClassificationAlreadyExistException;
import io.kadai.classification.api.exceptions.ClassificationInUseException;
import io.kadai.classification.api.exceptions.ClassificationNotFoundException;
import io.kadai.classification.api.exceptions.MalformedServiceLevelException;
import io.kadai.common.api.exceptions.AutocommitFailedException;
import io.kadai.common.api.exceptions.ConcurrencyException;
import io.kadai.common.api.exceptions.ConnectionNotSetException;
import io.kadai.common.api.exceptions.DomainNotFoundException;
import io.kadai.common.api.exceptions.ErrorCode;
import io.kadai.common.api.exceptions.InvalidArgumentException;
import io.kadai.common.api.exceptions.LogicalDuplicateInPayloadException;
import io.kadai.common.api.exceptions.NotAuthorizedException;
import io.kadai.common.api.exceptions.SystemException;
import io.kadai.common.api.exceptions.UnsupportedDatabaseException;
import io.kadai.common.api.exceptions.WrongCustomHolidayFormatException;
import io.kadai.common.rest.models.ExceptionRepresentationModel;
import io.kadai.spi.history.api.exceptions.ClassificationHistoryEventNotFoundException;
import io.kadai.spi.history.api.exceptions.TaskHistoryEventNotFoundException;
import io.kadai.spi.history.api.exceptions.WorkbasketHistoryEventNotFoundException;
import io.kadai.task.api.exceptions.AttachmentPersistenceException;
import io.kadai.task.api.exceptions.InvalidCallbackStateException;
import io.kadai.task.api.exceptions.InvalidOwnerException;
import io.kadai.task.api.exceptions.InvalidTaskStateException;
import io.kadai.task.api.exceptions.NotAuthorizedOnTaskCommentException;
import io.kadai.task.api.exceptions.ReopenTaskWithCallbackException;
import io.kadai.task.api.exceptions.ServiceLevelViolationException;
import io.kadai.task.api.exceptions.TaskAlreadyExistException;
import io.kadai.task.api.exceptions.TaskCommentNotFoundException;
import io.kadai.task.api.exceptions.TaskNotFoundException;
import io.kadai.task.api.exceptions.TransferCheckException;
import io.kadai.user.api.exceptions.UserAlreadyExistException;
import io.kadai.user.api.exceptions.UserNotFoundException;
import io.kadai.workbasket.api.exceptions.NotAuthorizedOnWorkbasketException;
import io.kadai.workbasket.api.exceptions.NotAuthorizedToQueryWorkbasketException;
import io.kadai.workbasket.api.exceptions.WorkbasketAccessItemAlreadyExistException;
import io.kadai.workbasket.api.exceptions.WorkbasketAlreadyExistException;
import io.kadai.workbasket.api.exceptions.WorkbasketInUseException;
import io.kadai.workbasket.api.exceptions.WorkbasketMarkedForDeletionException;
import io.kadai.workbasket.api.exceptions.WorkbasketNotFoundException;
import java.io.Serializable;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.BeanInstantiationException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.convert.ConversionFailedException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Global handler for exceptions thrown in mapped request handlers. */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class KadaiRestExceptionHandler extends ResponseEntityExceptionHandler {

  public static final String ERROR_KEY_QUERY_MALFORMED = "QUERY_PARAMETER_MALFORMED";
  public static final String ERROR_KEY_PAYLOAD = "CONTENT_TOO_LARGE";
  public static final String ERROR_KEY_UNKNOWN_ERROR = "UNKNOWN_ERROR";

  @ExceptionHandler(MalformedServiceLevelException.class)
  public ResponseEntity<Object> handleMalformedServiceLevelException(
      MalformedServiceLevelException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(WrongCustomHolidayFormatException.class)
  public ResponseEntity<Object> handleWrongCustomHolidayFormatException(
      WrongCustomHolidayFormatException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(DomainNotFoundException.class)
  public ResponseEntity<Object> handleDomainNotFoundException(
      DomainNotFoundException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(InvalidArgumentException.class)
  public ResponseEntity<Object> handleInvalidArgumentException(
      InvalidArgumentException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(InvalidCallbackStateException.class)
  public ResponseEntity<Object> handleInvalidCallbackStateException(
      InvalidCallbackStateException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(ReopenTaskWithCallbackException.class)
  public ResponseEntity<Object> handleInvalidCallbackStateException(
      ReopenTaskWithCallbackException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(InvalidOwnerException.class)
  public ResponseEntity<Object> handleInvalidOwnerException(
      InvalidOwnerException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(InvalidTaskStateException.class)
  public ResponseEntity<Object> handleInvalidTaskStateException(
      InvalidTaskStateException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(TransferCheckException.class)
  public ResponseEntity<Object> handleTransferCheckException(
      TransferCheckException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.PRECONDITION_FAILED);
  }

  @ExceptionHandler(LogicalDuplicateInPayloadException.class)
  public ResponseEntity<Object> handleLogicalDuplicateInPayloadException(
      LogicalDuplicateInPayloadException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(NotAuthorizedException.class)
  public ResponseEntity<Object> handleNotAuthorizedException(
      NotAuthorizedException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.FORBIDDEN);
  }

  @ExceptionHandler(NotAuthorizedOnTaskCommentException.class)
  public ResponseEntity<Object> handleNotAuthorizedOnTaskCommentException(
      NotAuthorizedOnTaskCommentException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.FORBIDDEN);
  }

  @ExceptionHandler(NotAuthorizedOnWorkbasketException.class)
  public ResponseEntity<Object> handleNotAuthorizedOnWorkbasketException(
      NotAuthorizedOnWorkbasketException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.FORBIDDEN);
  }

  @ExceptionHandler(NotAuthorizedToQueryWorkbasketException.class)
  public ResponseEntity<Object> handleNotAuthorizedOnWorkbasketException(
      NotAuthorizedToQueryWorkbasketException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.FORBIDDEN);
  }

  @ExceptionHandler(ServiceLevelViolationException.class)
  public ResponseEntity<Object> handleServiceLevelViolationException(
      ServiceLevelViolationException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.UNPROCESSABLE_CONTENT);
  }

  @ExceptionHandler(ClassificationNotFoundException.class)
  public ResponseEntity<Object> handleClassificationNotFoundException(
      ClassificationNotFoundException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(TaskCommentNotFoundException.class)
  public ResponseEntity<Object> handleTaskCommentNotFoundException(
      TaskCommentNotFoundException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(TaskNotFoundException.class)
  public ResponseEntity<Object> handleTaskNotFoundException(
      TaskNotFoundException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(UserNotFoundException.class)
  public ResponseEntity<Object> handleUserNotFoundException(
      UserNotFoundException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(WorkbasketNotFoundException.class)
  public ResponseEntity<Object> handleWorkbasketNotFoundException(
      WorkbasketNotFoundException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(TaskHistoryEventNotFoundException.class)
  public ResponseEntity<Object> handleKadaiHistoryEventNotFoundException(
      TaskHistoryEventNotFoundException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(WorkbasketHistoryEventNotFoundException.class)
  public ResponseEntity<Object> handleKadaiHistoryEventNotFoundException(
      WorkbasketHistoryEventNotFoundException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(ClassificationHistoryEventNotFoundException.class)
  public ResponseEntity<Object> handleKadaiHistoryEventNotFoundException(
      ClassificationHistoryEventNotFoundException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(AttachmentPersistenceException.class)
  public ResponseEntity<Object> handleAttachmentPersistenceException(
      AttachmentPersistenceException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.CONFLICT);
  }

  @ExceptionHandler(ClassificationAlreadyExistException.class)
  public ResponseEntity<Object> handleClassificationAlreadyExistException(
      ClassificationAlreadyExistException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.CONFLICT);
  }

  @ExceptionHandler(ConcurrencyException.class)
  public ResponseEntity<Object> handleConcurrencyException(
      ConcurrencyException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.CONFLICT);
  }

  @ExceptionHandler(TaskAlreadyExistException.class)
  public ResponseEntity<Object> handleTaskAlreadyExistException(
      TaskAlreadyExistException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.CONFLICT);
  }

  @ExceptionHandler(UserAlreadyExistException.class)
  public ResponseEntity<Object> handleUserAlreadyExistException(
      UserAlreadyExistException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.CONFLICT);
  }

  @ExceptionHandler(WorkbasketAccessItemAlreadyExistException.class)
  public ResponseEntity<Object> handleWorkbasketAccessItemAlreadyExistException(
      WorkbasketAccessItemAlreadyExistException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.CONFLICT);
  }

  @ExceptionHandler(WorkbasketAlreadyExistException.class)
  public ResponseEntity<Object> handleWorkbasketAlreadyExistException(
      WorkbasketAlreadyExistException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.CONFLICT);
  }

  @ExceptionHandler(WorkbasketMarkedForDeletionException.class)
  public ResponseEntity<Object> handleWorkbasketMarkedForDeletionException(
      WorkbasketMarkedForDeletionException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.CONFLICT);
  }

  @ExceptionHandler(ClassificationInUseException.class)
  public ResponseEntity<Object> handleClassificationInUseException(
      ClassificationInUseException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.LOCKED);
  }

  @ExceptionHandler(WorkbasketInUseException.class)
  public ResponseEntity<Object> handleWorkbasketInUseException(
      WorkbasketInUseException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.LOCKED);
  }

  @ExceptionHandler(AutocommitFailedException.class)
  public ResponseEntity<Object> handleAutocommitFailedException(
      AutocommitFailedException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.INTERNAL_SERVER_ERROR);
  }

  @ExceptionHandler(ConnectionNotSetException.class)
  public ResponseEntity<Object> handleConnectionNotSetException(
      ConnectionNotSetException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.INTERNAL_SERVER_ERROR);
  }

  @ExceptionHandler(SystemException.class)
  public ResponseEntity<Object> handleSystemException(SystemException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.INTERNAL_SERVER_ERROR);
  }

  @ExceptionHandler(UnsupportedDatabaseException.class)
  public ResponseEntity<Object> handleUnsupportedDatabaseException(
      UnsupportedDatabaseException ex, WebRequest req) {
    return handle(ex.getErrorCode(), ex, req, HttpStatus.INTERNAL_SERVER_ERROR);
  }

  @Override
  protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
      @NonNull MaxUploadSizeExceededException ex,
      @NonNull HttpHeaders headers,
      @NonNull HttpStatusCode status,
      @NonNull WebRequest req) {
    return handle(
        ErrorCode.of(ERROR_KEY_PAYLOAD),
        ex,
        req,
        HttpStatus.CONTENT_TOO_LARGE,
        "The upload exceeds the maximum size.");
  }

  @ExceptionHandler(BeanInstantiationException.class)
  protected ResponseEntity<Object> handleBeanInstantiationException(
      BeanInstantiationException ex, WebRequest req) {
    return ex.getCause() instanceof InvalidArgumentException cause
        ? handleInvalidArgumentException(cause, req)
        : handle(null, ex, req, HttpStatus.INTERNAL_SERVER_ERROR);
  }

  @ExceptionHandler(Exception.class)
  protected ResponseEntity<Object> handleGeneralException(Exception ex, WebRequest req) {
    return handle(ErrorCode.of(ERROR_KEY_UNKNOWN_ERROR), ex, req, HttpStatus.INTERNAL_SERVER_ERROR);
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex,
      @NonNull HttpHeaders headers,
      @NonNull HttpStatusCode status,
      @NonNull WebRequest request) {

    List<FieldError> fieldErrors = ex.getBindingResult().getFieldErrors();
    // the fields of a request body are not query parameters
    if (!fieldErrors.isEmpty() && ex.getParameter().hasParameterAnnotation(RequestBody.class)) {
      String names = quote(fieldErrors.stream().map(FieldError::getField));
      return handle(
          null, ex, request, HttpStatus.BAD_REQUEST, "Invalid request body field(s): " + names);
    }
    List<MalformedQueryParameter> wrongQueryParameters =
        fieldErrors.stream()
            .map(this::extractMalformedQueryParameters)
            .flatMap(Collection::stream)
            .toList();

    return handleMalformedQueryParameters(wrongQueryParameters, ex, request);
  }

  @Override
  protected ResponseEntity<Object> handleTypeMismatch(
      @NonNull TypeMismatchException ex,
      @NonNull HttpHeaders headers,
      @NonNull HttpStatusCode status,
      @NonNull WebRequest request) {
    if (ex instanceof MethodArgumentTypeMismatchException mismatch
        && mismatch.getParameter().hasParameterAnnotation(RequestParam.class)) {
      return handleMalformedQueryParameters(
          extractMalformedQueryParameters(mismatch.getName(), mismatch), ex, request);
    }
    return super.handleTypeMismatch(ex, headers, status, request);
  }

  private ResponseEntity<Object> handleMalformedQueryParameters(
      List<MalformedQueryParameter> wrongQueryParameters, Exception ex, WebRequest req) {
    // without a wrong query parameter, the exception represents something else
    if (wrongQueryParameters.isEmpty()) {
      return handle(null, ex, req, HttpStatus.BAD_REQUEST);
    }

    ErrorCode errorCode =
        ErrorCode.of(
            ERROR_KEY_QUERY_MALFORMED,
            Map.of(
                "malformedQueryParameters",
                wrongQueryParameters.toArray(MalformedQueryParameter[]::new)));
    String names =
        quote(wrongQueryParameters.stream().map(MalformedQueryParameter::getQueryParameter));

    return handle(
        errorCode, ex, req, HttpStatus.BAD_REQUEST, "Malformed query parameter(s): " + names);
  }

  private String quote(Stream<String> names) {
    return names.distinct().map(name -> "'" + name + "'").collect(Collectors.joining(", "));
  }

  private ResponseEntity<Object> handle(
      ErrorCode errorCode, Throwable ex, WebRequest req, HttpStatus status) {
    return respond(new ExceptionRepresentationModel(errorCode, status, ex, req), ex, status);
  }

  private ResponseEntity<Object> handle(
      ErrorCode errorCode, Throwable ex, WebRequest req, HttpStatus status, String message) {
    return respond(
        new ExceptionRepresentationModel(errorCode, status, ex, req).withMessage(message),
        ex,
        status);
  }

  private ResponseEntity<Object> respond(
      ExceptionRepresentationModel errorData, Throwable ex, HttpStatus status) {
    switch (status.series()) {
      case CLIENT_ERROR -> {
        String logMessage =
            String.format("Exception thrown during processing of rest request: %s", errorData);
        // the log has to keep what the response leaves out
        if (errorData.getException() == null || ex.getCause() != null) {
          logger.warn(logMessage, ex);
        } else {
          logger.warn(logMessage);
        }
      }
      case SERVER_ERROR ->
          logger.error(
              String.format("Error occurred during processing of rest request: %s", errorData), ex);
      default ->
          logger.warn(
              String.format("Something occurred during processing of rest request: %s", errorData));
    }

    // server errors are logged with all details above, but their response must not reveal
    // internal details such as SQL statements, driver messages or method signatures
    return ResponseEntity.status(status)
        .body(status.is5xxServerError() ? errorData.withoutExceptionDetails() : errorData);
  }

  private List<MalformedQueryParameter> extractMalformedQueryParameters(FieldError fieldError) {
    if (fieldError.contains(TypeMismatchException.class)) {
      return extractMalformedQueryParameters(
          fieldError.getField(), fieldError.unwrap(TypeMismatchException.class));
    }
    return List.of(
        new MalformedQueryParameter(
            fieldError.getField(), String.valueOf(fieldError.getRejectedValue()), List.of()));
  }

  private List<MalformedQueryParameter> extractMalformedQueryParameters(
      String queryParameter, TypeMismatchException ex) {
    // the innermost conversion failure names the element of a list or array which was rejected
    Optional<ConversionFailedException> failedConversion =
        Stream.iterate(ex.getCause(), Objects::nonNull, Throwable::getCause)
            .filter(ConversionFailedException.class::isInstance)
            .map(ConversionFailedException.class::cast)
            .reduce((outer, inner) -> inner);

    // the redundancy below exists because we want to keep the enums sorted by their ordinal
    // value for the error output and want to use the contains performance boost of a HashSet.
    List<String> enumConstants =
        failedConversion
            .map(failure -> failure.getTargetType().getType())
            .filter(Class::isEnum)
            .map(type ->
                Arrays.stream(type.getEnumConstants())
                    .map(Enum.class::cast)
                    .map(Enum::name)
                    .toList())
            .orElseGet(List::of);
    if (!enumConstants.isEmpty()) {
      Set<String> enumConstantSet = new HashSet<>(enumConstants);
      List<MalformedQueryParameter> unknownConstants =
          getRejectedValues(ex.getValue())
              .filter(not(enumConstantSet::contains))
              .map(value -> new MalformedQueryParameter(queryParameter, value, enumConstants))
              .toList();
      if (!unknownConstants.isEmpty()) {
        return unknownConstants;
      }
    }

    String actualValue =
        getRejectedValues(
                failedConversion.map(ConversionFailedException::getValue).orElseGet(ex::getValue))
            .collect(Collectors.joining(","));
    return List.of(new MalformedQueryParameter(queryParameter, actualValue, enumConstants));
  }

  private Stream<String> getRejectedValues(Object value) {
    if (value instanceof Object[] values) {
      return Arrays.stream(values).map(Objects::toString);
    }
    return Stream.of(value).map(Objects::toString);
  }

  public static class MalformedQueryParameter implements Serializable {
    private final String queryParameter;
    private final String actualValue;
    private final Collection<String> expectedValues;

    MalformedQueryParameter(
        String queryParameter, String actualValue, Collection<String> expectedValues) {
      this.queryParameter = queryParameter;
      this.actualValue = actualValue;
      this.expectedValues = expectedValues;
    }

    @SuppressWarnings("unused")
    public String getActualValue() {
      return actualValue;
    }

    @SuppressWarnings("unused")
    public Collection<String> getExpectedValues() {
      return expectedValues;
    }

    @SuppressWarnings("unused")
    public String getQueryParameter() {
      return queryParameter;
    }
  }
}
