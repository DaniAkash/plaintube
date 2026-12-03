import { build } from 'astro';

const [outDir] = process.argv.slice(2);
if (!outDir) throw new Error('Usage: node scripts/build-share-pages.ts <output directory>');

await build({
  outDir,
  logLevel: 'warn',
  integrations: [
    {
      name: 'share-pages',
      hooks: {
        'astro:config:setup': ({ injectRoute }) => {
          injectRoute({ pattern: '/share/[name]', entrypoint: './src/screens/share/ShareImage.astro' });
        },
      },
    },
  ],
});
