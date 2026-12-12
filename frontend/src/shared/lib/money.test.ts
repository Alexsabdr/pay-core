import { describe, expect, it } from 'vitest';
import { formatAccountNumber, formatMoney, MINUS, parseAmount, splitMoney } from './money';

describe('money', () => {
  it('formats kopecks as rubles', () => {
    expect(formatMoney(123456)).toBe('1\u00a0234,56\u00a0₽');
    expect(formatMoney(-5)).toBe(`${MINUS}0,05\u00a0₽`);
    expect(formatMoney(100, 'RUB', { signed: true })).toBe('+1,00\u00a0₽');
  });

  it('splits rubles and kopecks', () => {
    expect(splitMoney(-1234567)).toEqual({ sign: MINUS, whole: '12\u00a0345', fraction: '67' });
  });

  it('parses user input without floating point', () => {
    expect(parseAmount('1 234,5')).toBe(123450);
    expect(parseAmount('0.29')).toBe(29);
    expect(parseAmount('1234.567')).toBeNull();
    expect(parseAmount('0')).toBeNull();
    expect(parseAmount('-5')).toBeNull();
    expect(parseAmount('12a')).toBeNull();
  });

  it('groups account numbers', () => {
    expect(formatAccountNumber('40817810500000000001')).toBe('40817 810 5 0000 0000001');
    expect(formatAccountNumber('408178')).toBe('40817 8');
  });
});
