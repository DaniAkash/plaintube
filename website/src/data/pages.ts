import type { DocumentId } from '../modules/documents/documents.ts';

export interface PageMeta {
  path: string;
  title: string;
  description: string;
  /** Shown in the breadcrumb. The home page has none. */
  crumb?: string;
}

export const HOME_PAGE = {
  path: '/',
  title: 'YouTube subscriptions in folders, on Android | PlainTube',
  description:
    'PlainTube is a free, open-source Android app that keeps your YouTube channels in folders, newest first. Not affiliated with YouTube or Google.',
} as const satisfies PageMeta;

export const INSTALL_PAGE = {
  path: '/install',
  title: 'How to install PlainTube on Android, step by step',
  description:
    'Install PlainTube from its APK file, set up Android for apps from unverified developers, and check where your download came from.',
  crumb: 'Install',
} as const satisfies PageMeta;

export const DOCUMENT_PAGES = {
  privacy: {
    path: '/privacy',
    title: 'PlainTube privacy policy: what stays on your phone',
    description:
      'What the PlainTube Android app keeps on your phone, where its video lists come from, and what YouTube sees when you watch.',
    crumb: 'Privacy policy',
  },
  terms: {
    path: '/terms',
    title: 'PlainTube terms of use for the Android app',
    description:
      'The terms for using PlainTube. The YouTube Terms of Service apply, and the app is free software that comes with no warranty.',
    crumb: 'Terms of use',
  },
  changelog: {
    path: '/changelog',
    title: 'PlainTube changelog: what changed in each version',
    description:
      'All notable changes to PlainTube, the open-source Android app for YouTube channels in folders, listed by version.',
    crumb: 'Changelog',
  },
  license: {
    path: '/license',
    title: 'PlainTube license: GNU GPL version 3 or later',
    description:
      'PlainTube is free software under the GNU General Public License, version 3 or later. Read the full license, with a link to each section.',
    crumb: 'License',
  },
} as const satisfies Record<DocumentId, PageMeta>;

export const NOT_FOUND_PAGE = {
  path: '/404',
  title: 'Page not found | PlainTube',
  description: 'There is no page at this address on plaintube.app.',
} as const satisfies PageMeta;

export const INDEXED_PAGES: readonly PageMeta[] = [HOME_PAGE, INSTALL_PAGE, ...Object.values(DOCUMENT_PAGES)];
