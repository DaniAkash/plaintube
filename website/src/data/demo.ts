export type Art = 'loaf' | 'lines' | 'chisel' | 'harbour' | 'rows' | 'soup' | 'chess' | 'bike';
export type Tint = 'sunflower' | 'sky' | 'sage' | 'tangerine' | 'periwinkle' | 'coral' | 'blush';

export interface Video {
  art: Art;
  title: string;
  channel: string;
  initials: string;
  tint: Tint;
  when: string;
  length: string;
}

/** The channels and videos on the drawn screens are made up. */
export const VIDEOS = {
  loaf: {
    art: 'loaf',
    title: 'A loaf with three ingredients',
    channel: 'Plain Bread Club',
    initials: 'PB',
    tint: 'tangerine',
    when: 'Today',
    length: '14:08',
  },
  lines: {
    art: 'lines',
    title: 'Why the tests ran twice',
    channel: 'Compile Slowly',
    initials: 'CS',
    tint: 'sky',
    when: 'Today',
    length: '22:41',
  },
  chisel: {
    art: 'chisel',
    title: 'Sharpening a chisel by hand',
    channel: 'Brass Key Workshop',
    initials: 'BK',
    tint: 'sunflower',
    when: 'Yesterday',
    length: '11:20',
  },
  harbour: {
    art: 'harbour',
    title: 'Rain on the harbour, one hour',
    channel: 'Tiny Harbour Radio',
    initials: 'TH',
    tint: 'periwinkle',
    when: 'Yesterday',
    length: '1:00:12',
  },
  rows: {
    art: 'rows',
    title: 'First frost at the allotment',
    channel: 'Northgate Allotment',
    initials: 'NA',
    tint: 'sage',
    when: '2 days ago',
    length: '18:32',
  },
  soup: {
    art: 'soup',
    title: 'Soup from the end of the week',
    channel: 'Kettle and Crumb',
    initials: 'KA',
    tint: 'coral',
    when: '3 days ago',
    length: '9:47',
  },
  chess: {
    art: 'chess',
    title: 'The quiet endgame',
    channel: 'Halfmoon Chess',
    initials: 'HC',
    tint: 'blush',
    when: '4 days ago',
    length: '27:05',
  },
  bike: {
    art: 'bike',
    title: 'Gravel, a ferry and a flat tyre',
    channel: 'Gravel Sunday',
    initials: 'GS',
    tint: 'sky',
    when: '5 days ago',
    length: '31:16',
  },
} as const satisfies Record<Art, Video>;

export interface FeedVideo {
  video: Video;
  folder: 'Kitchen' | 'Code' | 'Wind down';
}

export const HOME_FEED: readonly FeedVideo[] = [
  { video: VIDEOS.loaf, folder: 'Kitchen' },
  { video: VIDEOS.lines, folder: 'Code' },
  { video: VIDEOS.harbour, folder: 'Wind down' },
  { video: VIDEOS.soup, folder: 'Kitchen' },
  { video: VIDEOS.chess, folder: 'Wind down' },
];

export const QUEUE_START: readonly Video[] = [VIDEOS.chisel, VIDEOS.rows];

export interface DrawnFolder {
  name: string;
  tint: Tint;
  channels: number;
  art: readonly [Art, Art];
}

export const FOLDERS: readonly DrawnFolder[] = [
  { name: 'Kitchen', tint: 'tangerine', channels: 6, art: ['soup', 'loaf'] },
  { name: 'Code', tint: 'sky', channels: 4, art: ['chess', 'lines'] },
  { name: 'Workshop', tint: 'sunflower', channels: 5, art: ['bike', 'chisel'] },
  { name: 'Wind down', tint: 'periwinkle', channels: 7, art: ['chess', 'harbour'] },
  { name: 'Outdoors', tint: 'sage', channels: 3, art: ['bike', 'rows'] },
];

export const IMPORT_TOTALS = [
  { count: 25, label: 'channels' },
  { count: 4, label: 'playlists' },
  { count: 312, label: 'watched' },
] as const;

export const IMPORT_CHANNELS: readonly { video: Video; on: boolean }[] = [
  { video: VIDEOS.rows, on: true },
  { video: VIDEOS.chess, on: true },
  { video: VIDEOS.bike, on: false },
  { video: VIDEOS.soup, on: true },
];
