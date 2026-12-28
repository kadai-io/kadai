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

import java.io.Serializable;
import java.util.Map;

/** This exception is thrown when a method is called with an invalid argument. */
public class InvalidArgumentException extends KadaiRuntimeException {

  public static final String ERROR_KEY = "INVALID_ARGUMENT";

  public InvalidArgumentException(String msg) {
    this(msg, null);
  }

  public InvalidArgumentException(String msg, Throwable cause) {
    super(msg, ErrorCode.of(ERROR_KEY), cause);
  }

  /**
   * Creates an InvalidArgumentException whose {@linkplain ErrorCode} carries message variables.
   *
   * @param msg the message
   * @param messageVariables the message variables of the {@linkplain ErrorCode}
   * @param cause the cause, may be null
   */
  protected InvalidArgumentException(
      String msg, Map<String, Serializable> messageVariables, Throwable cause) {
    super(msg, ErrorCode.of(ERROR_KEY, messageVariables), cause);
  }
}
