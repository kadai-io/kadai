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
 * Builds a query string (including the leading '?', or '' if there is nothing to send) from the given parameters.
 * Keys and values are percent-encoded here, so callers must pass them unencoded: a value like 'a&b=c#d+e%' is sent as
 * one value and neither adds a parameter, nor cuts off the URL, nor is a '+' read as a space. Arrays are sent as a
 * repeated parameter and objects as JSON. Parameters without a (truthy) value and undefined array items are skipped.
 */
export function asUrlQueryString(params: Object): string {
  let query = '';

  for (const [key, value] of Object.entries(params)) {
    if (value) {
      let values: any[] = value instanceof Array ? value : [value];
      values
        .filter((v) => v !== undefined)
        .forEach((v) => (query += (query ? '&' : '?') + `${encodeURIComponent(key)}=${convertValue(v)}`));
    }
  }
  return query;
}

function convertValue(value: any) {
  return encodeURIComponent(value instanceof Object ? JSON.stringify(value) : String(value));
}
