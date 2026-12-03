import type { ReleaseState } from './release.ts';

export interface Feature {
  screen: 'folders' | 'newest' | 'queue' | 'import' | 'player' | 'youtube';
  title: string;
  text: string;
}

export const FEATURES: readonly Feature[] = [
  {
    screen: 'folders',
    title: 'Sort channels into folders you name',
    text: 'Kitchen, Code, Wind down. Drag the folders into the order you like. Play a whole folder or browse its newest videos.',
  },
  {
    screen: 'newest',
    title: 'See the newest videos first',
    text: 'Home and every folder list videos by upload date. PlainTube looks for new ones only while it is open.',
  },
  {
    screen: 'queue',
    title: 'Build a queue that stays',
    text: 'Add videos, drag them into order and save the list as a playlist. Closing the app keeps the queue. Only Clear empties it.',
  },
  {
    screen: 'import',
    title: 'Bring your channels with Google Takeout',
    text: 'Import subscriptions, playlists and watch history from your export file. Switch off any channel you don’t want, and add others later from a channel link.',
  },
  {
    screen: 'player',
    title: 'Watch in YouTube’s own player',
    text: 'Videos play in the official embedded player, with its controls and its ads. On Android 12 and later, a playing video can move to a small window when you leave the app.',
  },
  {
    screen: 'youtube',
    title: 'Continue in the YouTube app',
    text: 'Open a video, the queue or a playlist there in the same order, up to 50 videos at a time. Premium features such as background play work there.',
  },
];

export const LEFT_OUT = [
  {
    name: 'Recommendations',
    value: 'None',
    text: 'Home lists videos from the channels you follow. PlainTube shows no suggested or trending videos.',
  },
  { name: 'Shorts', value: 'Left out', text: 'Videos YouTube serves as Shorts are left out of every feed.' },
  {
    name: 'An account',
    value: 'None',
    text: 'There is no PlainTube account to create and no PlainTube server.',
  },
  {
    name: 'Tracking',
    value: 'None in the app',
    text: 'The app has no analytics, crash reporting or ads of its own. Google’s privacy policy covers what YouTube’s player collects.',
  },
] as const;

/** Text about releases, in the future tense until the first one exists. */
export const RELEASE_TEXT = {
  'coming-soon': {
    updates: [
      'The first release will come with an update check. While PlainTube is open, it will look at its GitHub releases for a new version, at most once a day. You will be able to turn this off in About and settings.',
      'When there is a new version, the app will open the download page in your browser. Install it over the old one and your library stays.',
    ],
    signing: 'Each release will be built and signed on GitHub, which will record where the file came from.',
    certificate: 'Releases will be signed with this certificate.',
    gitHubSees: 'From the first release, GitHub will see it when the app checks for updates.',
    playStore: 'PlainTube will be published on GitHub, next to its source code.',
  },
  released: {
    updates: [
      'While PlainTube is open, it checks its GitHub releases for a new version, at most once a day. You can turn this off in About and settings.',
      'When there is a new version, the app opens the download page in your browser. Install it over the old one and your library stays.',
    ],
    signing: 'Each release is built and signed on GitHub, which records where the file came from.',
    certificate: 'Releases are signed with this certificate.',
    gitHubSees: 'GitHub sees it when the app checks for updates.',
    playStore: 'PlainTube is published on GitHub, next to its source code.',
  },
} as const satisfies Record<ReleaseState, Record<string, string | readonly string[]>>;
