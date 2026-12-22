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

package io.kadai.common.rest.models;

import io.kadai.common.api.exceptions.ErrorCode;
import io.kadai.common.api.exceptions.KadaiException;
import io.kadai.common.api.exceptions.KadaiRuntimeException;
import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.WebRequest;

/** This class holds error data. */
public class ExceptionRepresentationModel {

  /** The message of responses that must not reveal internal details, e.g. server errors. */
  public static final String INTERNAL_ERROR_MESSAGE =
      "An internal error occurred. Details have been logged on the server.";

  /** The message of responses for exceptions whose own message is not written for clients. */
  public static final String GENERIC_ERROR_MESSAGE = "The request could not be processed.";

  private final ErrorCode error;
  private final int status;
  private final String exception;
  private final String message;
  private String path;

  /**
   * Creates the error data of an exception. The class and the message of the exception are only
   * copied for KADAI's own exceptions. Those of the JDK or of libraries can reveal internals such
   * as Java method signatures.
   *
   * @param errorCode the error code, may be null
   * @param stat the status of the response
   * @param ex the exception
   * @param req the request during which the exception occurred
   */
  public ExceptionRepresentationModel(
      ErrorCode errorCode, HttpStatus stat, Throwable ex, WebRequest req) {
    this.error = errorCode;
    this.status = stat.value();
    if (ex instanceof KadaiException || ex instanceof KadaiRuntimeException) {
      this.exception = ex.getClass().getName();
      this.message = ex.getMessage();
    } else {
      this.exception = null;
      this.message = GENERIC_ERROR_MESSAGE;
    }
    this.path = req.getDescription(false);
    if (this.path.startsWith("uri=")) {
      this.path = this.path.substring(4);
    }
  }

  private ExceptionRepresentationModel(
      ErrorCode error, int status, String exception, String message, String path) {
    this.error = error;
    this.status = status;
    this.exception = exception;
    this.message = message;
    this.path = path;
  }

  /**
   * Returns a copy of this model without the details of the exception, i.e. without its class and
   * with a generic message. Use it for responses that must not reveal internal details such as SQL
   * statements, driver messages or method signatures.
   *
   * @return a copy without exception details
   */
  public ExceptionRepresentationModel withoutExceptionDetails() {
    return new ExceptionRepresentationModel(error, status, null, INTERNAL_ERROR_MESSAGE, path);
  }

  /**
   * Returns a copy of this model with the given message.
   *
   * @param newMessage a message which is written for clients
   * @return a copy with the message
   */
  public ExceptionRepresentationModel withMessage(String newMessage) {
    return new ExceptionRepresentationModel(error, status, exception, newMessage, path);
  }

  public ErrorCode getError() {
    return error;
  }

  public int getStatus() {
    return status;
  }

  public String getException() {
    return exception;
  }

  public String getMessage() {
    return message;
  }

  public String getPath() {
    return path;
  }

  @Override
  public String toString() {
    return "ExceptionRepresentationModel [error="
        + error
        + ", status="
        + status
        + ", exception="
        + exception
        + ", message="
        + message
        + ", path="
        + path
        + "]";
  }
}
