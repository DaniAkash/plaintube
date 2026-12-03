export type LicenseBlock =
  | { kind: 'part' | 'section'; id: string; text: string }
  | { kind: 'paragraph' | 'item' | 'verbatim'; text: string };

const CENTERED = /^ {10,}\S/;
const SECTION = /^ {2}\d+\. [A-Z].*\.$/;
const LETTERED_ITEM = /^ {4}[a-z]\) /;

function slug(text: string): string {
  return text
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-|-$/g, '');
}

function toBlock(paragraph: string): LicenseBlock {
  const lines = paragraph.split('\n');
  const text = lines.map((line) => line.trim()).join(' ');
  if (lines.length === 1 && CENTERED.test(paragraph)) return { kind: 'part', id: slug(text), text };
  if (lines.length === 1 && SECTION.test(paragraph)) return { kind: 'section', id: slug(text), text };
  if (LETTERED_ITEM.test(paragraph)) return { kind: 'item', text };
  // Every line indented, or the copyright notice: the line breaks carry meaning.
  if (lines.every((line) => /^ {4}/.test(line)) || /^ {1}\S/.test(paragraph)) {
    return { kind: 'verbatim', text: lines.map((line) => line.trim()).join('\n') };
  }
  return { kind: 'paragraph', text };
}

/** Splits the plain-text license into blocks. Only line breaks and indents change, never a word. */
export function parseLicense(source: string): { title: string; version: string; blocks: LicenseBlock[] } {
  const [heading = '', ...rest] = source.trim().split(/\n\s*\n/);
  const [title = '', ...version] = heading.split('\n').map((line) => line.trim());
  const paragraphs = rest
    .map((paragraph) => paragraph.replace(/\s+$/, ''))
    .filter((paragraph) => paragraph !== '');
  return { title, version: version.join(' '), blocks: paragraphs.map(toBlock) };
}
