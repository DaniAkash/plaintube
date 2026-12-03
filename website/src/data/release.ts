import { REPO_URL } from './links.ts';

export type ReleaseState = 'coming-soon' | 'released';

/** Switch to 'released' once the first release is on GitHub. Nothing else has to change. */
export const RELEASE_STATE: ReleaseState = 'coming-soon';

export const DOWNLOAD_URL = `${REPO_URL}/releases/latest/download/PlainTube.apk`;
