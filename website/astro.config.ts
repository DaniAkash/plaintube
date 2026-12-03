import { satteri, satteriHeadingIdsPlugin } from '@astrojs/markdown-satteri';
import { defineConfig } from 'astro/config';
import { headingAnchors, internalDocumentLinks } from './src/modules/documents/markdown.plugins.ts';

export default defineConfig({
  site: 'https://plaintube.app',
  output: 'static',
  trailingSlash: 'never',
  // The CSP allows files from this site only, so nothing may be inlined.
  build: { format: 'file', inlineStylesheets: 'never' },
  vite: { build: { assetsInlineLimit: 0 } },
  devToolbar: { enabled: false },
  markdown: {
    syntaxHighlight: false,
    processor: satteri({
      // Off, because it would change characters of the policy and license files.
      features: { smartPunctuation: false },
      hastPlugins: [satteriHeadingIdsPlugin(), headingAnchors, internalDocumentLinks],
    }),
  },
});
