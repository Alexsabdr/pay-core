import { describe, expect, it } from 'vitest';
import { ApiError, type Transfer } from '@/shared/api';
import { initial, reduce } from './transferFlow';

describe('transfer flow', () => {
  it('keeps the idempotency key through a network failure and retry', () => {
    let step = initial();
    const key = step.key;
    step = reduce(reduce(step, { type: 'review' }), { type: 'send' });
    step = reduce(step, { type: 'error', error: new ApiError(0, 'network', 'offline') });
    expect(step).toMatchObject({ name: 'failed', retryable: true, key });
    step = reduce(step, { type: 'send' });
    expect(step).toMatchObject({ name: 'sending', key });
  });

  it('does not offer to repeat a refusal', () => {
    let step = reduce(reduce(initial(), { type: 'review' }), { type: 'send' });
    step = reduce(step, { type: 'error', error: new ApiError(422, 'insufficient-funds', 'Недостаточно средств') });
    expect(step).toMatchObject({ name: 'failed', retryable: false });
  });

  it('uses a new key once the form is changed after a failure', () => {
    let step = reduce(reduce(initial(), { type: 'review' }), { type: 'send' });
    const key = step.key;
    step = reduce(step, { type: 'error', error: new ApiError(422, 'rejected', 'нет') });
    step = reduce(step, { type: 'edited' });
    expect(step.name).toBe('edit');
    expect(step.key).not.toBe(key);
  });

  it('finishes with the transfer', () => {
    const transfer = { id: 't1', status: 'COMPLETED' } as Transfer;
    const step = reduce(reduce(reduce(initial(), { type: 'review' }), { type: 'send' }), {
      type: 'sent',
      transfer,
      replayed: true,
    });
    expect(step).toMatchObject({ name: 'done', replayed: true, transfer });
  });
});
