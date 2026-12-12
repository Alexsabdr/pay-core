import { z } from 'zod';
import { apiBase } from '@/shared/config/env';
import type { PaycoreApi, TokenStore } from './contract';
import { ApiError, problemCode } from './errors';
import {
  accountSchema,
  loginSchema,
  meSchema,
  outboxSchema,
  reconciliationSchema,
  recipientSchema,
  statementSchema,
  statsSchema,
  transferSchema,
} from './schemas';

type Options = RequestInit & { query?: Record<string, string | number | null | undefined> };

export function createHttpApi(tokens: TokenStore, onUnauthorized: () => void): PaycoreApi {
  async function call(path: string, options: Options = {}): Promise<Response> {
    const { query, ...init } = options;
    const params = new URLSearchParams();
    Object.entries(query ?? {}).forEach(([k, v]) => v != null && params.append(k, String(v)));
    const token = tokens.get();
    let response: Response;
    try {
      response = await fetch(`${apiBase}${path}${params.size ? `?${params}` : ''}`, {
        ...init,
        headers: {
          Accept: 'application/json',
          'Content-Type': 'application/json',
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
          ...init.headers,
        },
      });
    } catch {
      throw new ApiError(0, 'network', 'Нет связи с сервером');
    }
    if (response.status === 401 && token) onUnauthorized();
    if (!response.ok) {
      const problem = (await response.json().catch(() => ({}))) as { type?: string; detail?: string; title?: string };
      throw new ApiError(response.status, problemCode(problem.type), problem.detail ?? problem.title ?? 'Ошибка');
    }
    return response;
  }

  async function json<T>(schema: z.ZodType<T>, path: string, options?: Options): Promise<T> {
    return schema.parse(await (await call(path, options)).json());
  }

  const post = (body: unknown): RequestInit => ({ method: 'POST', body: JSON.stringify(body) });

  return {
    login: (username, password) => json(loginSchema, '/auth/login', post({ username, password })),
    me: () => json(meSchema, '/me'),
    accounts: () => json(z.array(accountSchema), '/accounts'),
    openAccount: (title) => json(accountSchema, '/accounts', post({ title })),
    statement: (accountId, before) =>
      json(statementSchema, `/accounts/${accountId}/statement`, { query: { before, size: 30 } }),
    lookup: (number) => json(recipientSchema, '/accounts/lookup', { query: { number } }),
    async transfer(request, idempotencyKey) {
      const response = await call('/transfers', { ...post(request), headers: { 'Idempotency-Key': idempotencyKey } });
      return {
        transfer: transferSchema.parse(await response.json()),
        replayed: response.headers.get('Idempotent-Replayed') === 'true',
      };
    },
    transfers: (limit = 50) => json(z.array(transferSchema), '/transfers', { query: { limit } }),
    reviews: () => json(z.array(transferSchema), '/admin/reviews'),
    approve: (id, note) => json(transferSchema, `/admin/transfers/${id}/approve`, post({ note })),
    decline: (id, note) => json(transferSchema, `/admin/transfers/${id}/decline`, post({ note })),
    reconciliation: () => json(reconciliationSchema, '/admin/reconciliation'),
    stats: () => json(statsSchema, '/admin/stats'),
    outbox: () => json(outboxSchema, '/admin/outbox'),
  };
}
