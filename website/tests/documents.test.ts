import { beforeAll, describe, expect, test } from 'bun:test';
import { mkdirSync, mkdtempSync, readFileSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';
import { CERTIFICATE_FILE, certificateFingerprint } from '../src/modules/certificate/certificate.ts';
import { readRepoFile, splitMarkdownTitle } from '../src/modules/documents/documents.loader.ts';
import { REPO_DOCUMENTS, toSitePath } from '../src/modules/documents/documents.ts';
import { attributes, buildSite, readPage, textOf } from './built-site.ts';

const BLOB = 'https://github.com/DaniAkash/plaintube/blob/main';
const repoFile = (file: string) => readFileSync(join(import.meta.dir, '../..', file), 'utf8');
const withoutSpaces = (text: string) => text.replace(/\s+/g, '');

function plainMarkdown(markdown: string): string {
  return markdown
    .replace(/^#+ /gm, '')
    .replace(/^\s*- /gm, '')
    .replace(/\[([^\]]+)\]\([^)]+\)/g, '$1')
    .replace(/[`*]/g, '');
}

let site = '';
beforeAll(() => {
  site = buildSite('coming-soon');
}, 120_000);

function documentText(page: string): string {
  const title = /<h1>.*?<\/h1>/s.exec(page)?.[0] ?? '';
  const version = /<p class="doc-version">.*?<\/p>/s.exec(page)?.[0] ?? '';
  const body = /<div class="prose">(.*)<\/div>\s*<\/article>/s.exec(page)?.[1] ?? '';
  return textOf(`${title} ${version} ${body}`);
}

describe.each([...REPO_DOCUMENTS])('/$id', ({ id, file, format }) => {
  test(`shows all of ${file} and nothing else`, () => {
    const source = format === 'markdown' ? plainMarkdown(repoFile(file)) : repoFile(file);
    expect(withoutSpaces(documentText(readPage(site, `${id}.html`)))).toBe(withoutSpaces(source));
  });

  test('links to its file on GitHub', () => {
    expect(attributes(readPage(site, `${id}.html`), 'main a', 'href')).toContain(`${BLOB}/${file}`);
  });

  test('every heading in the text can be linked to', () => {
    const page = readPage(site, `${id}.html`);
    const headings = page.match(/<h[2-6][^>]*>/g) ?? [];
    expect(headings.length).toBeGreaterThan(0);
    for (const heading of headings) expect(heading).toContain('id="');
  });
});

test('every section of the license has a heading', () => {
  const sections = repoFile('LICENSE').match(/^ {2}\d+\. [A-Z].*\.$/gm) ?? [];
  const page = readPage(site, 'license.html');
  expect(sections).toHaveLength(18);
  expect(page.match(/<h3 id=/g)).toHaveLength(18);
});

test('links between the documents lead to the site’s own pages', () => {
  expect(repoFile('TERMS.md')).toContain(`(${BLOB}/PRIVACY.md)`);
  expect(attributes(readPage(site, 'terms.html'), '.prose a', 'href')).toContain('/privacy');
});

test.each([
  [`${BLOB}/PRIVACY.md`, '/privacy'],
  [`${BLOB}/TERMS.md`, '/terms'],
  [`${BLOB}/CHANGELOG.md`, '/changelog'],
  [`${BLOB}/LICENSE`, '/license'],
  [`${BLOB}/PRIVACY.md#no-tracking`, '/privacy#no-tracking'],
  [`${BLOB}/README.md`, `${BLOB}/README.md`],
  ['https://github.com/DaniAkash/plaintube/issues', 'https://github.com/DaniAkash/plaintube/issues'],
  ['http://www.google.com/policies/privacy', 'http://www.google.com/policies/privacy'],
])('%s goes to %s', (href, expected) => {
  expect(toSitePath(href)).toBe(expected);
});

describe('a broken repository file stops the build', () => {
  const root = pathToFileURL(`${mkdtempSync(join(tmpdir(), 'plaintube-docs-'))}/`);

  test('when it is missing', () => {
    expect(() => readRepoFile('PRIVACY.md', root)).toThrow('PRIVACY.md is missing from the repository root');
  });

  test('when it is empty', () => {
    writeFileSync(new URL('TERMS.md', root), '\n \n');
    expect(() => readRepoFile('TERMS.md', root)).toThrow('TERMS.md in the repository root is empty');
  });

  test('when it has no title or no text', () => {
    expect(() => splitMarkdownTitle('No title here.', 'TERMS.md')).toThrow('must start with');
    expect(() => splitMarkdownTitle('# Title\n\n', 'TERMS.md')).toThrow('no text');
  });

  test('when the certificate fingerprint is missing or malformed', () => {
    expect(() => certificateFingerprint(root)).toThrow(`${CERTIFICATE_FILE} is missing`);
    mkdirSync(new URL('config/release/', root), { recursive: true });
    for (const text of ['TODO', 'a'.repeat(63), 'A'.repeat(64), `${'a'.repeat(64)}\n\n`, 'ab:'.repeat(32)]) {
      writeFileSync(new URL(CERTIFICATE_FILE, root), text);
      expect(() => certificateFingerprint(root)).toThrow('64 lowercase hexadecimal characters');
    }
  });
});
