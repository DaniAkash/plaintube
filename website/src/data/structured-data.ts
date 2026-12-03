import { APP } from './app.ts';
import { AUTHOR, REPO_URL, SITE_URL } from './links.ts';
import { HOME_PAGE, type PageMeta } from './pages.ts';
import { DOWNLOAD_URL, RELEASE_STATE, type ReleaseState } from './release.ts';

const WEBSITE_ID = `${SITE_URL}/#website`;
const PERSON_ID = `${SITE_URL}/#author`;

const PERSON = {
  '@type': 'Person',
  '@id': PERSON_ID,
  name: AUTHOR.name,
  url: AUTHOR.url,
  sameAs: [AUTHOR.gitHub],
};

const WEBSITE = {
  '@type': 'WebSite',
  '@id': WEBSITE_ID,
  name: 'PlainTube',
  url: `${SITE_URL}/`,
  inLanguage: 'en',
  author: { '@id': PERSON_ID },
};

function mobileApplication(release: ReleaseState) {
  return {
    '@type': 'MobileApplication',
    '@id': `${SITE_URL}/#app`,
    name: 'PlainTube',
    url: `${SITE_URL}/`,
    description:
      'An open-source Android app for watching the YouTube channels you already follow, in your own folders, newest first. Not affiliated with YouTube or Google.',
    applicationCategory: 'MultimediaApplication',
    operatingSystem: APP.operatingSystem,
    isAccessibleForFree: true,
    license: `https://spdx.org/licenses/${APP.license}.html`,
    author: { '@id': PERSON_ID },
    sameAs: REPO_URL,
    ...(release === 'released' && {
      downloadUrl: DOWNLOAD_URL,
      offers: { '@type': 'Offer', price: '0', priceCurrency: 'USD' },
    }),
  };
}

function subPage({ path, title, description, crumb }: PageMeta) {
  const url = `${SITE_URL}${path}`;
  return [
    {
      '@type': 'WebPage',
      '@id': url,
      url,
      name: title,
      description,
      inLanguage: 'en',
      isPartOf: { '@id': WEBSITE_ID },
    },
    {
      '@type': 'BreadcrumbList',
      itemListElement: [
        { '@type': 'ListItem', position: 1, name: 'PlainTube', item: `${SITE_URL}/` },
        { '@type': 'ListItem', position: 2, name: crumb, item: url },
      ],
    },
  ];
}

export function structuredData(page: PageMeta): string {
  const own = page.path === HOME_PAGE.path ? [mobileApplication(RELEASE_STATE)] : subPage(page);
  const graph = { '@context': 'https://schema.org', '@graph': [WEBSITE, PERSON, ...own] };
  // "<" would end the script element early if it ever appeared in a value.
  return JSON.stringify(graph).replaceAll('<', '\\u003c');
}
