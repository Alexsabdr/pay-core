import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useMemo, useReducer, useState } from 'react';
import { accountKeys } from '@/entities/account';
import { STATUS_LABEL, STATUS_TONE, transferKeys } from '@/entities/transfer';
import { api, type Account, type Transfer } from '@/shared/api';
import { formatAccountNumber, formatMoney, parseAmount, shortAccount } from '@/shared/lib/money';
import { Amount, Button, Drawer, Field, Stamp } from '@/shared/ui';
import { initial, reduce } from './transferFlow';
import styles from './TransferDrawer.module.css';

interface Props {
  open: boolean;
  onClose: () => void;
  accounts: Account[];
  fromId?: number;
}

export function TransferDrawer({ open, onClose, accounts, fromId }: Props) {
  return (
    <Drawer open={open} title="Перевод" onClose={onClose}>
      <TransferForm accounts={accounts} initialFrom={fromId ?? accounts[0]?.id} onClose={onClose} />
    </Drawer>
  );
}

function TransferForm({
  accounts,
  initialFrom,
  onClose,
}: {
  accounts: Account[];
  initialFrom?: number;
  onClose: () => void;
}) {
  const queries = useQueryClient();
  const [step, dispatch] = useReducer(reduce, undefined, initial);
  const [fromId, setFromId] = useState(initialFrom);
  const [to, setTo] = useState('');
  const [amountText, setAmountText] = useState('');
  const [description, setDescription] = useState('');

  const from = accounts.find((a) => a.id === fromId);
  const amount = parseAmount(amountText);
  const recipientNumber = to.replace(/\D/g, '');
  const ownTarget = accounts.find((a) => a.number === recipientNumber);

  const recent = useQuery({ queryKey: transferKeys.recent, queryFn: () => api().transfers(50) });
  const lookup = useQuery({
    queryKey: ['lookup', recipientNumber],
    queryFn: () => api().lookup(recipientNumber),
    enabled: recipientNumber.length === 20 && !ownTarget,
    retry: false,
    staleTime: 60_000,
  });

  const recentRecipients = useMemo(() => {
    const seen = new Map<string, string>();
    for (const t of recent.data ?? []) {
      if (t.direction === 'OUT' && t.kind === 'P2P' && !seen.has(t.to.accountNumber)) {
        seen.set(t.to.accountNumber, t.to.name);
      }
    }
    return [...seen].slice(0, 4);
  }, [recent.data]);

  const edit = (apply: () => void) => {
    apply();
    dispatch({ type: 'edited' });
  };

  const amountError =
    amountText && amount === null
      ? 'Введите сумму, например 1 500 или 99,90'
      : amount && from && amount > from.availableMinor
        ? `Доступно только ${formatMoney(from.availableMinor)}`
        : null;
  const recipientError =
    recipientNumber.length === 20 && recipientNumber === from?.number
      ? 'Это счёт списания'
      : lookup.isError
        ? 'Такого счёта нет'
        : null;
  const recipientName = ownTarget ? `Ваш счёт «${ownTarget.title}»` : lookup.data?.name;
  const ready = from && amount && !amountError && !recipientError && recipientName;

  const send = async () => {
    if (!from || !amount) return;
    dispatch({ type: 'send' });
    try {
      const result = await api().transfer(
        { fromAccountId: from.id, toAccountNumber: recipientNumber, amountMinor: amount, description },
        step.key,
      );
      dispatch({ type: 'sent', ...result });
      await Promise.all([
        queries.invalidateQueries({ queryKey: accountKeys.all }),
        queries.invalidateQueries({ queryKey: ['statement'] }),
        queries.invalidateQueries({ queryKey: transferKeys.recent }),
      ]);
    } catch (error) {
      dispatch({ type: 'error', error });
    }
  };

  if (step.name === 'done') return <Result transfer={step.transfer} replayed={step.replayed} onClose={onClose} />;

  if (step.name === 'confirm' || step.name === 'sending' || step.name === 'failed') {
    return (
      <div className={styles.body}>
        <section className={styles.order} aria-label="Проверьте перевод">
          <div className={styles.orderTitle}>Платёжное поручение</div>
          <Row label="Со счёта">
            {from?.title} <span className={styles.mono}>{shortAccount(from?.number ?? '')}</span>
          </Row>
          <Row label="Получатель">{recipientName}</Row>
          <Row label="Счёт получателя">
            <span className={styles.mono}>{formatAccountNumber(recipientNumber)}</span>
          </Row>
          {description && <Row label="Назначение">{description}</Row>}
          <div className={styles.orderSum}>
            <Amount minor={amount ?? 0} size="hero" />
          </div>
          <div className={styles.key} title="Повторная отправка с этим ключом не спишет деньги второй раз">
            Ключ идемпотентности <span className={styles.mono}>{step.key.slice(0, 8)}</span>
          </div>
        </section>

        {step.name === 'failed' && (
          <div className={styles.failure} role="alert">
            {step.error.message}
            {step.retryable && (
              <div className={styles.failureHint}>
                Неизвестно, дошёл ли запрос. Повтор безопасен: он уйдёт с тем же ключом.
              </div>
            )}
          </div>
        )}

        <div className={styles.actions}>
          <Button variant="quiet" onClick={() => dispatch({ type: 'back' })} disabled={step.name === 'sending'}>
            Изменить
          </Button>
          {(step.name !== 'failed' || step.retryable) && (
            <Button variant="primary" onClick={send} busy={step.name === 'sending'}>
              {step.name === 'failed' ? 'Повторить' : 'Отправить'}
            </Button>
          )}
        </div>
      </div>
    );
  }

  return (
    <form
      className={styles.body}
      onSubmit={(e) => {
        e.preventDefault();
        if (ready) dispatch({ type: 'review' });
      }}
    >
      <fieldset className={styles.sources}>
        <legend>Откуда</legend>
        {accounts.map((a) => (
          <label key={a.id} className={`${styles.source} ${a.id === fromId ? styles.sourceActive : ''}`}>
            <input
              type="radio"
              name="from"
              checked={a.id === fromId}
              disabled={a.status !== 'ACTIVE'}
              onChange={() => edit(() => setFromId(a.id))}
            />
            <span>{a.title}</span>
            <span className={styles.mono}>{shortAccount(a.number)}</span>
            <Amount minor={a.availableMinor} size="small" />
          </label>
        ))}
      </fieldset>

      <Field
        label="Куда — номер счёта"
        inputMode="numeric"
        autoComplete="off"
        placeholder="40817 810 …"
        value={formatAccountNumber(to)}
        onChange={(e) => edit(() => setTo(e.target.value.replace(/\D/g, '').slice(0, 20)))}
        error={recipientError}
        hint={
          recipientName ? <span className={styles.recipient}>{recipientName}</span> : lookup.isFetching ? 'Ищем…' : null
        }
      />
      <div className={styles.chips}>
        {accounts
          .filter((a) => a.id !== fromId)
          .map((a) => (
            <button key={a.id} type="button" className={styles.chip} onClick={() => edit(() => setTo(a.number))}>
              {a.title}
            </button>
          ))}
        {recentRecipients.map(([number, name]) => (
          <button key={number} type="button" className={styles.chip} onClick={() => edit(() => setTo(number))}>
            {name}
          </button>
        ))}
      </div>

      <Field
        label="Сумма"
        look="large"
        inputMode="decimal"
        autoComplete="off"
        placeholder="0"
        value={amountText}
        onChange={(e) => edit(() => setAmountText(e.target.value))}
        suffix="₽"
        error={amountError}
        hint={from ? `Доступно ${formatMoney(from.availableMinor)}` : null}
      />
      <Field
        label="Назначение, необязательно"
        maxLength={140}
        value={description}
        onChange={(e) => edit(() => setDescription(e.target.value))}
      />

      <div className={styles.actions}>
        <Button variant="primary" type="submit" disabled={!ready}>
          Продолжить
        </Button>
      </div>
    </form>
  );
}

function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div className={styles.row}>
      <span className={styles.rowLabel}>{label}</span>
      <span>{children}</span>
    </div>
  );
}

const RESULT_TEXT: Record<Transfer['status'], string> = {
  COMPLETED: 'Деньги уже у получателя.',
  PENDING_REVIEW:
    'Перевод необычный, поэтому его проверит аналитик. Сумма зарезервирована на вашем счёте и вернётся, если перевод отклонят.',
  DECLINED: 'Перевод остановлен системой защиты. Деньги не списаны.',
};

function Result({ transfer, replayed, onClose }: { transfer: Transfer; replayed: boolean; onClose: () => void }) {
  return (
    <div className={`${styles.body} ${styles.result}`}>
      <Stamp tone={STATUS_TONE[transfer.status]}>{STATUS_LABEL[transfer.status]}</Stamp>
      <Amount minor={transfer.amountMinor} size="hero" />
      <div className={styles.resultTo}>{transfer.to.name}</div>
      <p className={styles.resultText}>{transfer.decisionNote ?? RESULT_TEXT[transfer.status]}</p>
      {replayed && (
        <p className={styles.replayed}>
          Сервер уже обработал этот запрос раньше и вернул тот же результат — второй раз деньги не списаны.
        </p>
      )}
      <div className={styles.actions}>
        <Button variant="primary" onClick={onClose}>
          Готово
        </Button>
      </div>
    </div>
  );
}
