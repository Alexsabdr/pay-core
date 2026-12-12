/**
 * Guilloche: the engraved rosette pattern of banknotes. Every account gets its own, derived from its number,
 * so the cards are told apart at a glance without any images.
 *
 * Each curve is a hypotrochoid-like closed path: a circle whose radius breathes with two harmonics.
 */

function hash(seed: string): number {
  let h = 2166136261;
  for (let i = 0; i < seed.length; i++) {
    h ^= seed.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return h >>> 0;
}

function mulberry32(seed: number): () => number {
  let a = seed;
  return () => {
    a |= 0;
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

export interface GuillocheSpec {
  cx: number;
  cy: number;
  radius: number;
  lines?: number;
}

export function guillochePaths(seed: string, { cx, cy, radius, lines = 14 }: GuillocheSpec): string[] {
  const random = mulberry32(hash(seed));
  const k1 = 5 + Math.floor(random() * 9);
  const k2 = k1 * 2 + 1 + Math.floor(random() * 4);
  const a1 = 0.08 + random() * 0.1;
  const a2 = 0.03 + random() * 0.05;
  const twist = random() * Math.PI;
  const steps = 360;
  const paths: string[] = [];
  for (let line = 0; line < lines; line++) {
    const r0 = radius * (0.45 + (0.55 * line) / lines);
    const phase = (line / lines) * twist;
    let d = '';
    for (let i = 0; i <= steps; i++) {
      const t = (i / steps) * Math.PI * 2;
      const r = r0 * (1 + a1 * Math.sin(k1 * t + phase) + a2 * Math.cos(k2 * t - phase));
      const x = cx + r * Math.cos(t);
      const y = cy + r * Math.sin(t);
      d += `${i === 0 ? 'M' : 'L'}${x.toFixed(1)} ${y.toFixed(1)}`;
    }
    paths.push(`${d}Z`);
  }
  return paths;
}
