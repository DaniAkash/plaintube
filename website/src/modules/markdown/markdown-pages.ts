import { getCollection } from 'astro:content';
import { experimental_AstroContainer as AstroContainer } from 'astro/container';
import { SITE_URL } from '@/data/links';
import { HOME_PAGE, INSTALL_PAGE, type PageMeta } from '@/data/pages';
import HomeScreen from '@/screens/home/HomeScreen.astro';
import InstallScreen from '@/screens/install/InstallScreen.astro';
import { htmlToMarkdown } from './html-to-markdown';

const SCREENS = new Map([
  [HOME_PAGE.path as string, HomeScreen],
  [INSTALL_PAGE.path, InstallScreen],
]);

/** The page as Markdown, made from the same source as its HTML. */
export async function markdownFor({ path }: PageMeta): Promise<string> {
  const Screen = SCREENS.get(path);
  if (Screen) {
    const container = await AstroContainer.create();
    const html = await container.renderToString(Screen, { partial: false });
    return htmlToMarkdown(html, `${SITE_URL}${path}`);
  }
  const document = (await getCollection('documents')).find(({ id }) => path === `/${id}`);
  if (!document?.body) throw new Error(`There is no Markdown for ${path}.`);
  return `# ${document.data.title}\n${document.body}`;
}
