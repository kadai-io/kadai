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

package io.kadai.task.internal;

import io.kadai.common.internal.FieldLimit;
import io.kadai.task.api.models.ObjectReference;
import java.util.function.Function;

/** The limits of the fields of secondary object references that clients can set. */
public enum ObjectReferenceFieldLimit implements FieldLimit<ObjectReference> {
  ID(40, ObjectReference::getId),
  COMPANY(32, ObjectReference::getCompany),
  SYSTEM(32, ObjectReference::getSystem),
  SYSTEM_INSTANCE(32, ObjectReference::getSystemInstance),
  TYPE(32, ObjectReference::getType),
  VALUE(128, ObjectReference::getValue);

  private final int maxLength;
  private final Function<ObjectReference, String> getter;

  ObjectReferenceFieldLimit(int maxLength, Function<ObjectReference, String> getter) {
    this.maxLength = maxLength;
    this.getter = getter;
  }

  @Override
  public String entity() {
    return "ObjectReference";
  }

  @Override
  public String table() {
    return "OBJECT_REFERENCE";
  }

  @Override
  public int maxLength() {
    return maxLength;
  }

  @Override
  public String getValue(ObjectReference object) {
    return getter.apply(object);
  }
}
