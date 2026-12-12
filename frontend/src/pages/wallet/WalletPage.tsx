import { useState } from 'react';
import { useParams, useNavigate } from 'react-router';
import { AccountNote, useAccounts } from '@/entities/account';
import { TransferDrawer } from '@/features/send-transfer';
import { formatAccountNumber } from '@/shared/lib/money';
import { Amount, Button, Failure, Loading } from '@/shared/ui';
import { InFlight } from '@/widgets/in-flight';
import { Statement } from '@/widgets/statement';
import styles from './WalletPage.module.css';

export default function WalletPage() {
  const accounts = useAccounts();
  const params = useParams();
  const navigate = useNavigate();
  const [sending, setSending] = useState(false);

  if (accounts.isPending) return <Loading />;
  if (accounts.isError) return <Failure error={accounts.error} onRetry={() => accounts.refetch()} />;

  const list = accounts.data;
  const selected = list.find((a) => a.id === Number(params.accountId)) ?? list[0];
  const total = list.reduce((sum, a) => sum + a.balanceMinor, 0);

  return (
    <div className={styles.page}>
      <aside className={styles.side}>
        <div className={styles.total}>
          <span>Всего на счетах</span>
          <Amount minor={total} size="large" />
        </div>
        <div className={styles.notes}>
          {list.map((a) => (
            <AccountNote
              key={a.id}
              account={a}
              selected={a.id === selected?.id}
              onSelect={() => navigate(`/accounts/${a.id}`)}
            />
          ))}
        </div>
      </aside>

      <section className={styles.main}>
        {selected && (
          <>
            <header className={styles.header}>
              <div>
                <h1>{selected.title}</h1>
                <div className={styles.number}>{formatAccountNumber(selected.number)}</div>
              </div>
              <Button variant="primary" onClick={() => setSending(true)} disabled={selected.status !== 'ACTIVE'}>
                Перевести
              </Button>
            </header>
            <div className={styles.balance}>
              <Amount minor={selected.balanceMinor} size="hero" />
              {selected.reservedMinor > 0 && (
                <span className={styles.reserved}>
                  из них зарезервировано <Amount minor={selected.reservedMinor} size="small" />
                </span>
              )}
            </div>
            <InFlight />
            <Statement accountId={selected.id} />
          </>
        )}
      </section>

      <TransferDrawer open={sending} onClose={() => setSending(false)} accounts={list} fromId={selected?.id} />
    </div>
  );
}
