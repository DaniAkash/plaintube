import type { DocumentId } from '../modules/documents/documents.ts';
import type { Feature } from './home.ts';

/** The preview of a shared link. After a change here, run `bun run share-images` and commit the PNG files. */
export interface ShareImage {
  path: `/share/${string}.png`;
  /** The large words in the image. */
  title: string;
  /** What is drawn beside them: one of the app's drawn screens, Android's install setting, or the mark's sheet of paper. */
  art: Feature['screen'] | 'android-setting' | 'sheet';
  alt: string;
}

export interface PageMeta {
  path: string;
  title: string;
  description: string;
  /** Shown in the breadcrumb. The home page has none. */
  crumb?: string;
  share: ShareImage;
  /** Address of the same text as Markdown. The license has none, because its text is not Markdown. */
  markdown?: `/${string}.md`;
}

export const HOME_PAGE = {
  path: '/',
  title: 'YouTube subscriptions in folders, on Android | PlainTube',
  description:
    'PlainTube is a free, open-source Android app that keeps your YouTube channels in folders, newest first. Not affiliated with YouTube or Google.',
  markdown: '/index.md',
  share: {
    path: '/share/home.png',
    title: 'The channels you chose, and nothing else.',
    art: 'newest',
    alt: 'PlainTube. The channels you chose, and nothing else. Beside the words, a drawn phone shows a list of videos, newest first.',
  },
} as const satisfies PageMeta;

export const INSTALL_PAGE = {
  path: '/install',
  title: 'How to install PlainTube on Android, step by step',
  description:
    'Install PlainTube from its APK file, set up Android for apps from unverified developers, and check where your download came from.',
  crumb: 'Install',
  markdown: '/install.md',
  share: {
    path: '/share/install.png',
    title: 'How to install PlainTube on Android',
    art: 'android-setting',
    alt: 'How to install PlainTube on Android. Beside the words, a drawn phone shows the setting for installing unknown apps.',
  },
} as const satisfies PageMeta;

export const DOCUMENT_PAGES = {
  privacy: {
    path: '/privacy',
    title: 'PlainTube privacy policy: what stays on your phone',
    description:
      'What the PlainTube Android app keeps on your phone, where its video lists come from, and what YouTube sees when you watch.',
    crumb: 'Privacy policy',
    markdown: '/privacy.md',
    share: {
      path: '/share/privacy.png',
      title: 'Privacy policy',
      art: 'folders',
      alt: 'PlainTube privacy policy. Beside the words, a drawn phone shows folders of channels.',
    },
  },
  terms: {
    path: '/terms',
    title: 'PlainTube terms of use for the Android app',
    description:
      'The terms for using PlainTube. The YouTube Terms of Service apply, and the app is free software that comes with no warranty.',
    crumb: 'Terms of use',
    markdown: '/terms.md',
    share: {
      path: '/share/terms.png',
      title: 'Terms of use',
      art: 'sheet',
      alt: 'PlainTube terms of use. Beside the words, the sheet of paper from the PlainTube icon.',
    },
  },
  changelog: {
    path: '/changelog',
    title: 'PlainTube changelog: what changed in each version',
    description:
      'All notable changes to PlainTube, the open-source Android app for YouTube channels in folders, listed by version.',
    crumb: 'Changelog',
    markdown: '/changelog.md',
    share: {
      path: '/share/changelog.png',
      title: 'Changelog',
      art: 'queue',
      alt: 'PlainTube changelog. Beside the words, a drawn phone shows a queue of videos.',
    },
  },
  license: {
    path: '/license',
    title: 'PlainTube license: GNU GPL version 3 or later',
    description:
      'PlainTube is free software under the GNU General Public License, version 3 or later. Read the full license, with a link to each section.',
    crumb: 'License',
    share: {
      path: '/share/license.png',
      title: 'GNU GPL 3 or later',
      art: 'sheet',
      alt: 'PlainTube license: GNU GPL 3 or later. Beside the words, the sheet of paper from the PlainTube icon.',
    },
  },
} as const satisfies Record<DocumentId, PageMeta>;

export const NOT_FOUND_PAGE = {
  path: '/404',
  title: 'Page not found | PlainTube',
  description: 'There is no page at this address on plaintube.app. The home page links to everything on the site.',
  share: HOME_PAGE.share,
} as const satisfies PageMeta;

export const INDEXED_PAGES: readonly PageMeta[] = [HOME_PAGE, INSTALL_PAGE, ...Object.values(DOCUMENT_PAGES)];

type MarkdownPage = PageMeta & Required<Pick<PageMeta, 'markdown'>>;

export const MARKDOWN_PAGES = INDEXED_PAGES.filter((page): page is MarkdownPage => page.markdown !== undefined);
