import { mkdtempSync, readFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import type { ReleaseState } from '../src/data/release.ts';

export const PAGE_FILES = [
  'index.html',
  'install.html',
  'privacy.html',
  'terms.html',
  'changelog.html',
  'license.html',
  '404.html',
] as const;

export function buildSite(state: ReleaseState): string {
  const outDir = mkdtempSync(join(tmpdir(), `plaintube-${state}-`));
  const { exitCode, stdout, stderr } = Bun.spawnSync(['node', 'tests/build-variant.ts', state, outDir], {
    cwd: join(import.meta.dir, '..'),
  });
  if (exitCode !== 0) throw new Error(`The ${state} build failed.\n${stdout.toString()}${stderr.toString()}`);
  return outDir;
}

export function readPage(site: string, file: string): string {
  return readFileSync(join(site, file), 'utf8');
}

export function decodeEntities(text: string): string {
  return text
    .replace(/&#x([0-9a-f]+);/gi, (_, code: string) => String.fromCodePoint(Number.parseInt(code, 16)))
    .replace(/&#(\d+);/g, (_, code: string) => String.fromCodePoint(Number(code)))
    .replaceAll('&lt;', '<')
    .replaceAll('&gt;', '>')
    .replaceAll('&quot;', '"')
    .replaceAll('&amp;', '&');
}

export function textOf(html: string): string {
  return decodeEntities(html.replace(/<(script|style|head)\b.*?<\/\1>/gs, '').replace(/<[^>]+>/g, ' '))
    .replace(/\s+/g, ' ')
    .trim();
}

/** Values of one attribute on every element that matches the selector. */
export function attributes(html: string, selector: string, name: string): string[] {
  const values: string[] = [];
  new HTMLRewriter()
    .on(selector, {
      element(element) {
        const value = element.getAttribute(name);
        if (value !== null) values.push(decodeEntities(value));
      },
    })
    .transform(html);
  return values;
}
