import { describe, expect, it } from 'vitest';
import { DECLINE_AT, REVIEW_AT, scoreTransfer, type RiskInput } from './risk';

const usual: RiskInput = {
  amount: 250_000,
  available: 8_000_000,
  accountAgeDays: 900,
  transfersLastHour: 0,
  averageAmount: 300_000,
  newRecipient: false,
  hour: 14,
};

describe('demo risk rules', () => {
  it('lets a usual payment through', () => {
    expect(scoreTransfer(usual)).toEqual({ score: 0, reasons: [] });
  });

  it('sends a large payment to a new person for review', () => {
    const result = scoreTransfer({ ...usual, amount: 6_000_000, newRecipient: true });
    expect(result.score).toBeGreaterThanOrEqual(REVIEW_AT);
    expect(result.score).toBeLessThan(DECLINE_AT);
    expect(result.reasons[0]).toMatch(/^Сумма в 20 раз/);
  });

  it('declines what looks like an account takeover', () => {
    const result = scoreTransfer({
      ...usual,
      amount: 7_900_000,
      newRecipient: true,
      hour: 3,
      transfersLastHour: 6,
    });
    expect(result.score).toBeGreaterThanOrEqual(DECLINE_AT);
    expect(result.reasons).toHaveLength(5);
  });
});
