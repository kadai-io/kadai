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

import java.util.function.Function;

/**
 * What a {@linkplain FieldLimit} declares about its field, apart from the name of the column.
 *
 * @param entity the name of the entity as the API calls it
 * @param table the database table the field is stored in
 * @param field the name of the field as the API calls it, or null if it follows from the column
 * @param maxLength the length of the column
 * @param getter extracts the value of the field
 * @param <T> the type of the object holding the field
 */
public record FieldLimitSpec<T>(
    String entity, String table, String field, int maxLength, Function<T, String> getter) {}
