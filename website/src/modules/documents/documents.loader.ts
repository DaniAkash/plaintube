import { existsSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import type { Loader, LoaderContext } from 'astro/loaders';
import { REPO_DOCUMENTS } from './documents.ts';

export function readRepoFile(file: string, repoRoot: URL): string {
  const url = new URL(file, repoRoot);
  if (!existsSync(url)) {
    throw new Error(`${file} is missing from the repository root. The website builds a page from it.`);
  }
  const text = readFileSync(url, 'utf8');
  if (text.trim() === '') {
    throw new Error(`${file} in the repository root is empty. The website builds a page from it.`);
  }
  return text;
}

/** The page shows the title as its h1, so the body must not repeat it. */
export function splitMarkdownTitle(markdown: string, file: string): { title: string; body: string } {
  const match = /^\s*# (.+)\r?\n/.exec(markdown);
  const title = match?.[1]?.trim();
  if (!match || !title) throw new Error(`${file} must start with a "# Title" line.`);
  const body = markdown.slice(match[0].length);
  if (body.trim() === '') throw new Error(`${file} has a title but no text.`);
  return { title, body };
}

async function loadDocuments({ config, parseData, renderMarkdown, store }: LoaderContext): Promise<void> {
  const repoRoot = new URL('../', config.root);
  store.clear();
  for (const { id, file, format } of REPO_DOCUMENTS) {
    const text = readRepoFile(file, repoRoot);
    if (format === 'plain-text') {
      const data = await parseData({ id, data: { file, title: text.trim().split('\n')[0]?.trim() } });
      store.set({ id, data, body: text });
    } else {
      const { title, body } = splitMarkdownTitle(text, file);
      const data = await parseData({ id, data: { file, title } });
      store.set({ id, data, body, rendered: await renderMarkdown(body) });
    }
  }
}

export function repoDocumentsLoader(): Loader {
  return {
    name: 'repo-documents',
    async load(context) {
      await loadDocuments(context);
      const repoRoot = new URL('../', context.config.root);
      const paths = REPO_DOCUMENTS.map(({ file }) => fileURLToPath(new URL(file, repoRoot)));
      context.watcher?.add(paths);
      context.watcher?.on('change', (path) => {
        if (paths.includes(path)) void loadDocuments(context);
      });
    },
  };
}
