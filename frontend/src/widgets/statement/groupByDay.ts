import type { StatementLine } from '@/shared/api';
import { dayKey } from '@/shared/lib/dates';

export interface DayGroup {
  key: string;
  date: string;
  net: number;
  lines: StatementLine[];
}

/** Statement lines come newest first; groups keep that order and carry the day's net movement. */
export function groupByDay(lines: StatementLine[]): DayGroup[] {
  const groups: DayGroup[] = [];
  for (const line of lines) {
    const key = dayKey(line.postedAt);
    let group = groups.at(-1);
    if (!group || group.key !== key) {
      group = { key, date: line.postedAt, net: 0, lines: [] };
      groups.push(group);
    }
    group.lines.push(line);
    group.net += line.amountMinor;
  }
  return groups;
}
