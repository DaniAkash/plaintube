import { beforeAll, describe, expect, test } from 'bun:test';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import jsQR from 'jsqr';
import { HOME_PAGE, INDEXED_PAGES, NOT_FOUND_PAGE } from '../src/data/pages.ts';
import { DOWNLOAD_URL, type ReleaseState } from '../src/data/release.ts';
import { attributes, buildSite, decodeEntities, PAGE_FILES, readPage, textOf } from './built-site.ts';

const STATES: ReleaseState[] = ['coming-soon', 'released'];
const sites: Record<ReleaseState, string> = { 'coming-soon': '', released: '' };

beforeAll(() => {
  for (const state of STATES) sites[state] = buildSite(state);
}, 240_000);

function fileFor(path: string): string {
  return path === '/' ? 'index.html' : `${path.slice(1)}.html`;
}

function pngSize(path: string): [width: number, height: number] {
  const file = readFileSync(join(sites.released, path));
  expect(file.subarray(0, 8).toString('latin1'), path).toBe('\x89PNG\r\n\x1a\n');
  expect(file.length, path).toBeLessThan(300 * 1024);
  return [file.readUInt32BE(16), file.readUInt32BE(20)];
}

/** Draws the page's QR code into pixels and reads it the way a camera app would. */
function readQrCode(page: string): string | undefined {
  const svg = /<svg[^>]*class="qr"[^>]*viewBox="0 0 (\d+) \d+"[^>]*>\s*<path d="([^"]+)"/.exec(page);
  if (!svg) return undefined;
  const size = Number(svg[1]);
  const scale = 8;
  const width = size * scale;
  const pixels = new Uint8ClampedArray(width * width * 4).fill(255);
  for (const [, x, y] of (svg[2] ?? '').matchAll(/M(\d+) (\d+)h1v1h-1z/g)) {
    for (let row = 0; row < scale; row++) {
      const start = ((Number(y) * scale + row) * width + Number(x) * scale) * 4;
      for (let column = 0; column < scale; column++)
        pixels.fill(0, start + column * 4, start + column * 4 + 3);
    }
  }
  return jsQR(pixels, width, width)?.data;
}

describe.each(STATES)('%s', (state) => {
  describe.each([...PAGE_FILES])('%s', (file) => {
    test('has one h1 and no skipped heading level', () => {
      const levels = [...readPage(sites[state], file).matchAll(/<h([1-6])[ >]/g)].map((match) =>
        Number(match[1]),
      );
      expect(levels.filter((level) => level === 1)).toHaveLength(1);
      levels.reduce((previous, level) => {
        expect(level - previous).toBeLessThanOrEqual(1);
        return level;
      }, 0);
    });

    test('links and files on this site exist', () => {
      const page = readPage(sites[state], file);
      const urls = [...attributes(page, 'a, link', 'href'), ...attributes(page, 'img, script', 'src')];
      for (const url of urls.filter((value) => value.startsWith('/') || value.startsWith('#'))) {
        const [path = '', fragment] = url.split('#');
        const target = path === '' ? file : /\.[a-z0-9]+$/.test(path) ? path.slice(1) : fileFor(path);
        expect(existsSync(join(sites[state], target)), url).toBe(true);
        if (fragment)
          expect(attributes(readPage(sites[state], target), '[id]', 'id'), url).toContain(fragment);
      }
    });

    test('keeps to the content security policy', () => {
      const page = readPage(sites[state], file);
      expect(page).not.toMatch(/ style="| on[a-z]+="|<style/);
      for (const script of page.match(/<script[^>]*>/g) ?? [])
        expect(script).toMatch(/ src="\/_astro\/|ld\+json/);
      for (const url of [
        ...attributes(page, 'img, script', 'src'),
        ...attributes(page, 'link[as], link[rel=stylesheet]', 'href'),
      ]) {
        expect(url).toStartWith('/');
      }
    });

    test('names the author and follows the text rules', () => {
      const page = readPage(sites[state], file);
      expect(attributes(page, 'meta[name=author]', 'content')).toEqual(['Dani Akash']);
      expect(attributes(page, 'link[rel=author]', 'href')).toEqual(['https://daniakash.com']);
      expect(textOf(page)).toContain('It is not affiliated with or endorsed by YouTube or Google.');
      expect(page).not.toMatch(/[\u{2013}\u{2014}]|placeholder|lorem|note for the owner/iu);
    });
  });

  test('the JSON-LD parses and names no rating, date or version', () => {
    for (const { path } of INDEXED_PAGES) {
      const page = readPage(sites[state], fileFor(path));
      const json = /<script type="application\/ld\+json">(.*?)<\/script>/s.exec(page)?.[1] ?? '';
      expect(JSON.parse(json)).toHaveProperty('@graph');
      expect(json).not.toMatch(/"\w*(Rating|review|Count|date[A-Z]\w*|[vV]ersion)":/);
      expect(json.includes('downloadUrl')).toBe(state === 'released' && path === HOME_PAGE.path);
    }
  });
});

describe('search tags', () => {
  test('each page has its own title, description and canonical address', () => {
    const pages = INDEXED_PAGES.map(({ path }) => readPage(sites['coming-soon'], fileFor(path)));
    const titles = pages.map((page) => /<title>(.*?)<\/title>/.exec(page)?.[1]);
    const descriptions = pages.map((page) => attributes(page, 'meta[name=description]', 'content')[0]);
    const canonicals = pages.map((page) => attributes(page, 'link[rel=canonical]', 'href')[0]);
    expect(new Set(titles).size).toBe(INDEXED_PAGES.length);
    expect(new Set(descriptions).size).toBe(INDEXED_PAGES.length);
    expect(canonicals).toEqual(INDEXED_PAGES.map(({ path }) => `https://plaintube.app${path}`));
  });

  test('every page is described to search engines and link previews', () => {
    for (const { path, title, description, share } of [...INDEXED_PAGES, NOT_FOUND_PAGE]) {
      const page = readPage(sites.released, fileFor(path));
      const indexed = path !== NOT_FOUND_PAGE.path;
      const address = indexed ? [`https://plaintube.app${path}`] : [];
      const image = `https://plaintube.app${share.path}`;
      const meta = (name: string) =>
        attributes(page, `meta[name="${name}"], meta[property="${name}"]`, 'content');

      expect(title.length, title).toBeLessThanOrEqual(60);
      expect(description.length, description).toBeGreaterThanOrEqual(70);
      expect(description.length, description).toBeLessThanOrEqual(160);
      expect(decodeEntities(/<title>(.*?)<\/title>/.exec(page)?.[1] ?? '')).toBe(title);
      expect(attributes(page, 'link[rel=canonical]', 'href')).toEqual(address);
      const expected: Record<string, string[]> = {
        description: [description],
        robots: [indexed ? 'index, follow, max-image-preview:large' : 'noindex'],
        'theme-color': ['#FBF7F2', '#16130F'],
        'og:type': ['website'],
        'og:site_name': ['PlainTube'],
        'og:locale': ['en_US'],
        'og:url': address,
        'og:title': [title],
        'og:description': [description],
        'og:image': [image],
        'og:image:type': ['image/png'],
        'og:image:width': ['1200'],
        'og:image:height': ['630'],
        'og:image:alt': [share.alt],
        'twitter:card': ['summary_large_image'],
        'twitter:title': [title],
        'twitter:description': [description],
        'twitter:image': [image],
        'twitter:image:alt': [share.alt],
        'twitter:site': [],
        'twitter:creator': [],
      };
      for (const [name, values] of Object.entries(expected)) {
        expect(meta(name), `${path} ${name}`).toEqual(values);
      }
    }
  });

  test('every page names the icons, and /favicon.ico answers on its own', () => {
    for (const file of PAGE_FILES) {
      const page = readPage(sites.released, file);
      expect(attributes(page, 'link[rel=icon], link[rel=apple-touch-icon]', 'href')).toEqual([
        '/favicon.ico',
        '/favicon-96x96.png',
        '/favicon.svg',
        '/apple-touch-icon.png',
      ]);
    }
    expect(pngSize('/favicon-96x96.png')).toEqual([96, 96]);
    expect(pngSize('/apple-touch-icon.png')).toEqual([180, 180]);
    const ico = readFileSync(join(sites.released, 'favicon.ico'));
    const sizes = Array.from({ length: ico.readUInt16LE(4) }, (_, index) => ico[6 + index * 16]);
    expect(sizes).toEqual([16, 32, 48]);
  });

  test('the sitemap lists every page except the 404 page', () => {
    const sitemap = readPage(sites['coming-soon'], 'sitemap.xml');
    const files = [...sitemap.matchAll(/<loc>https:\/\/plaintube\.app(.*?)<\/loc>/g)].map(([, path = '']) =>
      fileFor(path),
    );
    expect(files.sort()).toEqual(PAGE_FILES.filter((file) => file !== '404.html').sort());
    expect(readPage(sites['coming-soon'], 'robots.txt')).toContain(
      'Sitemap: https://plaintube.app/sitemap.xml',
    );
    expect(readPage(sites['coming-soon'], '404.html')).toContain('noindex');
  });
});

describe('share images', () => {
  test('each page has its own, a 1200x630 PNG under 300 KB at its absolute address', () => {
    const paths = INDEXED_PAGES.map(({ path }) => {
      const page = readPage(sites.released, fileFor(path));
      const [url = ''] = attributes(page, 'meta[property="og:image"]', 'content');
      expect(attributes(page, 'meta[name="twitter:image"]', 'content')).toEqual([url]);
      expect(url).toMatch(/^https:\/\/plaintube\.app\/share\/[a-z]+\.png$/);
      return new URL(url).pathname;
    });
    expect(new Set(paths).size).toBe(INDEXED_PAGES.length);
    for (const path of paths) expect(pngSize(path), path).toEqual([1200, 630]);
  });

  test('the first share image still answers, because links to it are out there', () => {
    expect(pngSize('/social-image.png')).toEqual([1200, 630]);
  });
});

describe('the download', () => {
  test('is absent while the site says coming soon', () => {
    for (const file of PAGE_FILES) {
      const page = readPage(sites['coming-soon'], file);
      expect(page).not.toContain(DOWNLOAD_URL);
      expect(page).not.toContain('<dialog');
    }
    expect(textOf(readPage(sites['coming-soon'], 'index.html'))).toContain('Coming soon');
  });

  test('is a plain link once released', () => {
    expect(DOWNLOAD_URL).toBe(
      'https://github.com/DaniAkash/plaintube/releases/latest/download/PlainTube.apk',
    );
    for (const file of ['index.html', 'install.html']) {
      const page = readPage(sites.released, file);
      expect(attributes(page, 'a#get', 'href')).toEqual([DOWNLOAD_URL]);
      expect(textOf(page)).not.toContain('Coming soon');
    }
  });

  test('has a QR code that holds the same link', () => {
    for (const file of ['index.html', 'install.html']) {
      expect(readQrCode(readPage(sites.released, file))).toBe(DOWNLOAD_URL);
    }
  });

  test('the Play Store answer is true in both states', () => {
    const answer = (state: ReleaseState) => textOf(readPage(sites[state], 'index.html'));
    expect(answer('coming-soon')).toContain(
      'PlainTube will be published on GitHub, next to its source code.',
    );
    expect(answer('released')).toContain('PlainTube is published on GitHub, next to its source code.');
  });
});

test.each([
  ['coming-soon', 'Releases will be signed with this certificate.'],
  ['released', 'Releases are signed with this certificate.'],
] as const)('%s: the install page shows the repository’s certificate fingerprint', (state, sentence) => {
  const file = readFileSync(join(import.meta.dir, '../../config/release/signing-cert.sha256'), 'utf8');
  const page = readPage(sites[state], 'install.html');
  const shown = /\b([0-9A-F]{2}:){31}[0-9A-F]{2}\b/.exec(textOf(page))?.[0] ?? '';
  expect(`${shown.replaceAll(':', '').toLowerCase()}\n`).toBe(file);
  expect(textOf(page)).toContain(sentence);
});

test('the fonts and icons ship with their licenses', () => {
  for (const name of ['BricolageGrotesque-OFL', 'InstrumentSans-OFL', 'DMMono-OFL', 'Lucide-LICENSE']) {
    const copy = readFileSync(join(sites.released, 'licenses', `${name}.txt`), 'utf8');
    expect(copy).toMatch(/Copyright/);
  }
});
