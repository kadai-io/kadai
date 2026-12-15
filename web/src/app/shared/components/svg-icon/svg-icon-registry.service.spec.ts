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

import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { SvgIconRegistryService } from './svg-icon-registry.service';

const SVG = 'xmlns="http://www.w3.org/2000/svg"';

describe('SvgIconRegistryService', () => {
  let service: SvgIconRegistryService;
  let http: HttpTestingController;

  const load = (url: string, markup: string): SVGElement | null | undefined => {
    let result: SVGElement | null | undefined;
    service.loadSvg(url).subscribe((svg) => (result = svg));
    http.expectOne(url).flush(markup);
    return result;
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(SvgIconRegistryService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    vi.restoreAllMocks();
  });

  it('should load an svg into the document of the application', () => {
    const svg = load('icon.svg', `<svg ${SVG} viewBox="0 0 1 1"><path d="M0 0" /></svg>`);

    expect(svg?.ownerDocument).toBe(document);
    expect(svg).toBeInstanceOf(SVGElement);
    expect(svg?.getAttribute('viewBox')).toBe('0 0 1 1');
    expect(svg?.querySelector('path')?.getAttribute('d')).toBe('M0 0');
  });

  it('should request an url only once', () => {
    const first = vi.fn();
    const second = vi.fn();

    service.loadSvg('icon.svg').subscribe(first);
    service.loadSvg('icon.svg').subscribe(second);
    http.expectOne('icon.svg').flush(`<svg ${SVG} />`);

    expect(first).toHaveBeenCalledTimes(1);
    expect(second).toHaveBeenCalledWith(first.mock.calls[0][0]);
    service.loadSvg('icon.svg').subscribe();
    http.expectNone('icon.svg');
  });

  it('should not parse the text as html in the document of the application', () => {
    const createElement = vi.spyOn(document, 'createElement');
    const svg = load('icon.svg', `<svg ${SVG}><path /></svg>`);

    expect(svg).not.toBeNull();
    expect(createElement).not.toHaveBeenCalled();
  });

  it('should remove script, event handlers and javascript links from an svg', () => {
    const svg = load(
      'icon.svg',
      `<svg ${SVG} onload="alert(1)"><script>alert(1)</script>` +
        `<a href="javascript:alert(1)"><rect onclick="alert(1)" width="1" height="1" /></a></svg>`
    );

    expect(svg?.querySelector('script')).toBeNull();
    expect(svg?.getAttribute('onload')).toBeNull();
    expect(svg?.querySelector('a')?.getAttribute('href')).toBeNull();
    expect(svg?.querySelector('rect')?.getAttribute('onclick')).toBeNull();
    expect(svg?.querySelector('rect')?.getAttribute('width')).toBe('1');
  });

  it('should not show an icon with markup around the svg and warn about it', () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => undefined);

    const svg = load('evil.svg', `<img src="x" onerror="alert(1)"><svg ${SVG}><path /></svg>`);

    expect(svg).toBeNull();
    expect(warn).toHaveBeenCalledWith(expect.stringContaining('evil.svg'));
  });
});
