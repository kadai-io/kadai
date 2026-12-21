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

import { asUrlQueryString } from './query-parameters-v2';
import { describe, expect, it } from 'vitest';

describe('asUrlQueryString', () => {
  it('should create a empty query', () => {
    expect(asUrlQueryString({})).toBe('');
  });

  it('should create a query string with one argument', () => {
    expect(asUrlQueryString({ foo: 'bar' })).toBe('?foo=bar');
  });

  it('should create a query string with multiple argument', () => {
    expect(asUrlQueryString({ foo1: 'bar1', foo2: 'bar2' })).toBe('?foo1=bar1&foo2=bar2');
  });

  it('should expand any array argument', () => {
    expect(asUrlQueryString({ foo: ['bar1', 'bar2'] })).toBe('?foo=bar1&foo=bar2');
  });

  it('should skip undefined values', () => {
    expect(asUrlQueryString({ foo: 'bar', foo1: undefined })).toBe('?foo=bar');
  });

  it('should skip undefined values in array', () => {
    expect(asUrlQueryString({ foo: ['bar1', undefined, 'bar2'] })).toBe('?foo=bar1&foo=bar2');
  });

  it('should encode values, so that they cannot add parameters, end the query or be changed', () => {
    expect(asUrlQueryString({ foo: 'a&b=c' })).toBe('?foo=a%26b%3Dc');
    expect(asUrlQueryString({ foo: 'a#b' })).toBe('?foo=a%23b');
    expect(asUrlQueryString({ foo: 'a+b' })).toBe('?foo=a%2Bb');
    expect(asUrlQueryString({ foo: '100%' })).toBe('?foo=100%25');
    expect(asUrlQueryString({ foo: '../a/b' })).toBe('?foo=..%2Fa%2Fb');
    expect(asUrlQueryString({ foo: 'a b' })).toBe('?foo=a%20b');
  });

  it.each(['a&b=c', 'a#b', 'a+b', '100%', '%2B', '../a/b', 'a b', 'ä€', 'a\'b"c'])(
    'should send %j as exactly one unchanged value',
    (value) => {
      const query = new URLSearchParams(
        new URL(`http://localhost/path${asUrlQueryString({ foo: value, bar: 'x' })}`).search
      );

      expect([...query.keys()]).toEqual(['foo', 'bar']);
      expect(query.get('foo')).toBe(value);
      expect(query.get('bar')).toBe('x');
    }
  );

  it('should encode every value of an array', () => {
    expect(asUrlQueryString({ foo: ['a&b', 'c+d', 'e#f'] })).toBe('?foo=a%26b&foo=c%2Bd&foo=e%23f');
  });

  it('should encode keys', () => {
    expect(asUrlQueryString({ 'a&b=c#d': 'bar' })).toBe('?a%26b%3Dc%23d=bar');
  });

  it('should encode an object once as JSON', () => {
    expect(asUrlQueryString({ foo: { a: '&', b: 1 } })).toBe('?foo=%7B%22a%22%3A%22%26%22%2C%22b%22%3A1%7D');
  });

  it('should convert numbers and booleans to text', () => {
    expect(asUrlQueryString({ page: 2, 'is-reopened': true })).toBe('?page=2&is-reopened=true');
  });
});
