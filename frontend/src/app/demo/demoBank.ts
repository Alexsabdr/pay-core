import { tokenStore } from '@/entities/session';
import type { PaycoreApi } from '@/shared/api';
import { ApiError } from '@/shared/api';
import type { Account, Me, Stats, Transfer, TransferRequest } from '@/shared/api';
import { DECLINE_AT, REVIEW_AT, scoreTransfer } from './risk';
import { seedBank } from './seed';
import { maskName, post, type BankState, type DAccount, type DTransfer, type DUser } from './state';

const STORAGE_KEY = 'paycore.demo.v1';
const HOUR = 3_600_000;
const DAY = 24 * HOUR;
const moscowHour = new Intl.DateTimeFormat('en-GB', { hour: '2-digit', hourCycle: 'h23', timeZone: 'Europe/Moscow' });
const moscowDay = new Intl.DateTimeFormat('en-CA', { timeZone: 'Europe/Moscow' });

/**
 * The backend, re-created in the browser for the GitHub Pages demo: the same rules (ownership, blocked
 * accounts, holds, idempotency keys, double entry) and the same error codes, kept in localStorage.
 */
export class DemoBank implements PaycoreApi {
  private state: BankState;

  constructor(private readonly now: () => number = Date.now) {
    this.state = DemoBank.load() ?? seedBank(now());
    this.save();
  }

  static reset(): void {
    localStorage.removeItem(STORAGE_KEY);
  }

  private static load(): BankState | null {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      return raw ? (JSON.parse(raw) as BankState) : null;
    } catch {
      return null;
    }
  }

  private save(): void {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(this.state));
  }

  private async latency<T>(work: () => T): Promise<T> {
    await new Promise((r) => setTimeout(r, 180 + Math.random() * 220));
    return work();
  }

  private current(): DUser {
    const id = Number(tokenStore.get()?.replace('demo-token-', ''));
    const user = this.state.users.find((u) => u.id === id);
    if (!user) throw new ApiError(401, 'unauthorized', 'Сессия истекла, войдите снова');
    return user;
  }

  private admin(): DUser {
    const user = this.current();
    if (user.role !== 'ADMIN') throw new ApiError(403, 'forbidden', 'Недостаточно прав');
    return user;
  }

  private account(id: number): DAccount {
    return this.state.accounts.find((a) => a.id === id)!;
  }

  private user(id: number | null): DUser | undefined {
    return this.state.users.find((u) => u.id === id);
  }

  private meView(user: DUser): Me {
    return { id: user.id, username: user.username, fullName: user.fullName, role: user.role };
  }

  private accountView(a: DAccount): Account {
    return {
      id: a.id,
      number: a.number,
      title: a.title,
      currency: a.currency,
      balanceMinor: a.balance,
      reservedMinor: a.reserved,
      availableMinor: a.balance - a.reserved,
      status: a.status,
      openedAt: a.openedAt,
    };
  }

  private view(t: DTransfer, viewer: DUser): Transfer {
    const analyst = viewer.role === 'ADMIN';
    const from = this.account(t.fromId);
    const to = this.account(t.toId);
    const party = (a: DAccount) => {
      const own = a.ownerId === viewer.id;
      const owner = this.user(a.ownerId);
      const name =
        a.kind === 'SYSTEM' ? 'Пополнение' : own ? a.title : analyst ? owner!.fullName : maskName(owner!.fullName);
      return { accountId: a.id, accountNumber: a.number, name };
    };
    const out = from.ownerId === viewer.id;
    const inn = to.ownerId === viewer.id;
    return {
      id: t.id,
      kind: t.kind,
      status: t.status,
      direction: analyst || (out && inn) ? 'NONE' : out ? 'OUT' : 'IN',
      amountMinor: t.amount,
      currency: t.currency,
      description: t.description,
      from: party(from),
      to: party(to),
      riskScore: analyst ? t.riskScore : null,
      riskReasons: analyst ? t.riskReasons : [],
      decisionNote: t.decisionNote,
      createdAt: t.createdAt,
      completedAt: t.completedAt,
    };
  }

  login(username: string, password: string) {
    return this.latency(() => {
      const user = this.state.users.find((u) => u.username === username.trim().toLowerCase());
      if (!user || password !== 'demo') throw new ApiError(401, 'bad-credentials', 'Неверный логин или пароль');
      return {
        token: `demo-token-${user.id}`,
        expiresAt: new Date(this.now() + 8 * HOUR).toISOString(),
        user: this.meView(user),
      };
    });
  }

  me() {
    return this.latency(() => this.meView(this.current()));
  }

  accounts() {
    return this.latency(() => {
      const user = this.current();
      return this.state.accounts.filter((a) => a.ownerId === user.id).map((a) => this.accountView(a));
    });
  }

  openAccount(title: string) {
    return this.latency(() => {
      const user = this.current();
      if (this.state.accounts.filter((a) => a.ownerId === user.id).length >= 5) {
        throw new ApiError(422, 'rejected', 'Можно открыть не больше 5 счетов');
      }
      const account: DAccount = {
        id: Math.max(...this.state.accounts.map((a) => a.id)) + 1,
        number: `408178105${String(Math.floor(Math.random() * 1e11)).padStart(11, '0')}`,
        ownerId: user.id,
        kind: 'CLIENT',
        title,
        currency: 'RUB',
        balance: 0,
        reserved: 0,
        status: 'ACTIVE',
        openedAt: new Date(this.now()).toISOString(),
      };
      this.state.accounts.push(account);
      this.save();
      return this.accountView(account);
    });
  }

  statement(accountId: number, before?: number | null) {
    return this.latency(() => {
      const user = this.current();
      const account = this.state.accounts.find((a) => a.id === accountId && a.ownerId === user.id);
      if (!account) throw new ApiError(404, 'not-found', 'Счёт не найден');
      const page = this.state.entries
        .filter((e) => e.accountId === accountId && (before == null || e.id < before))
        .sort((a, b) => b.id - a.id)
        .slice(0, 31);
      const items = page.slice(0, 30).map((e) => {
        const t = this.state.transfers.find((x) => x.id === e.transferId)!;
        const other = this.account(t.fromId === accountId ? t.toId : t.fromId);
        const counterparty =
          other.kind === 'SYSTEM'
            ? 'Пополнение'
            : other.ownerId === user.id
              ? other.title
              : maskName(this.user(other.ownerId)!.fullName);
        return {
          entryId: e.id,
          transferId: t.id,
          amountMinor: e.amount,
          balanceAfterMinor: e.balanceAfter,
          postedAt: e.postedAt,
          counterparty,
          description: t.description,
        };
      });
      return { items, nextCursor: page.length > 30 ? items[items.length - 1].entryId : null };
    });
  }

  lookup(accountNumber: string) {
    return this.latency(() => {
      this.current();
      const account = this.state.accounts.find((a) => a.number === accountNumber && a.kind === 'CLIENT');
      if (!account) throw new ApiError(404, 'not-found', `Счёт не найден: ${accountNumber}`);
      return { accountNumber, name: maskName(this.user(account.ownerId)!.fullName) };
    });
  }

  transfer(request: TransferRequest, key: string) {
    return this.latency(() => {
      const user = this.current();
      const slot = `${user.id}:${key}`;
      const hash = JSON.stringify(request);
      const stored = this.state.idempotency[slot];
      if (stored) {
        if (stored.hash !== hash) {
          throw new ApiError(422, 'idempotency-key-reused', 'Этот Idempotency-Key уже использован для другого запроса');
        }
        return { transfer: JSON.parse(stored.body) as Transfer, replayed: true };
      }
      const result = this.view(this.execute(user, request), user);
      this.state.idempotency[slot] = { hash, body: JSON.stringify(result) };
      this.save();
      return { transfer: result, replayed: false };
    });
  }

  private execute(user: DUser, request: TransferRequest): DTransfer {
    const from = this.state.accounts.find((a) => a.id === request.fromAccountId && a.ownerId === user.id);
    if (!from) throw new ApiError(404, 'not-found', 'Счёт не найден');
    const to = this.state.accounts.find((a) => a.number === request.toAccountNumber && a.kind === 'CLIENT');
    if (!to) throw new ApiError(404, 'not-found', `Счёт не найден: ${request.toAccountNumber}`);
    if (from.id === to.id) throw new ApiError(422, 'rejected', 'Нельзя перевести на тот же счёт');
    for (const a of [from, to]) {
      if (a.status !== 'ACTIVE') throw new ApiError(422, 'account-blocked', `Счёт заблокирован: ${a.number}`);
    }
    const available = from.balance - from.reserved;
    if (available < request.amountMinor) throw new ApiError(422, 'insufficient-funds', 'Недостаточно средств на счёте');

    const now = this.now();
    const outgoing = this.state.transfers.filter((t) => t.fromId === from.id);
    const completed = outgoing.filter((t) => t.status === 'COMPLETED' && Date.parse(t.createdAt) > now - 30 * DAY);
    const risk = scoreTransfer({
      amount: request.amountMinor,
      available,
      accountAgeDays: Math.floor((now - Date.parse(from.openedAt)) / DAY),
      transfersLastHour: outgoing.filter((t) => t.status !== 'DECLINED' && Date.parse(t.createdAt) > now - HOUR).length,
      averageAmount: completed.length ? completed.reduce((s, t) => s + t.amount, 0) / completed.length : 0,
      newRecipient: !outgoing.some((t) => t.toId === to.id && t.status === 'COMPLETED'),
      hour: Number(moscowHour.format(now)),
    });

    const at = new Date(now).toISOString();
    const t: DTransfer = {
      id: crypto.randomUUID(),
      fromId: from.id,
      toId: to.id,
      amount: request.amountMinor,
      currency: from.currency,
      description: request.description?.trim() || null,
      kind: 'P2P',
      status: 'PENDING_REVIEW',
      riskScore: risk.score,
      riskReasons: risk.reasons,
      decisionNote: null,
      initiatedBy: user.id,
      reviewedBy: null,
      createdAt: at,
      completedAt: null,
    };
    this.state.transfers.push(t);
    if (risk.score >= DECLINE_AT) {
      t.status = 'DECLINED';
      t.decisionNote = 'Отклонён автоматически: высокий риск мошенничества';
      t.completedAt = at;
    } else if (risk.score >= REVIEW_AT) {
      from.reserved += t.amount;
    } else {
      post(this.state, t, at);
    }
    return t;
  }

  transfers(limit = 50) {
    return this.latency(() => {
      const user = this.current();
      const own = new Set(this.state.accounts.filter((a) => a.ownerId === user.id).map((a) => a.id));
      return this.state.transfers
        .filter((t) => own.has(t.fromId) || own.has(t.toId))
        .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
        .slice(0, limit)
        .map((t) => this.view(t, user));
    });
  }

  reviews() {
    return this.latency(() => {
      const analyst = this.admin();
      return this.state.transfers
        .filter((t) => t.status === 'PENDING_REVIEW')
        .sort((a, b) => a.createdAt.localeCompare(b.createdAt))
        .map((t) => this.view(t, analyst));
    });
  }

  private decide(id: string, approve: boolean, note: string): Transfer {
    const analyst = this.admin();
    const t = this.state.transfers.find((x) => x.id === id);
    if (!t) throw new ApiError(404, 'not-found', 'Перевод не найден');
    if (t.status !== 'PENDING_REVIEW') throw new ApiError(409, 'conflict', 'Перевод уже обработан');
    const at = new Date(this.now()).toISOString();
    if (approve) {
      post(this.state, t, at, true);
    } else {
      this.account(t.fromId).reserved -= t.amount;
      t.status = 'DECLINED';
      t.completedAt = at;
    }
    t.reviewedBy = analyst.id;
    if (note.trim()) t.decisionNote = note.trim();
    this.save();
    return this.view(t, analyst);
  }

  approve(id: string, note: string) {
    return this.latency(() => this.decide(id, true, note));
  }

  decline(id: string, note: string) {
    return this.latency(() => this.decide(id, false, note));
  }

  reconciliation() {
    return this.latency(() => {
      this.admin();
      const totals = new Map<number, number>();
      this.state.entries.forEach((e) => totals.set(e.accountId, (totals.get(e.accountId) ?? 0) + e.amount));
      const mismatches = this.state.accounts
        .filter((a) => a.balance !== (totals.get(a.id) ?? 0))
        .map((a) => ({ accountNumber: a.number, balance: a.balance, ledgerTotal: totals.get(a.id) ?? 0 }));
      const ledgerTotal = this.state.entries.reduce((s, e) => s + e.amount, 0);
      return {
        ledgerTotal,
        accountsChecked: this.state.accounts.length,
        mismatches,
        consistent: ledgerTotal === 0 && mismatches.length === 0,
      };
    });
  }

  stats() {
    return this.latency((): Stats => {
      this.admin();
      const now = this.now();
      const days = Array.from({ length: 14 }, (_, i) => ({
        date: moscowDay.format(now - (13 - i) * DAY),
        count: 0,
        volumeMinor: 0,
        reviewed: 0,
        declined: 0,
      }));
      const byStatus = { PENDING_REVIEW: 0, COMPLETED: 0, DECLINED: 0 };
      for (const t of this.state.transfers) {
        if (t.kind !== 'P2P') continue;
        const day = days.find((d) => d.date === moscowDay.format(Date.parse(t.createdAt)));
        if (!day) continue;
        day.count++;
        if (t.status === 'COMPLETED') day.volumeMinor += t.amount;
        if (t.reviewedBy != null || t.status === 'PENDING_REVIEW') day.reviewed++;
        if (t.status === 'DECLINED') day.declined++;
        byStatus[t.status]++;
      }
      return { days, byStatus };
    });
  }

  outbox() {
    return this.latency(() => {
      this.admin();
      return { pending: 0, dead: 0 };
    });
  }
}
