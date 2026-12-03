import { APP } from '@/data/app';
import { FEATURES, LEFT_OUT } from '@/data/home';
import { AUTHOR, ISSUES_URL, REPO_URL, SITE_URL } from '@/data/links';
import { DOCUMENT_PAGES, MARKDOWN_PAGES } from '@/data/pages';
import { DOWNLOAD_URL, RELEASE_STATE } from '@/data/release';
import { gitHubFileUrl } from '@/modules/documents/documents';
import { markdownFor } from './markdown-pages';

const DOWNLOAD =
  RELEASE_STATE === 'released'
    ? `[PlainTube.apk](${DOWNLOAD_URL}), the latest release on GitHub`
    : 'the first release is being prepared';

/** The site's index for language models, in the order https://llmstxt.org asks for. */
export function llmsTxt(): string {
  const pages = MARKDOWN_PAGES.map(
    ({ title, description, markdown }) => `- [${title}](${SITE_URL}${markdown}): ${description}`,
  );
  const license = DOCUMENT_PAGES.license;
  return `# PlainTube

> ${APP.summary} It is free and open source. ${APP.affiliation}

- Made by: [${AUTHOR.name}](${AUTHOR.url})
- Runs on: ${APP.operatingSystem}
- Price: free
- License: ${APP.license}
- Download: ${DOWNLOAD}

### What PlainTube does

${FEATURES.map(({ title, text }) => `- ${title}. ${text}`).join('\n')}

### What it leaves out

${LEFT_OUT.map(({ name, text }) => `- ${name}. ${text}`).join('\n')}

## Pages

${pages.join('\n')}
- [${license.title}](${SITE_URL}${license.path}): ${license.description}

## Project

- [Everything in one file](${SITE_URL}/llms-full.txt): The full text of the pages above, except the license.
- [Source code](${REPO_URL}): The app and this website, on GitHub.
- [Releases](${REPO_URL}/releases): Every published version, with its files.
- [Issues](${ISSUES_URL}): Bug reports, ideas and questions.
- [Contributing](${gitHubFileUrl('CONTRIBUTING.md')}): How to help, and what PlainTube won’t accept.
`;
}

/** Every page's Markdown in one file. The license is a link, because its text is the well-known one. */
export async function llmsFullTxt(): Promise<string> {
  const texts = await Promise.all(
    MARKDOWN_PAGES.map(async (page) => `Page: ${SITE_URL}${page.path}\n\n${(await markdownFor(page)).trim()}`),
  );
  const { title, path } = DOCUMENT_PAGES.license;
  return `${[...texts, `[${title}](${SITE_URL}${path})`].join('\n\n---\n\n')}\n`;
}
