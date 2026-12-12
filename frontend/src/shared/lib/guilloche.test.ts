import { describe, expect, it } from 'vitest';
import { guillochePaths } from './guilloche';

describe('guillochePaths', () => {
  const spec = { cx: 100, cy: 100, radius: 80, lines: 4 };

  it('is stable for the same account', () => {
    expect(guillochePaths('40817810500000000001', spec)).toEqual(guillochePaths('40817810500000000001', spec));
  });

  it('differs between accounts', () => {
    expect(guillochePaths('40817810500000000001', spec)).not.toEqual(guillochePaths('40817810500000000002', spec));
  });

  it('draws closed paths', () => {
    const paths = guillochePaths('x', spec);
    expect(paths).toHaveLength(4);
    paths.forEach((p) => expect(p.startsWith('M') && p.endsWith('Z')).toBe(true));
  });
});
