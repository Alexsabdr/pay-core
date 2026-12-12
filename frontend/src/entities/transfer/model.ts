import type { Transfer, TransferStatus } from '@/shared/api';

export const STATUS_LABEL: Record<TransferStatus, string> = {
  PENDING_REVIEW: 'На проверке',
  COMPLETED: 'Проведён',
  DECLINED: 'Отклонён',
};

export const STATUS_TONE: Record<TransferStatus, 'green' | 'amber' | 'red'> = {
  PENDING_REVIEW: 'amber',
  COMPLETED: 'green',
  DECLINED: 'red',
};

/** The amount from the viewer's side: minus when money leaves them. */
export function signedAmount(t: Transfer): number {
  return t.direction === 'OUT' ? -t.amountMinor : t.amountMinor;
}

export function counterparty(t: Transfer): string {
  return t.direction === 'IN' ? t.from.name : t.to.name;
}

export const transferKeys = {
  recent: ['transfers'] as const,
  reviews: ['reviews'] as const,
};
