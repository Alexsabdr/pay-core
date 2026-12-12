import { z } from 'zod';

/** The API contract, checked at runtime: a renamed field on the server fails loudly here, not in a component. */

export const roleSchema = z.enum(['CLIENT', 'ADMIN']);

export const meSchema = z.object({
  id: z.number(),
  username: z.string(),
  fullName: z.string(),
  role: roleSchema,
});
export type Me = z.infer<typeof meSchema>;

export const loginSchema = z.object({ token: z.string(), expiresAt: z.string(), user: meSchema });
export type LoginResult = z.infer<typeof loginSchema>;

export const accountSchema = z.object({
  id: z.number(),
  number: z.string(),
  title: z.string(),
  currency: z.string(),
  balanceMinor: z.number(),
  reservedMinor: z.number(),
  availableMinor: z.number(),
  status: z.enum(['ACTIVE', 'BLOCKED']),
  openedAt: z.string(),
});
export type Account = z.infer<typeof accountSchema>;

export const transferStatusSchema = z.enum(['PENDING_REVIEW', 'COMPLETED', 'DECLINED']);
export type TransferStatus = z.infer<typeof transferStatusSchema>;

const partySchema = z.object({ accountId: z.number(), accountNumber: z.string(), name: z.string() });

export const transferSchema = z.object({
  id: z.string(),
  kind: z.enum(['P2P', 'DEPOSIT']),
  status: transferStatusSchema,
  direction: z.enum(['IN', 'OUT', 'NONE']),
  amountMinor: z.number(),
  currency: z.string(),
  description: z.string().nullable(),
  from: partySchema,
  to: partySchema,
  riskScore: z.number().nullable(),
  riskReasons: z.array(z.string()),
  decisionNote: z.string().nullable(),
  createdAt: z.string(),
  completedAt: z.string().nullable(),
});
export type Transfer = z.infer<typeof transferSchema>;

export const statementLineSchema = z.object({
  entryId: z.number(),
  transferId: z.string(),
  amountMinor: z.number(),
  balanceAfterMinor: z.number(),
  postedAt: z.string(),
  counterparty: z.string(),
  description: z.string().nullable(),
});
export type StatementLine = z.infer<typeof statementLineSchema>;

export const statementSchema = z.object({ items: z.array(statementLineSchema), nextCursor: z.number().nullable() });
export type Statement = z.infer<typeof statementSchema>;

export const recipientSchema = z.object({ accountNumber: z.string(), name: z.string() });
export type Recipient = z.infer<typeof recipientSchema>;

export const reconciliationSchema = z.object({
  ledgerTotal: z.number(),
  accountsChecked: z.number(),
  mismatches: z.array(z.object({ accountNumber: z.string(), balance: z.number(), ledgerTotal: z.number() })),
  consistent: z.boolean(),
});
export type Reconciliation = z.infer<typeof reconciliationSchema>;

export const statsSchema = z.object({
  days: z.array(
    z.object({
      date: z.string(),
      count: z.number(),
      volumeMinor: z.number(),
      reviewed: z.number(),
      declined: z.number(),
    }),
  ),
  byStatus: z.record(transferStatusSchema, z.number()),
});
export type Stats = z.infer<typeof statsSchema>;

export const outboxSchema = z.object({ pending: z.number(), dead: z.number() });
export type OutboxStatus = z.infer<typeof outboxSchema>;

export interface TransferRequest {
  fromAccountId: number;
  toAccountNumber: string;
  amountMinor: number;
  description?: string;
}
