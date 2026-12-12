import { useInfiniteQuery } from '@tanstack/react-query';
import { accountKeys } from '@/entities/account';
import { api } from '@/shared/api';
import { dayLabel, timeLabel } from '@/shared/lib/dates';
import { Amount, Button, Empty, Failure, Loading } from '@/shared/ui';
import { groupByDay } from './groupByDay';
import styles from './Statement.module.css';

/** The ledger of one account as a printed statement: days, their net result, and the balance after each line. */
export function Statement({ accountId }: { accountId: number }) {
  const query = useInfiniteQuery({
    queryKey: accountKeys.statement(accountId),
    queryFn: ({ pageParam }) => api().statement(accountId, pageParam),
    initialPageParam: null as number | null,
    getNextPageParam: (last) => last.nextCursor,
  });

  if (query.isPending) return <Loading />;
  if (query.isError) return <Failure error={query.error} onRetry={() => query.refetch()} />;

  const lines = query.data.pages.flatMap((p) => p.items);
  if (lines.length === 0) return <Empty title="Пока пусто">Здесь появятся пополнения и переводы.</Empty>;

  return (
    <div className={styles.statement}>
      {groupByDay(lines).map((day) => (
        <section key={day.key} className={styles.day}>
          <header className={styles.dayHeader}>
            <h3>{dayLabel(day.date)}</h3>
            <span className={styles.net}>
              <Amount minor={day.net} signed size="small" />
            </span>
          </header>
          <ol className={styles.lines}>
            {day.lines.map((line) => (
              <li key={line.entryId} className={styles.line}>
                <span className={styles.time}>{timeLabel(line.postedAt)}</span>
                <span className={styles.what}>
                  <span className={styles.counterparty}>{line.counterparty}</span>
                  {line.description && <span className={styles.description}>{line.description}</span>}
                </span>
                <span className={styles.amount}>
                  <Amount minor={line.amountMinor} signed tone="auto" />
                </span>
                <span className={styles.after}>
                  <Amount minor={line.balanceAfterMinor} size="small" />
                </span>
              </li>
            ))}
          </ol>
        </section>
      ))}
      {query.hasNextPage && (
        <div className={styles.more}>
          <Button onClick={() => query.fetchNextPage()} busy={query.isFetchingNextPage}>
            Показать раньше
          </Button>
        </div>
      )}
    </div>
  );
}
