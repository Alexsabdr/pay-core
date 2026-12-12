import { post, SETTLEMENT_ID, type BankState, type DAccount, type DTransfer } from './state';

/** Deterministic history: the same demo for every visitor, with two months of statements behind it. */

function seeded(seed: number): () => number {
  let a = seed;
  return () => {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const DAY = 86_400_000;
const HISTORY_DAYS = 60;

const PAYMENTS = [
  'За ужин',
  'Кофе',
  'Такси до дома',
  'Билеты в кино',
  'Половина за продукты',
  'Подарок',
  'Скинулись на день рождения',
  'За концерт',
  'Обед',
  'Долг',
  null,
];

export function seedBank(now: number): BankState {
  const random = seeded(20261213);
  const opened = new Date(now - 420 * DAY).toISOString();
  const number = () => `408178105${String(Math.floor(random() * 1e11)).padStart(11, '0')}`;
  const account = (id: number, ownerId: number, title: string): DAccount => ({
    id,
    number: number(),
    ownerId,
    kind: 'CLIENT',
    title,
    currency: 'RUB',
    balance: 0,
    reserved: 0,
    status: 'ACTIVE',
    openedAt: opened,
  });

  const state: BankState = {
    users: [
      { id: 1, username: 'analyst', fullName: 'Мария Соколова', role: 'ADMIN' },
      { id: 2, username: 'anna', fullName: 'Анна Смирнова', role: 'CLIENT' },
      { id: 3, username: 'ivan', fullName: 'Иван Петров', role: 'CLIENT' },
      { id: 4, username: 'olga', fullName: 'Ольга Кузнецова', role: 'CLIENT' },
    ],
    accounts: [
      {
        id: SETTLEMENT_ID,
        number: '30102810000000000001',
        ownerId: null,
        kind: 'SYSTEM',
        title: 'Расчётный счёт банка',
        currency: 'RUB',
        balance: 0,
        reserved: 0,
        status: 'ACTIVE',
        openedAt: opened,
      },
      account(2, 2, 'Основной'),
      account(3, 2, 'Накопления'),
      account(4, 3, 'Зарплатный'),
      account(5, 4, 'Основной'),
    ],
    transfers: [],
    entries: [],
    idempotency: {},
    nextEntryId: 1,
  };

  let seq = 0;
  const transfer = (
    fromId: number,
    toId: number,
    amount: number,
    at: number,
    extra: Partial<DTransfer> = {},
  ): DTransfer => {
    const t: DTransfer = {
      id: `00000000-0000-4000-8000-${String(++seq).padStart(12, '0')}`,
      fromId,
      toId,
      amount,
      currency: 'RUB',
      description: null,
      kind: fromId === SETTLEMENT_ID ? 'DEPOSIT' : 'P2P',
      status: 'PENDING_REVIEW',
      riskScore: fromId === SETTLEMENT_ID ? null : 0,
      riskReasons: [],
      decisionNote: null,
      initiatedBy: state.accounts.find((a) => a.id === fromId)?.ownerId ?? 1,
      reviewedBy: null,
      createdAt: new Date(at).toISOString(),
      completedAt: null,
      ...extra,
    };
    state.transfers.push(t);
    return t;
  };
  const complete = (t: DTransfer) => post(state, t, t.createdAt);
  const balance = (id: number) => state.accounts.find((a) => a.id === id)!.balance;

  const clientAccounts = [2, 4, 5];
  for (let d = HISTORY_DAYS; d >= 1; d--) {
    const dayStart = now - d * DAY;
    const date = new Date(dayStart).getDate();
    // Times only move forward, so ledger ids and timestamps agree and statement days never interleave.
    let clock = dayStart - (dayStart % DAY);
    const at = (hour: number) => {
      const wanted = dayStart - (dayStart % DAY) + hour * 3_600_000 + Math.floor(random() * 3_000_000);
      clock = Math.max(wanted, clock + 600_000);
      return clock;
    };

    if (d % 9 === 0) {
      transfer(5, 2, 4_000_000, at(2), {
        status: 'DECLINED',
        riskScore: 0.86,
        completedAt: new Date(at(2)).toISOString(),
        riskReasons: [
          'Сумма в 27 раз больше обычной для клиента (1 480 ₽)',
          'Переводится почти весь доступный остаток',
          'Ночной перевод (02:00 по Москве)',
        ],
        decisionNote: 'Отклонён автоматически: высокий риск мошенничества',
      });
    }
    if (date === 5 || date === 20) {
      complete(transfer(SETTLEMENT_ID, 2, 9_500_000, at(7), { description: 'Зарплата' }));
      complete(transfer(SETTLEMENT_ID, 4, 7_800_000, at(7), { description: 'Зарплата' }));
    }
    if (date === 10) complete(transfer(SETTLEMENT_ID, 5, 5_200_000, at(8), { description: 'Стипендия' }));
    if (date === 21) complete(transfer(2, 3, 1_500_000, at(9), { description: 'Отложить' }));

    const count = Math.floor(random() * 4);
    for (let i = 0; i < count; i++) {
      const from = clientAccounts[Math.floor(random() * 3)];
      const to = clientAccounts.filter((a) => a !== from)[Math.floor(random() * 2)];
      const amount = Math.round(Math.exp(Math.log(150_000) + (random() - 0.5) * 2.2) / 100) * 100;
      if (balance(from) < amount) continue;
      const description = PAYMENTS[Math.floor(random() * PAYMENTS.length)];
      complete(
        transfer(from, to, amount, at(10 + Math.floor(random() * 12)), {
          description,
          riskScore: Math.round(random() * 150) / 1000,
        }),
      );
    }
    if (d % 13 === 0 && balance(4) > 3_000_000) {
      const t = transfer(4, 5, 2_600_000, at(13), {
        description: 'Аренда',
        riskScore: 0.61,
        reviewedBy: 1,
        riskReasons: ['Крупная сумма (26 000 ₽) новому получателю'],
        decisionNote: 'Клиент подтвердил по телефону',
      });
      complete(t);
    }
  }

  // Waiting for the analyst right now: money is held on the senders' accounts.
  const hold = (
    fromId: number,
    toId: number,
    amount: number,
    minutesAgo: number,
    description: string | null,
    score: number,
    reasons: string[],
  ) => {
    const t = transfer(fromId, toId, amount, now - minutesAgo * 60_000, {
      description,
      riskScore: score,
      riskReasons: reasons,
    });
    state.accounts.find((a) => a.id === fromId)!.reserved += amount;
    return t;
  };
  if (balance(4) > 6_500_000) {
    hold(4, 2, 6_000_000, 18, 'Возврат долга', 0.61, [
      'Сумма в 31 раз больше обычной для клиента (1 940 ₽)',
      'Крупная сумма (60 000 ₽) новому получателю',
    ]);
  }
  if (balance(2) > 2_000_000) {
    hold(2, 5, Math.min(balance(2) - 50_000, 9_000_000), 47, null, 0.72, [
      'Переводится почти весь доступный остаток',
      'Сумма в 45 раз больше обычной для клиента (1 610 ₽)',
    ]);
  }
  return state;
}
