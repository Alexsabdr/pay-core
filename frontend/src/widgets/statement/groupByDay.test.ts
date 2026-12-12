import { describe, expect, it } from 'vitest';
import type { StatementLine } from '@/shared/api';
import { groupByDay } from './groupByDay';

const line = (entryId: number, postedAt: string, amountMinor: number): StatementLine => ({
  entryId,
  transferId: String(entryId),
  amountMinor,
  balanceAfterMinor: 0,
  postedAt,
  counterparty: 'x',
  description: null,
});

describe('groupByDay', () => {
  it('groups consecutive lines of one day and sums them', () => {
    const groups = groupByDay([
      line(3, '2026-12-10T15:00:00', -500),
      line(2, '2026-12-10T09:00:00', 2_000),
      line(1, '2026-12-08T12:00:00', 100),
    ]);
    expect(groups.map((g) => [g.key, g.net, g.lines.length])).toEqual([
      ['2026-12-10', 1_500, 2],
      ['2026-12-08', 100, 1],
    ]);
  });
});
