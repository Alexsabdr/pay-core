/**
 * The rule part of the Python scoring service, ported for the in-browser demo.
 * The real service blends these rules with a gradient boosting model; the demo uses rules only.
 */

export interface RiskInput {
  amount: number;
  available: number;
  accountAgeDays: number;
  transfersLastHour: number;
  averageAmount: number;
  newRecipient: boolean;
  hour: number;
}

interface Rule {
  weight: number;
  fires(f: RiskInput): boolean;
  reason(f: RiskInput): string;
}

const LARGE = 5_000_000;
const rub = (minor: number) => `${new Intl.NumberFormat('ru-RU').format(Math.round(minor / 100))} ₽`;
const spike = (f: RiskInput) => (f.averageAmount ? f.amount / f.averageAmount : 0);

const RULES: Rule[] = [
  {
    weight: 0.4,
    fires: (f) => spike(f) >= 5,
    reason: (f) => `Сумма в ${spike(f).toFixed(0)} раз больше обычной для клиента (${rub(f.averageAmount)})`,
  },
  {
    weight: 0.35,
    fires: (f) => f.available > 0 && f.amount >= 0.9 * f.available,
    reason: () => 'Переводится почти весь доступный остаток',
  },
  {
    weight: 0.35,
    fires: (f) => f.newRecipient && f.amount >= LARGE,
    reason: (f) => `Крупная сумма (${rub(f.amount)}) новому получателю`,
  },
  {
    weight: 0.3,
    fires: (f) => f.transfersLastHour >= 5,
    reason: (f) => `Много переводов за последний час: ${f.transfersLastHour}`,
  },
  { weight: 0.25, fires: (f) => f.accountAgeDays < 7, reason: (f) => `Счёт открыт ${f.accountAgeDays} дн. назад` },
  {
    weight: 0.15,
    fires: (f) => f.hour < 6,
    reason: (f) => `Ночной перевод (${String(f.hour).padStart(2, '0')}:00 по Москве)`,
  },
];

export const REVIEW_AT = 0.45;
export const DECLINE_AT = 0.8;

export function scoreTransfer(f: RiskInput): { score: number; reasons: string[] } {
  const fired = RULES.filter((r) => r.fires(f));
  const score = 1 - fired.reduce((clean, r) => clean * (1 - r.weight), 1);
  return { score: Math.round(score * 1000) / 1000, reasons: fired.map((r) => r.reason(f)) };
}
