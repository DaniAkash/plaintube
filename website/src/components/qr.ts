import { encode } from 'uqr';

const QUIET_ZONE = 4;

export interface QrDrawing {
  size: number;
  path: string;
}

/** One SVG path with a square for each dark module. */
export function drawQrCode(text: string): QrDrawing {
  const { data, size } = encode(text, { ecc: 'M', border: QUIET_ZONE });
  const path = data
    .flatMap((row, y) => row.flatMap((dark, x) => (dark ? [`M${x} ${y}h1v1h-1z`] : [])))
    .join('');
  return { size, path };
}
