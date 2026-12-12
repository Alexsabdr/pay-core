import { useQuery } from '@tanstack/react-query';
import { transferKeys } from '@/entities/transfer';
import { DecisionBar } from '@/features/review-decision';
import { api, type Transfer } from '@/shared/api';
import { formatAccountNumber } from '@/shared/lib/money';
import { Amount, Empty, Failure, Loading } from '@/shared/ui';
import { RiskMeter } from './RiskMeter';
import styles from './ReviewQueue.module.css';

function waiting(iso: string): string {
  const minutes = Math.max(1, Math.round((Date.now() - Date.parse(iso)) / 60_000));
  if (minutes < 60) return `ждёт ${minutes} мин`;
  const hours = Math.round(minutes / 60);
  return hours < 48 ? `ждёт ${hours} ч` : `ждёт ${Math.round(hours / 24)} дн`;
}

export function ReviewQueue() {
  const query = useQuery({ queryKey: transferKeys.reviews, queryFn: () => api().reviews(), refetchInterval: 10_000 });

  if (query.isPending) return <Loading />;
  if (query.isError) return <Failure error={query.error} onRetry={() => query.refetch()} />;
  if (query.data.length === 0) {
    return <Empty title="Очередь пуста">Все подозрительные переводы разобраны.</Empty>;
  }
  return (
    <ol className={styles.queue}>
      {query.data.map((t) => (
        <ReviewCard key={t.id} transfer={t} />
      ))}
    </ol>
  );
}

function ReviewCard({ transfer: t }: { transfer: Transfer }) {
  return (
    <li className={styles.card}>
      <div className={styles.top}>
        <Amount minor={t.amountMinor} size="large" />
        <span className={styles.age}>{waiting(t.createdAt)}</span>
      </div>
      <div className={styles.route}>
        <Party name={t.from.name} number={t.from.accountNumber} />
        <span className={styles.arrow} aria-hidden>
          →
        </span>
        <Party name={t.to.name} number={t.to.accountNumber} />
      </div>
      {t.description && <div className={styles.description}>«{t.description}»</div>}
      <div className={styles.analysis}>
        <RiskMeter score={t.riskScore ?? 0} />
        <ol className={styles.reasons}>
          {t.riskReasons.map((reason) => (
            <li key={reason}>{reason}</li>
          ))}
        </ol>
      </div>
      <DecisionBar transferId={t.id} />
    </li>
  );
}

function Party({ name, number }: { name: string; number: string }) {
  return (
    <span className={styles.party}>
      <span>{name}</span>
      <span className={styles.number}>{formatAccountNumber(number)}</span>
    </span>
  );
}
