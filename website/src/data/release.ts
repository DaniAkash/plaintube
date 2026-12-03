import { REPO_URL } from './links.ts';

export type ReleaseState = 'coming-soon' | 'released';

/** Switch to 'released' only after the release workflow has published a signed and attested PlainTube.apk on GitHub. */
export const RELEASE_STATE: ReleaseState = 'released';

export const DOWNLOAD_URL = `${REPO_URL}/releases/latest/download/PlainTube.apk`;
