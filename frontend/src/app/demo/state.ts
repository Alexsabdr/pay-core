/** The in-browser bank's tables. Shapes follow the backend's database, not its API. */

export type Role = 'CLIENT' | 'ADMIN';

export interface DUser {
  id: number;
  username: string;
  fullName: string;
  role: Role;
}

export interface DAccount {
  id: number;
  number: string;
  ownerId: number | null;
  kind: 'CLIENT' | 'SYSTEM';
  title: string;
  currency: string;
  balance: number;
  reserved: number;
  status: 'ACTIVE' | 'BLOCKED';
  openedAt: string;
}

export interface DTransfer {
  id: string;
  fromId: number;
  toId: number;
  amount: number;
  currency: string;
  description: string | null;
  kind: 'P2P' | 'DEPOSIT';
  status: 'PENDING_REVIEW' | 'COMPLETED' | 'DECLINED';
  riskScore: number | null;
  riskReasons: string[];
  decisionNote: string | null;
  initiatedBy: number;
  reviewedBy: number | null;
  createdAt: string;
  completedAt: string | null;
}

export interface DEntry {
  id: number;
  transferId: string;
  accountId: number;
  amount: number;
  balanceAfter: number;
  postedAt: string;
}

export interface BankState {
  users: DUser[];
  accounts: DAccount[];
  transfers: DTransfer[];
  entries: DEntry[];
  /** `${userId}:${key}` → request hash and the stored response. */
  idempotency: Record<string, { hash: string; body: string }>;
  nextEntryId: number;
}

export const SETTLEMENT_ID = 1;

export function maskName(fullName: string): string {
  const [first, last] = fullName.trim().split(/\s+/);
  return last ? `${first} ${last[0]}.` : first;
}

/**
 * Double entry, as in LedgerPoster: two entries that sum to zero, balances updated with them.
 * `fromReserve` spends money that was held for a review.
 */
export function post(state: BankState, t: DTransfer, at: string, fromReserve = false): void {
  const from = state.accounts.find((a) => a.id === t.fromId)!;
  const to = state.accounts.find((a) => a.id === t.toId)!;
  if (fromReserve) from.reserved -= t.amount;
  from.balance -= t.amount;
  to.balance += t.amount;
  state.entries.push(
    {
      id: state.nextEntryId++,
      transferId: t.id,
      accountId: from.id,
      amount: -t.amount,
      balanceAfter: from.balance,
      postedAt: at,
    },
    {
      id: state.nextEntryId++,
      transferId: t.id,
      accountId: to.id,
      amount: t.amount,
      balanceAfter: to.balance,
      postedAt: at,
    },
  );
  t.status = 'COMPLETED';
  t.completedAt = at;
}
