import { useQuery } from '@tanstack/react-query';
import { api } from '@/shared/api';
import { formatMoney } from '@/shared/lib/money';
import { Stamp } from '@/shared/ui';
import styles from './BankHealth.module.css';

/** The two numbers an operator of a ledger checks first: does it balance, and is anything stuck. */
export function LedgerHealth() {
  const reconciliation = useQuery({
    queryKey: ['reconciliation'],
    queryFn: () => api().reconciliation(),
    refetchInterval: 30_000,
  });
  const outbox = useQuery({ queryKey: ['outbox'], queryFn: () => api().outbox(), refetchInterval: 30_000 });
  const report = reconciliation.data;

  return (
    <dl className={styles.health}>
      <div className={styles.check}>
        <dt>Сверка книги</dt>
        <dd>
          {report ? (
            <>
              <Stamp tone={report.consistent ? 'green' : 'red'}>{report.consistent ? 'Сходится' : 'Расхождение'}</Stamp>
              <span className={styles.detail}>
                Σ проводок = {formatMoney(report.ledgerTotal)} · счетов проверено {report.accountsChecked}
                {report.mismatches.length > 0 && ` · расхождений ${report.mismatches.length}`}
              </span>
            </>
          ) : (
            '…'
          )}
        </dd>
      </div>
      <div className={styles.check}>
        <dt>Доставка событий</dt>
        <dd>
          {outbox.data ? (
            <>
              <Stamp tone={outbox.data.dead > 0 ? 'red' : outbox.data.pending > 20 ? 'amber' : 'green'}>
                {outbox.data.dead > 0 ? 'Есть сбои' : 'В норме'}
              </Stamp>
              <span className={styles.detail}>
                в очереди {outbox.data.pending} · не доставлено {outbox.data.dead}
              </span>
            </>
          ) : (
            '…'
          )}
        </dd>
      </div>
    </dl>
  );
}
