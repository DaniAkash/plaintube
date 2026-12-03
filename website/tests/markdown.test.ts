import { beforeAll, describe, expect, test } from 'bun:test';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { MARKDOWN_PAGES } from '../src/data/pages.ts';
import { SITE_URL } from '../src/data/links.ts';
import { DOWNLOAD_URL, type ReleaseState } from '../src/data/release.ts';
import { attributes, buildSite, readPage, textOf } from './built-site.ts';

const STATES: ReleaseState[] = ['coming-soon', 'released'];
const sites: Record<ReleaseState, string> = { 'coming-soon': '', released: '' };

beforeAll(() => {
  for (const state of STATES) sites[state] = buildSite(state);
}, 240_000);

const letters = (text: string) => text.replace(/[\s`*]+/g, '');
const fileFor = (path: string) => (path === '/' ? 'index.html' : `${path.slice(1)}.html`);

/** Other sites the texts may link to. A new one has to be added here on purpose. */
const KNOWN_SITES = [
  'https://cli.github.com/',
  'https://daniakash.com',
  'https://developer.android.com/',
  'https://github.com/DaniAkash',
  'https://keepachangelog.com/',
  'https://semver.org/',
  'https://support.google.com/android/',
  'https://www.youtube.com/t/terms',
  'http://www.google.com/policies/privacy',
];

function expectLinksToResolve(site: string, markdown: string): void {
  const links = [...markdown.matchAll(/\]\(([^)\s]+)\)/g)].map(([, href = '']) => href);
  expect(links.length).toBeGreaterThan(0);
  for (const href of links) {
    if (!href.startsWith(SITE_URL)) {
      expect(KNOWN_SITES.some((known) => href.startsWith(known)), href).toBe(true);
      continue;
    }
    const { pathname, hash } = new URL(href);
    const file = /\.[a-z]+$/.test(pathname) ? pathname.slice(1) : fileFor(pathname);
    expect(existsSync(join(site, file)), href).toBe(true);
    if (hash) expect(attributes(readPage(site, file), '[id]', 'id'), href).toContain(hash.slice(1));
  }
}

describe.each(STATES)('%s', (state) => {
  test.each(['index', 'install'])('%s.md has all the text of its page and nothing else', (name) => {
    const main = /<main[^>]*>.*<\/main>/s.exec(readPage(sites[state], `${name}.html`))?.[0] ?? '';
    const drawings = '.demo, .drawn, .crumbs, button, dialog, svg, [aria-hidden="true"]';
    const text = new HTMLRewriter().on(drawings, { element: (element) => void element.remove() }).transform(main);
    const markdown = readPage(sites[state], `${name}.md`)
      .replace(/^(#+|-|\d+\.) /gm, '')
      .replace(/\[([^\]]+)\]\([^)]+\)/g, '$1');
    expect(letters(markdown)).toBe(letters(textOf(text)));
  });

  test.each(MARKDOWN_PAGES.map(({ markdown }) => markdown))('every link in %s resolves', (path) => {
    expectLinksToResolve(sites[state], readPage(sites[state], path));
  });

  test('the download is named only once it exists', () => {
    for (const path of ['/index.md', '/install.md']) {
      expect(readPage(sites[state], path).includes(DOWNLOAD_URL), path).toBe(state === 'released');
    }
  });
});

test.each(['PRIVACY', 'TERMS', 'CHANGELOG'])('the copy of %s.md is the file itself', (name) => {
  const file = readFileSync(join(import.meta.dir, '../..', `${name}.md`), 'utf8');
  expect(readPage(sites.released, `${name.toLowerCase()}.md`)).toBe(file);
});

test('each page points to its Markdown copy, and the copy names the page as the original', () => {
  const headers = readPage(sites.released, '_headers');
  expect(headers).toContain('/*.md\n  Content-Type: text/markdown; charset=utf-8\n');
  expect(MARKDOWN_PAGES).toHaveLength(5);
  for (const { path, markdown } of MARKDOWN_PAGES) {
    const page = readPage(sites.released, fileFor(path));
    expect(attributes(page, 'link[rel=alternate][type="text/markdown"]', 'href')).toEqual([markdown]);
    expect(headers).toContain(`${markdown}\n  Link: <${SITE_URL}${path}>; rel="canonical"`);
  }
});
