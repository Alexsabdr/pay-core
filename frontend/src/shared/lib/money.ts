/**
 * Money travels as integer kopecks ("minor units") end to end. Floats appear only on the way to the screen,
 * and parsing goes straight from text to kopecks without a float in between.
 */

const groups = new Intl.NumberFormat('ru-RU', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

export const MINUS = '−';

export function formatMoney(minor: number, currency = 'RUB', options: { signed?: boolean } = {}): string {
  const sign = minor < 0 ? MINUS : options.signed && minor > 0 ? '+' : '';
  const symbol = currency === 'RUB' ? '₽' : currency;
  return `${sign}${groups.format(Math.abs(minor) / 100)}\u00a0${symbol}`;
}

/** Splits for typography: the rubles big, the kopecks small. */
export function splitMoney(minor: number): { sign: string; whole: string; fraction: string } {
  const abs = Math.abs(minor);
  return {
    sign: minor < 0 ? MINUS : '',
    whole: new Intl.NumberFormat('ru-RU').format(Math.floor(abs / 100)),
    fraction: String(abs % 100).padStart(2, '0'),
  };
}

/** "1 234,5" or "1234.50" → 123450. Returns null for anything that is not a positive amount with ≤ 2 decimals. */
export function parseAmount(text: string): number | null {
  const cleaned = text.replace(/[\s\u00a0₽]/g, '').replace(',', '.');
  const match = /^(\d{1,12})(?:\.(\d{0,2}))?$/.exec(cleaned);
  if (!match) return null;
  const minor = Number(match[1]) * 100 + Number((match[2] ?? '').padEnd(2, '0'));
  return minor > 0 ? minor : null;
}

/** 40817810500000000001 → "40817 810 5 0000 0000001": the way account numbers are printed in Russia. */
export function formatAccountNumber(number: string): string {
  const digits = number.replace(/\D/g, '');
  const cuts = [5, 8, 9, 13];
  const parts: string[] = [];
  let start = 0;
  for (const cut of cuts) {
    if (digits.length <= start) break;
    parts.push(digits.slice(start, cut));
    start = cut;
  }
  if (digits.length > start) parts.push(digits.slice(start));
  return parts.join(' ');
}

export function shortAccount(number: string): string {
  return `•• ${number.slice(-4)}`;
}
