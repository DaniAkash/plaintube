import type { APIRoute, GetStaticPaths } from 'astro';
import { MARKDOWN_PAGES, type PageMeta } from '@/data/pages';
import { markdownFor } from '@/modules/markdown/markdown-pages';

export const getStaticPaths = (() =>
  MARKDOWN_PAGES.map((page) => ({
    params: { page: page.markdown.slice(1, -'.md'.length) },
    props: { page },
  }))) satisfies GetStaticPaths;

export const GET: APIRoute<{ page: PageMeta }> = async ({ props }) =>
  new Response(await markdownFor(props.page), { headers: { 'Content-Type': 'text/markdown; charset=utf-8' } });
