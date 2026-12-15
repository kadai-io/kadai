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

const SVG_NAMESPACE = 'http://www.w3.org/2000/svg';

/** SVG elements that run script or embed foreign (HTML) content. */
const FORBIDDEN_ELEMENTS = new Set(['script', 'foreignobject']);

/** Elements that set an attribute at runtime (SMIL); they must not be able to set `href` or an event handler. */
const ANIMATION_ELEMENTS = new Set(['animate', 'set']);

/** Elements that display an image, so their `href` may be an inline `data:image/` URL. */
const IMAGE_ELEMENTS = new Set(['image', 'feimage']);

/**
 * Parses SVG markup in an inert document (nothing in it loads or runs) and removes everything that could run
 * script once the element is part of the page. Returns null if the markup is not a well-formed SVG document.
 *
 * Removed: all elements outside the SVG namespace, `<script>`, `<foreignObject>`, animations that target `href` or an
 * event handler, all `on*` attributes and every `href` / `xlink:href` that is neither a local reference (`#...`) nor,
 * on an image element, a `data:image/` URL.
 */
export function parseSvg(markup: string): SVGElement | null {
  const root: Element = new DOMParser().parseFromString(markup, 'image/svg+xml').documentElement;
  // A parse error yields a <parsererror> as root (Firefox) or inside the root (Chrome); markup around the <svg> is rejected.
  if (root.namespaceURI !== SVG_NAMESPACE || root.localName !== 'svg' || root.querySelector('parsererror')) {
    return null;
  }
  [root, ...Array.from(root.querySelectorAll('*'))].forEach((element) => {
    if (isForbidden(element)) {
      element.remove();
    } else {
      Array.from(element.attributes)
        .filter((attribute) => isForbiddenAttribute(element, attribute))
        .forEach((attribute) => element.removeAttributeNode(attribute));
    }
  });
  return root as SVGElement;
}

function isForbidden(element: Element): boolean {
  const name = element.localName.toLowerCase();
  return (
    element.namespaceURI !== SVG_NAMESPACE ||
    FORBIDDEN_ELEMENTS.has(name) ||
    (ANIMATION_ELEMENTS.has(name) && isUnsafeAnimationTarget(element.getAttribute('attributeName')))
  );
}

function isUnsafeAnimationTarget(attributeName: string | null): boolean {
  // Drop a namespace prefix such as in 'xlink:href'.
  const target = (attributeName ?? '').trim().toLowerCase().replace(/^.*:/, '');
  return target === 'href' || target.startsWith('on');
}

function isForbiddenAttribute(element: Element, attribute: Attr): boolean {
  const name = attribute.localName.toLowerCase();
  return name.startsWith('on') || (name === 'href' && !isSafeHref(element, attribute.value));
}

function isSafeHref(element: Element, value: string): boolean {
  const href = value.trim();
  return href.startsWith('#') || (IMAGE_ELEMENTS.has(element.localName.toLowerCase()) && /^data:image\//i.test(href));
}
