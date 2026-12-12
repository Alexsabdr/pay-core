import { useQuery } from '@tanstack/react-query';
import { counterparty, signedAmount, STATUS_LABEL, STATUS_TONE, transferKeys } from '@/entities/transfer';
import { api } from '@/shared/api';
import { dayLabel, timeLabel } from '@/shared/lib/dates';
import { Amount, Stamp } from '@/shared/ui';
import styles from './InFlight.module.css';

const WEEK = 7 * 24 * 3_600_000;

/**
 * Transfers that are not in the statement: waiting for an analyst or stopped. Without this block
 * a customer would see money "missing" from the available balance with no explanation.
 */
export function InFlight() {
  const { data } = useQuery({
    queryKey: transferKeys.recent,
    queryFn: () => api().transfers(50),
    refetchInterval: 15_000,
    select: (list) => {
      const since = Date.now() - WEEK;
      return list.filter(
        (t) => t.status === 'PENDING_REVIEW' || (t.status === 'DECLINED' && Date.parse(t.createdAt) > since),
      );
    },
  });
  const items = data ?? [];
  if (items.length === 0) return null;

  return (
    <section className={styles.block} aria-label="Переводы не в выписке">
      {items.map((t) => (
        <article key={t.id} className={`${styles.item} ${styles[STATUS_TONE[t.status]]}`}>
          <Stamp tone={STATUS_TONE[t.status]}>{STATUS_LABEL[t.status]}</Stamp>
          <div className={styles.what}>
            <div>{counterparty(t)}</div>
            <div className={styles.note}>
              {t.status === 'PENDING_REVIEW'
                ? 'Сумма зарезервирована, перевод проверяет аналитик'
                : (t.decisionNote ?? 'Перевод отклонён')}
            </div>
          </div>
          <div className={styles.side}>
            <Amount minor={signedAmount(t)} />
            <div className={styles.when}>
              {dayLabel(t.createdAt)}, {timeLabel(t.createdAt)}
            </div>
          </div>
        </article>
      ))}
    </section>
  );
}
