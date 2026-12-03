interface HtmlElement {
  tag: string;
  attributes: string;
  children: HtmlNode[];
}
type HtmlNode = HtmlElement | string;

const VOID_TAGS = new Set(['br', 'hr', 'img', 'input', 'link', 'meta']);
const INLINE_TAGS = new Set(['a', 'b', 'br', 'code', 'em', 'i', 'small', 'span', 'strong']);
/** Drawings, controls and the interactive example. Their words describe made-up channels or repeat the text. */
const SKIPPED_TAGS = new Set(['button', 'dialog', 'fieldset', 'script', 'svg']);
const SKIPPED_ATTRIBUTES = /aria-hidden="true"|class="[^"]*\b(demo|drawn|crumbs)\b/;

const ENTITIES: Record<string, string> = { amp: '&', lt: '<', gt: '>', quot: '"', '#34': '"', '#38': '&', '#39': "'" };

function decode(text: string): string {
  return text.replace(/&([a-z]+|#\d+);/g, (entity, name: string) => {
    const character = ENTITIES[name];
    if (character === undefined) throw new Error(`html-to-markdown does not know ${entity}.`);
    return character;
  });
}

function parse(html: string): HtmlElement {
  const root: HtmlElement = { tag: 'root', attributes: '', children: [] };
  const open = [root];
  const tokens = html.matchAll(/<!--.*?-->|<(\/?)([a-z][a-z0-9]*)([^>]*)>|[^<]+/gis);
  for (const [token, close, name, attributes = ''] of tokens) {
    const parent = open.at(-1) ?? root;
    if (token.startsWith('<!--')) continue;
    if (name === undefined) {
      parent.children.push(decode(token));
    } else if (close) {
      if (parent.tag !== name) throw new Error(`html-to-markdown found </${name}> inside <${parent.tag}>.`);
      open.pop();
    } else {
      const element = { tag: name, attributes, children: [] };
      parent.children.push(element);
      if (!VOID_TAGS.has(name) && !attributes.endsWith('/')) open.push(element);
    }
  }
  return root;
}

const isSkipped = (node: HtmlNode) =>
  typeof node !== 'string' && (SKIPPED_TAGS.has(node.tag) || SKIPPED_ATTRIBUTES.test(node.attributes));

const isInline = (node: HtmlNode) => typeof node === 'string' || INLINE_TAGS.has(node.tag);

function inline(node: HtmlNode, pageUrl: string): string {
  if (typeof node === 'string') return node.replace(/\s+/g, ' ');
  if (isSkipped(node)) return '';
  const text = node.children.map((child) => inline(child, pageUrl)).join('');
  if (node.tag === 'a') {
    const href = decode(/ href="([^"]*)"/.exec(node.attributes)?.[1] ?? '');
    return `[${text.trim()}](${new URL(href, pageUrl).href})`;
  }
  if (node.tag === 'b' || node.tag === 'strong') return `**${text}**`;
  return node.tag === 'code' ? `\`${text}\`` : text;
}

function listItems(list: HtmlElement, pageUrl: string): string {
  const items = list.children.filter((node) => typeof node !== 'string' && !isSkipped(node));
  return items
    .map((item, index) => {
      const marker = list.tag === 'ol' ? `${index + 1}. ` : '- ';
      const lines = blocks(item as HtmlElement, pageUrl).map((block) => block.replace(/^#+ (.*)$/, '**$1**'));
      return marker + lines.join('\n').replaceAll('\n', `\n${' '.repeat(marker.length)}`);
    })
    .join('\n');
}

function blocks(parent: HtmlElement, pageUrl: string): string[] {
  const found: string[] = [];
  let line = '';
  const endLine = () => {
    if (line.trim()) found.push(line.trim());
    line = '';
  };
  for (const node of parent.children) {
    if (isSkipped(node)) continue;
    if (typeof node === 'string' || isInline(node)) {
      line += inline(node, pageUrl);
      continue;
    }
    endLine();
    if (/^h[1-6]$/.test(node.tag)) {
      found.push(`${'#'.repeat(Number(node.tag[1]))} ${blocks(node, pageUrl).join(' ')}`);
    } else if (node.tag === 'ul' || node.tag === 'ol') {
      found.push(listItems(node, pageUrl));
    } else if (node.tag === 'pre') {
      found.push(`\`\`\`\n${node.children.join('').trim()}\n\`\`\``);
    } else {
      found.push(...blocks(node, pageUrl));
    }
  }
  endLine();
  return found;
}

/** The text of a page this site rendered itself. It throws on markup it does not know instead of guessing. */
export function htmlToMarkdown(html: string, pageUrl: string): string {
  const main = /<main[^>]*>(.*)<\/main>/s.exec(html)?.[1];
  if (main === undefined) throw new Error(`${pageUrl} has no main element.`);
  return `${blocks(parse(main), pageUrl).join('\n\n')}\n`;
}
