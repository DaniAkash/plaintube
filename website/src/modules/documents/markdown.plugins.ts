import type { SatteriProcessorOptions } from '@astrojs/markdown-satteri';
import { toSitePath } from './documents.ts';

type HastPlugin = NonNullable<SatteriProcessorOptions['hastPlugins']>[number];

export const internalDocumentLinks: HastPlugin = {
  name: 'internal-document-links',
  element: {
    filter: ['a'],
    visit(node, ctx) {
      const href = node.properties['href'];
      if (typeof href === 'string') ctx.setProperty(node, 'href', toSitePath(href));
    },
  },
};

/** The "#" itself is drawn by CSS, so the heading's text stays exactly as written. */
export const headingAnchors: HastPlugin = {
  name: 'heading-anchors',
  element: {
    filter: ['h2', 'h3', 'h4'],
    visit(node, ctx) {
      const id = node.properties['id'];
      if (typeof id !== 'string') return;
      ctx.appendChild(node, {
        type: 'element',
        tagName: 'a',
        properties: { className: ['anchor'], href: `#${id}`, ariaLabel: `Link to ${ctx.textContent(node)}` },
        children: [],
      });
    },
  },
};
