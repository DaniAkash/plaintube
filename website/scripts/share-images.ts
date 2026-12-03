/**
 * Draws public/share/*.png from INDEXED_PAGES in src/data/pages.ts. The files are committed, so a normal build needs no browser.
 * Run it with `bun run share-images`. It needs the agent-browser command line tool, which drives a headless Chromium.
 */
import { mkdtempSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { INDEXED_PAGES } from '../src/data/pages.ts';

const WEBSITE = join(import.meta.dir, '..');
const SESSION = process.env['AGENT_BROWSER_SESSION'] ?? 'plaintube-share-images';

// Not spawnSync: it would stop the server below from answering the browser.
async function run(...command: string[]): Promise<void> {
  const exitCode = await Bun.spawn(command, { cwd: WEBSITE, stdout: 'ignore', timeout: 60_000 }).exited;
  if (exitCode !== 0) throw new Error(`${command.join(' ')} failed.`);
}

const browser = (...command: string[]) => run('agent-browser', '--session', SESSION, ...command);

const site = mkdtempSync(join(tmpdir(), 'plaintube-share-'));
await run('node', 'scripts/build-share-pages.ts', site);
const server = Bun.serve({
  hostname: '127.0.0.1',
  port: 0,
  fetch: (request) => new Response(Bun.file(join(site, new URL(request.url).pathname))),
});

try {
  await browser('open', 'about:blank');
  await browser('set', 'viewport', '1200', '630');
  for (const { share } of INDEXED_PAGES) {
    await browser('open', `${server.url}${share.path.slice(1).replace('.png', '.html')}`);
    await browser('wait', '--load', 'networkidle');
    await browser('screenshot', join(WEBSITE, 'public', share.path));
    console.log(share.path);
  }
} finally {
  await browser('close');
  await server.stop(true);
  rmSync(site, { recursive: true });
}
