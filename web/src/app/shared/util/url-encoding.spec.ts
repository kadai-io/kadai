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

import { describe, expect, it } from 'vitest';
import { encodePathSegment } from './url-encoding';

describe('encodePathSegment', () => {
  it('should leave a plain segment unchanged', () => {
    expect(encodePathSegment('task-123')).toBe('task-123');
  });

  it('should encode the colon of a KADAI ID', () => {
    expect(encodePathSegment('TKI:000000000000000000000000000000000001')).toBe(
      'TKI%3A000000000000000000000000000000000001'
    );
  });

  it.each([
    ['/', '%2F'],
    ['../claim', '..%2Fclaim'],
    ['..\\claim', '..%5Cclaim'],
    ['a&b=c', 'a%26b%3Dc'],
    ['a#b', 'a%23b'],
    ['a?b', 'a%3Fb'],
    ['a;b', 'a%3Bb'],
    ['a+b', 'a%2Bb'],
    ['100%', '100%25'],
    ['%2F', '%252F'],
    ['a b', 'a%20b']
  ])('should encode %j as %s', (segment, encoded) => {
    expect(encodePathSegment(segment)).toBe(encoded);
  });

  it.each(['/', '../claim', '..%2Fclaim', 'a&b=c', 'a#b', 'a?b', 'a+b', '100%', 'a;b', '\\'])(
    'should keep %j inside a single segment of the request path',
    (segment) => {
      const url = new URL(`http://localhost/kadai/api/v1/tasks/${encodePathSegment(segment)}/claim`);

      expect(url.pathname.split('/')).toHaveLength(7);
      expect(url.pathname.endsWith('/claim')).toBe(true);
      expect(url.search).toBe('');
      expect(url.hash).toBe('');
      expect(decodeURIComponent(url.pathname.split('/')[5])).toBe(segment);
    }
  );

  it.each(['.', '..'])('should reject %j, which browsers resolve as a relative path', (segment) => {
    expect(() => encodePathSegment(segment)).toThrowError(
      `'${segment}' cannot be used as a segment of a REST URL path.`
    );
  });

  it.each(['...', '..a', 'a..', 'a.b', '.hidden'])('should accept %j, which is not a relative path', (segment) => {
    expect(encodePathSegment(segment)).toBe(segment);
  });
});
