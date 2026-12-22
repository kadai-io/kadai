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
import io.kadai.task.api.models.AttachmentSummary;
import io.kadai.task.api.models.ObjectReference;
import java.util.Optional;
import java.util.function.Function;

/** The limits of the fields of attachments that clients can set, including the object reference. */
public enum AttachmentFieldLimit implements FieldLimit<AttachmentSummary> {
  ID(40, AttachmentSummary::getId),
  CHANNEL(64, AttachmentSummary::getChannel),
  REF_COMPANY("objectReference.company", 32, objectReference(ObjectReference::getCompany)),
  REF_SYSTEM("objectReference.system", 32, objectReference(ObjectReference::getSystem)),
  REF_INSTANCE(
      "objectReference.systemInstance", 32, objectReference(ObjectReference::getSystemInstance)),
  REF_TYPE("objectReference.type", 32, objectReference(ObjectReference::getType)),
  REF_VALUE("objectReference.value", 128, objectReference(ObjectReference::getValue));

  private final String field;
  private final int maxLength;
  private final Function<AttachmentSummary, String> getter;

  AttachmentFieldLimit(int maxLength, Function<AttachmentSummary, String> getter) {
    this(null, maxLength, getter);
  }

  AttachmentFieldLimit(String field, int maxLength, Function<AttachmentSummary, String> getter) {
    this.field = field;
    this.maxLength = maxLength;
    this.getter = getter;
  }

  @Override
  public String entity() {
    return "Attachment";
  }

  @Override
  public String table() {
    return "ATTACHMENT";
  }

  @Override
  public String field() {
    return field != null ? field : FieldLimit.super.field();
  }

  @Override
  public int maxLength() {
    return maxLength;
  }

  @Override
  public String getValue(AttachmentSummary object) {
    return getter.apply(object);
  }

  private static Function<AttachmentSummary, String> objectReference(
      Function<ObjectReference, String> getter) {
    return attachment ->
        Optional.ofNullable(attachment.getObjectReference()).map(getter).orElse(null);
  }
}
