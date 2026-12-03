import { build } from 'astro';
import type { ReleaseState } from '../src/data/release.ts';

const [state, outDir] = process.argv.slice(2);
if ((state !== 'coming-soon' && state !== 'released') || !outDir) {
  throw new Error('Usage: node tests/build-variant.ts <coming-soon|released> <output directory>');
}

const DECLARATION = /(RELEASE_STATE: ReleaseState = )'[a-z-]+'/;

/** Builds the site with the given release state, without touching the constant in the source. */
async function buildVariant(release: ReleaseState, directory: string): Promise<void> {
  await build({
    outDir: directory,
    logLevel: 'warn',
    vite: {
      plugins: [
        {
          name: 'release-state',
          enforce: 'pre',
          transform(code, id) {
            if (!id.endsWith('/src/data/release.ts')) return;
            if (!DECLARATION.test(code)) throw new Error('RELEASE_STATE was not found in release.ts.');
            return { code: code.replace(DECLARATION, `$1'${release}'`), map: null };
          },
        },
      ],
    },
  });
}

await buildVariant(state, outDir);
