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

import { readdirSync, readFileSync } from 'node:fs';
import { afterEach, describe, expect, it } from 'vitest';
import { parseSvg } from './svg-sanitizer';

const SVG = 'xmlns="http://www.w3.org/2000/svg"';
const XLINK = 'xmlns:xlink="http://www.w3.org/1999/xlink"';
const XHTML = 'xmlns:h="http://www.w3.org/1999/xhtml"';

const svg = (content: string, attributes = '') => `<svg ${SVG} ${XLINK} ${XHTML} ${attributes}>${content}</svg>`;

/** Script that records that it ran: inline handlers see the page's document, but not necessarily the test's window. */
const run = (what: string) => `document.title += '${what},'`;

/** All attributes of an element and its descendants, as "element@attribute=value". */
const attributesOf = (element: Element) =>
  [element, ...Array.from(element.querySelectorAll('*'))].flatMap((e) =>
    Array.from(e.attributes).map((a) => `${e.localName}@${a.name}=${a.value}`)
  );

const iconsDirectory = 'src/assets/icons';
const iconFiles = (directory = iconsDirectory): string[] =>
  readdirSync(directory, { withFileTypes: true }).flatMap((entry) => {
    const path = `${directory}/${entry.name}`;
    if (entry.isDirectory()) return iconFiles(path);
    return entry.name.endsWith('.svg') ? [path] : [];
  });

describe('parseSvg', () => {
  afterEach(() => {
    document.body.replaceChildren();
    document.title = '';
  });

  describe('invalid input', () => {
    it.each([
      ['empty text', ''],
      ['malformed xml', svg('<path>')],
      ['a different root element', '<div>not an icon</div>'],
      ['an svg without the svg namespace', '<svg viewBox="0 0 1 1"><path d="M0 0" /></svg>'],
      ['markup next to the svg', `<img src="x" onerror="${run('img')}" />${svg('<path />')}`],
      ['an svg inside another document', `<html xmlns="http://www.w3.org/1999/xhtml">${svg('<path />')}</html>`]
    ])('should return null for %s', (_name, markup) => {
      expect(parseSvg(markup)).toBeNull();
    });
  });

  it('should accept whitespace around the document', () => {
    const icon = parseSvg(`\n  <?xml version="1.0" encoding="UTF-8"?>\n${svg('<path />')}\n`);

    expect(icon?.localName).toBe('svg');
  });

  describe('elements', () => {
    it.each([
      ['script', `<script>${run('script')}</script>`],
      ['foreignObject', '<foreignObject><h:div>text</h:div></foreignObject>'],
      ['html element', '<h:img src="https://example.com/x.png" />'],
      ['html script', `<h:script>${run('html script')}</h:script>`],
      ['html iframe', '<h:iframe src="https://example.com" />']
    ])('should remove a %s', (_name, element) => {
      const icon = parseSvg(svg(`<path d="M0 0" />${element}<circle r="1" />`));

      expect(Array.from(icon!.children).map((e) => e.localName)).toEqual(['path', 'circle']);
    });

    it('should remove the content of a removed element', () => {
      const icon = parseSvg(svg('<foreignObject><g><circle r="1" /></g></foreignObject><rect />'));

      expect(Array.from(icon!.querySelectorAll('*')).map((e) => e.localName)).toEqual(['rect']);
    });

    it.each([
      ['href', 'href'],
      ['xlink:href', 'xlink:href'],
      ['onclick', 'onclick']
    ])('should remove an animation that sets %s', (_name, attributeName) => {
      const icon = parseSvg(
        svg(
          `<a href="#a"><animate attributeName=" ${attributeName.toUpperCase()} " values="javascript:${run('smil')}" />` +
            `<set attributeName="${attributeName}" to="javascript:${run('smil')}" /><path /></a>`
        )
      );

      expect(Array.from(icon!.querySelectorAll('*')).map((e) => e.localName)).toEqual(['a', 'path']);
    });

    it('should keep an animation that sets other attributes', () => {
      const icon = parseSvg(
        svg(
          '<circle r="1"><animate attributeName="r" from="1" to="2" dur="1s" /><set attributeName="fill" to="red" />' +
            '<animateTransform attributeName="transform" type="rotate" from="0" to="360" dur="1s" /></circle>' +
            '<animate />'
        )
      );

      expect(Array.from(icon!.querySelectorAll('*')).map((e) => e.localName)).toEqual([
        'circle',
        'animate',
        'set',
        'animateTransform',
        'animate'
      ]);
    });
  });

  describe('attributes', () => {
    it('should remove event handlers, also on the root and on animations', () => {
      const icon = parseSvg(
        svg(
          '<g onclick="x()"><animate onbegin="x()" onend="x()" attributeName="r" /><path onmouseover="x()" ONLOAD="x()" d="M0 0" /></g>',
          'onload="x()" viewBox="0 0 1 1"'
        )
      );

      expect(attributesOf(icon!).filter((a) => /@on/i.test(a))).toEqual([]);
      expect(attributesOf(icon!)).toContain('svg@viewBox=0 0 1 1');
      expect(attributesOf(icon!)).toContain('path@d=M0 0');
      expect(attributesOf(icon!)).toContain('animate@attributeName=r');
    });

    it.each([
      ['javascript:', `javascript:${run('link')}`],
      ['javascript: in mixed case with spaces', `  JaVaScRiPt:${run('link')}`],
      ['javascript: with a tab', `java&#9;script:${run('link')}`],
      ['an external url', 'https://example.com/icon.svg#id'],
      ['a protocol-relative url', '//example.com/icon.svg#id'],
      ['a relative url', 'other.svg#id'],
      ['a data url that is not an image', 'data:text/html,&lt;script&gt;alert(1)&lt;/script&gt;'],
      ['an empty value', '']
    ])('should remove an href with %s', (_name, value) => {
      ['href', 'xlink:href'].forEach((name) => {
        const icon = parseSvg(
          svg(`<a ${name}="${value}"><path /></a><use ${name}="${value}" /><image ${name}="${value}" />`)
        );

        expect(attributesOf(icon!).filter((a) => a.includes('href'))).toEqual([]);
      });
    });

    it('should remove ping and xml:base, which can send or resolve a local reference elsewhere', () => {
      const icon = parseSvg(
        svg(
          '<a href="#p" ping="https://example.com/ping" xml:base="https://example.com/" xml:lang="en"><path /></a>',
          'xml:space="preserve"'
        )
      );

      expect(attributesOf(icon!)).toContain('a@href=#p');
      expect(attributesOf(icon!)).toContain('a@xml:lang=en');
      expect(attributesOf(icon!)).toContain('svg@xml:space=preserve');
      expect(attributesOf(icon!).filter((a) => /ping|base/.test(a))).toEqual([]);
    });

    it('should remove an href with an unknown prefix', () => {
      const icon = parseSvg(
        svg(`<a x:href="javascript:${run('link')}" xmlns:x="http://www.w3.org/1999/xlink"><path /></a>`)
      );

      expect(attributesOf(icon!).filter((a) => a.includes('href'))).toEqual([]);
    });

    it('should keep local references', () => {
      const icon = parseSvg(
        svg('<defs><path id="p" d="M0 0" /></defs><use xlink:href="#p" /><use href=" #p" /><a href="#p"><path /></a>')
      );

      expect(attributesOf(icon!).filter((a) => a.includes('href'))).toEqual([
        'use@xlink:href=#p',
        'use@href= #p',
        'a@href=#p'
      ]);
    });

    it('should keep inline images on image elements only', () => {
      const data = 'data:image/svg+xml;base64,PHN2Zz48L3N2Zz4=';
      const icon = parseSvg(
        svg(
          `<image xlink:href="${data}" /><image href="DATA:IMAGE/png;base64,AA==" /><feImage href="${data}" />` +
            `<use href="${data}" /><a href="${data}" />`
        )
      );

      expect(attributesOf(icon!).filter((a) => a.includes('href'))).toEqual([
        `image@xlink:href=${data}`,
        'image@href=DATA:IMAGE/png;base64,AA==',
        `feImage@href=${data}`
      ]);
    });
  });

  describe('when inserted into the page', () => {
    const hostile = svg(
      `<script>${run('script')}</script>` +
        `<a href="javascript:${run('link')}" xlink:href="javascript:${run('link')}">` +
        `<rect width="10" height="10" onclick="${run('click')}" /></a>` +
        `<animate attributeName="x" dur="0.1s" onbegin="${run('begin')}" />` +
        `<foreignObject><h:iframe srcdoc="&lt;script&gt;${run('frame')}&lt;/script&gt;" /></foreignObject>`,
      `onload="${run('load')}" onclick="${run('root click')}"`
    );

    const insertAndClickEverything = (icon: Element) => {
      document.body.appendChild(document.importNode(icon, true));
      [document.body, ...Array.from(document.body.querySelectorAll('*'))].forEach((e) =>
        e.dispatchEvent(new MouseEvent('click'))
      );
    };

    it('should run the handlers of unsanitized markup (control for the test below)', () => {
      insertAndClickEverything(new DOMParser().parseFromString(hostile, 'image/svg+xml').documentElement);

      expect(document.title).toContain('click,');
    });

    // jsdom only runs inline event handlers; scripts, links, animations and iframes are covered by what is left.
    it('should leave nothing that runs in the sanitized markup', () => {
      insertAndClickEverything(parseSvg(hostile)!);

      expect(document.title).toBe('');
      expect(
        document.body.querySelectorAll('script, foreignObject, iframe, [onclick], [onload], [onbegin]')
      ).toHaveLength(0);
      expect(attributesOf(document.body).filter((a) => a.includes('href'))).toEqual([]);
    });
  });

  describe('existing icons', () => {
    const serialize = (element: Element) => new XMLSerializer().serializeToString(element);
    const unchanged = iconFiles().filter((file) => !file.endsWith('/logo.svg'));

    it('should find the icons', () => {
      expect(unchanged.length).toBeGreaterThan(10);
    });

    it.each(unchanged)('should not change %s', (file) => {
      const markup = readFileSync(file, 'utf8');
      const original = new DOMParser().parseFromString(markup, 'image/svg+xml').documentElement;

      expect(serialize(parseSvg(markup)!)).toBe(serialize(original));
    });

    it('should only drop the foreignObject and the external link from the logo', () => {
      const icon = parseSvg(readFileSync(`${iconsDirectory}/logo.svg`, 'utf8'))!;

      expect(icon.querySelector('foreignObject')).toBeNull();
      expect(icon.querySelector('a')?.hasAttribute('xlink:href')).toBe(false);
      expect(icon.querySelector('image')?.getAttribute('xlink:href')).toMatch(/^data:image\/svg\+xml;base64,/);
      expect(icon.querySelector('switch > text')?.textContent?.trim()).toBe('KADAI');
    });

    it('should show the logo label in the size of the foreignObject it replaces', () => {
      // The label of the logo is a <foreignObject> with a <text> fallback, which is all that is left after sanitizing.
      // A re-export from diagrams.net brings back a smaller fallback, so keep its size and position in sync (logo.svg).
      const label = parseSvg(readFileSync(`${iconsDirectory}/logo.svg`, 'utf8'))!.querySelector('switch > text')!;

      expect(label.getAttribute('font-size')).toBe('47px');
      expect(label.getAttribute('y')).toBe('49');
    });
  });
});
