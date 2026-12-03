import { resolve } from 'node:path';
import { pathToFileURL } from 'node:url';
import { readRepoFile } from '../documents/documents.loader.ts';

export const CERTIFICATE_FILE = 'config/release/signing-cert.sha256';

/** The release certificate's SHA-256 as keytool writes it, in capitals with colons. Builds run in website/. */
export function certificateFingerprint(repoRoot: URL = pathToFileURL(`${resolve('..')}/`)): string {
  const text = readRepoFile(CERTIFICATE_FILE, repoRoot);
  if (!/^[0-9a-f]{64}\n?$/.test(text)) {
    throw new Error(`${CERTIFICATE_FILE} must hold 64 lowercase hexadecimal characters and nothing else.`);
  }
  return (text.match(/[0-9a-f]{2}/g) ?? []).join(':').toUpperCase();
}
