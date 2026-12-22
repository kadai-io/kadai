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

import io.kadai.task.api.models.ObjectReference;
import java.beans.PropertyEditorSupport;
import java.net.URLDecoder;
import java.util.Objects;
import java.util.stream.Stream;
import tools.jackson.databind.json.JsonMapper;

public class JsonPropertyEditor extends PropertyEditorSupport {

  private final JsonMapper jsonMapper;
  private final Class<?> requiredType;

  public JsonPropertyEditor(JsonMapper jsonMapper, Class<?> requiredType) {
    this.jsonMapper = jsonMapper;
    this.requiredType = requiredType;
  }

  @Override
  public void setAsText(String text) throws IllegalArgumentException {
    if (text != null && !text.isEmpty()) {
      try {
        Object value = jsonMapper.readValue(URLDecoder.decode(text, "UTF-8"), requiredType);
        // e.g. "null" or "{}" can be read but not used in a query
        if (value == null || isEmptyObjectReference(value)) {
          throw new IllegalArgumentException("The value contains nothing to filter by: " + text);
        }
        setValue(value);
      } catch (Exception e) {
        throw new IllegalArgumentException(e);
      }
    }
  }

  private static boolean isEmptyObjectReference(Object value) {
    return value instanceof ObjectReference reference
        && Stream.of(
                reference.getCompany(),
                reference.getSystem(),
                reference.getSystemInstance(),
                reference.getType(),
                reference.getValue())
            .allMatch(Objects::isNull);
  }
}
