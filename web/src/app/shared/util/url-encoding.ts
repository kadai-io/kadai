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

/**
 * Encodes a value, usually an ID taken from the route or from user input, as exactly one segment of a REST URL path.
 *
 * '/', '?', '#', '%' and every other delimiter are percent-encoded, so the value can neither start a new path segment
 * nor a query or fragment. A segment that consists only of dots ('.' or '..') is rejected: browsers resolve it as a
 * relative reference, also when its dots are percent-encoded, so it would send the request to a different REST path.
 * No real ID looks like that.
 *
 * Use it for every value that is put into the path of a REST URL, and {@link asUrlQueryString} for the query.
 */
export function encodePathSegment(segment: string): string {
  if (segment === '.' || segment === '..') {
    throw new Error(`'${segment}' cannot be used as a segment of a REST URL path.`);
  }
  return encodeURIComponent(segment);
}
