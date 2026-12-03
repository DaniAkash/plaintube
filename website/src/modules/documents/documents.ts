import { REPO_URL } from '../../data/links.ts';

export type DocumentId = 'changelog' | 'privacy' | 'terms' | 'license';

interface RepoDocument {
  id: DocumentId;
  file: string;
  format: 'markdown' | 'plain-text';
}

export const REPO_DOCUMENTS = [
  { id: 'changelog', file: 'CHANGELOG.md', format: 'markdown' },
  { id: 'privacy', file: 'PRIVACY.md', format: 'markdown' },
  { id: 'terms', file: 'TERMS.md', format: 'markdown' },
  { id: 'license', file: 'LICENSE', format: 'plain-text' },
] as const satisfies readonly RepoDocument[];

export function gitHubFileUrl(file: string): string {
  return `${REPO_URL}/blob/main/${file}`;
}

/** The site's own page for a link to one of the documents on GitHub, or the link unchanged. */
export function toSitePath(href: string): string {
  const [target = '', fragment] = href.split('#');
  const match = REPO_DOCUMENTS.find(({ file }) => target === gitHubFileUrl(file));
  if (!match) return href;
  return fragment === undefined ? `/${match.id}` : `/${match.id}#${fragment}`;
}
