import { useQuery } from '@tanstack/react-query';
import { api } from '@/shared/api';
import { Loading } from '@/shared/ui';
import { LedgerHealth, VolumeChart } from '@/widgets/bank-health';
import { ReviewQueue } from '@/widgets/review-queue';
import styles from './AnalystPage.module.css';

export default function AnalystPage() {
  const stats = useQuery({ queryKey: ['stats'], queryFn: () => api().stats(), refetchInterval: 30_000 });
  const waiting = stats.data?.byStatus.PENDING_REVIEW;

  return (
    <div className={styles.page}>
      <section className={styles.queue}>
        <header className={styles.header}>
          <h1>Проверка переводов</h1>
          {waiting !== undefined && <span className={styles.count}>{waiting} в очереди</span>}
        </header>
        <ReviewQueue />
      </section>
      <aside className={styles.side}>
        <section>
          <h2 className={styles.sideTitle}>Состояние</h2>
          <LedgerHealth />
        </section>
        <section>{stats.data ? <VolumeChart days={stats.data.days} /> : <Loading />}</section>
      </aside>
    </div>
  );
}
