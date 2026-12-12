import type {
  Account,
  LoginResult,
  Me,
  OutboxStatus,
  Reconciliation,
  Recipient,
  Statement,
  Stats,
  Transfer,
  TransferRequest,
} from './schemas';

/** Everything the UI needs from a bank. Implemented over HTTP and, for the demo, in the browser. */
export interface PaycoreApi {
  login(username: string, password: string): Promise<LoginResult>;
  me(): Promise<Me>;

  accounts(): Promise<Account[]>;
  openAccount(title: string): Promise<Account>;
  statement(accountId: number, before?: number | null): Promise<Statement>;
  lookup(accountNumber: string): Promise<Recipient>;

  /** The key makes a retry safe; `replayed` tells that the server returned the stored result of a previous try. */
  transfer(request: TransferRequest, idempotencyKey: string): Promise<{ transfer: Transfer; replayed: boolean }>;
  transfers(limit?: number): Promise<Transfer[]>;

  reviews(): Promise<Transfer[]>;
  approve(id: string, note: string): Promise<Transfer>;
  decline(id: string, note: string): Promise<Transfer>;
  reconciliation(): Promise<Reconciliation>;
  stats(): Promise<Stats>;
  outbox(): Promise<OutboxStatus>;
}

export interface TokenStore {
  get(): string | null;
  set(token: string | null): void;
}
