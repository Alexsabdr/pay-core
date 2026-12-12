import { beforeEach, describe, expect, it } from 'vitest';
import { tokenStore } from '@/entities/session';
import { DemoBank } from './demoBank';

const NOW = Date.parse('2026-12-10T12:00:00Z');

async function as(bank: DemoBank, username: string) {
  const { token } = await bank.login(username, 'demo');
  tokenStore.set(token);
}

describe('DemoBank', () => {
  let bank: DemoBank;

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    bank = new DemoBank(() => NOW);
  });

  it('keeps the ledger balanced after the seed', async () => {
    await as(bank, 'analyst');
    const report = await bank.reconciliation();
    expect(report.consistent).toBe(true);
    expect((await bank.reviews()).length).toBeGreaterThan(0);
  });

  it('moves money once per idempotency key', async () => {
    await as(bank, 'olga');
    const [olga] = await bank.accounts();
    await as(bank, 'anna');
    const [anna] = await bank.accounts();
    const request = { fromAccountId: anna.id, toAccountNumber: olga.number, amountMinor: 10_000 };

    const first = await bank.transfer(request, 'key-12345678');
    const again = await bank.transfer(request, 'key-12345678');
    expect(again.replayed).toBe(true);
    expect(again.transfer.id).toBe(first.transfer.id);
    const [after] = await bank.accounts();
    expect(after.balanceMinor).toBe(anna.balanceMinor - 10_000);

    await expect(bank.transfer({ ...request, amountMinor: 1 }, 'key-12345678')).rejects.toMatchObject({
      code: 'idempotency-key-reused',
    });
  });

  it('rejects spending more than is available', async () => {
    await as(bank, 'anna');
    const [anna] = await bank.accounts();
    await expect(
      bank.transfer({ fromAccountId: anna.id, toAccountNumber: '40817810500000000000', amountMinor: 1 }, 'k-00000001'),
    ).rejects.toMatchObject({ status: 404 });
    await as(bank, 'ivan');
    const [ivan] = await bank.accounts();
    await expect(
      bank.transfer(
        { fromAccountId: ivan.id, toAccountNumber: anna.number, amountMinor: ivan.availableMinor + 1 },
        'k-00000002',
      ),
    ).rejects.toMatchObject({ code: 'insufficient-funds' });
  });

  it('lets only analysts decide, once', async () => {
    await as(bank, 'anna');
    await expect(bank.reviews()).rejects.toMatchObject({ status: 403 });
    await as(bank, 'analyst');
    const [first] = await bank.reviews();
    const approved = await bank.approve(first.id, 'Проверено');
    expect(approved.status).toBe('COMPLETED');
    await expect(bank.decline(first.id, 'поздно')).rejects.toMatchObject({ status: 409 });
    expect((await bank.reconciliation()).consistent).toBe(true);
  });
});

describe('DemoBank history', () => {
  it('posts entries in time order, so statement days do not interleave', async () => {
    localStorage.clear();
    const bank = new DemoBank(() => NOW);
    await as(bank, 'anna');
    const [main] = await bank.accounts();
    const { items } = await bank.statement(main.id);
    const times = items.map((i) => Date.parse(i.postedAt));
    expect(times).toEqual([...times].sort((a, b) => b - a));
  });
});
