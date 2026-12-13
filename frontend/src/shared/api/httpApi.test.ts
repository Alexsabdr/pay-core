import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from './errors';
import { createHttpApi } from './httpApi';

const transfer = {
  id: 't-1',
  kind: 'P2P',
  status: 'COMPLETED',
  direction: 'OUT',
  amountMinor: 100,
  currency: 'RUB',
  description: null,
  from: { accountId: 1, accountNumber: '40817810500000000001', name: 'Основной' },
  to: { accountId: 2, accountNumber: '40817810500000000002', name: 'Иван П.' },
  riskScore: null,
  riskReasons: [],
  decisionNote: null,
  createdAt: '2026-12-10T10:00:00Z',
  completedAt: '2026-12-10T10:00:00Z',
};

function respond(status: number, body: unknown, headers: Record<string, string> = {}) {
  const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify(body), { status, headers }));
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

const tokens = { get: () => 'secret-token', set: () => {} };

describe('http api', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('sends the token and the idempotency key, and reports a replay', async () => {
    const fetchMock = respond(201, transfer, { 'Idempotent-Replayed': 'true' });
    const result = await createHttpApi(tokens, () => {}).transfer(
      { fromAccountId: 1, toAccountNumber: '40817810500000000002', amountMinor: 100 },
      'key-123',
    );
    expect(result.replayed).toBe(true);
    const headers = fetchMock.mock.calls[0][1].headers as Record<string, string>;
    expect(headers.Authorization).toBe('Bearer secret-token');
    expect(headers['Idempotency-Key']).toBe('key-123');
  });

  it('turns a problem response into an ApiError with its code', async () => {
    respond(422, {
      type: 'https://paycore.local/problems/insufficient-funds',
      detail: 'Недостаточно средств на счёте',
    });
    const error = await createHttpApi(tokens, () => {})
      .accounts()
      .catch((e: unknown) => e);
    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 422, code: 'insufficient-funds', message: 'Недостаточно средств на счёте' });
  });

  it('reports an expired session', async () => {
    respond(401, {});
    const onUnauthorized = vi.fn();
    await createHttpApi(tokens, onUnauthorized)
      .me()
      .catch(() => {});
    expect(onUnauthorized).toHaveBeenCalledOnce();
  });

  it('marks network failures as retryable', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('offline')));
    const error = await createHttpApi(tokens, () => {})
      .accounts()
      .catch((e: unknown) => e);
    expect((error as ApiError).isNetwork).toBe(true);
  });
});
