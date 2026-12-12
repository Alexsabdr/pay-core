import { useMemo } from 'react';
import type { Account } from '@/shared/api';
import { guillochePaths } from '@/shared/lib/guilloche';
import { shortAccount } from '@/shared/lib/money';
import { Amount } from '@/shared/ui';
import styles from './AccountNote.module.css';

interface Props {
  account: Account;
  selected?: boolean;
  onSelect?: () => void;
}

/** An account drawn as a banknote: the rosette is generated from the account number, so each note is unique. */
export function AccountNote({ account, selected, onSelect }: Props) {
  const rosette = useMemo(
    () => guillochePaths(account.number, { cx: 250, cy: 70, radius: 120, lines: 16 }),
    [account.number],
  );
  const border = useMemo(
    () => guillochePaths(`${account.number}:edge`, { cx: 40, cy: 150, radius: 46, lines: 7 }),
    [account.number],
  );
  const blocked = account.status === 'BLOCKED';

  return (
    <button
      type="button"
      className={`${styles.note} ${selected ? styles.selected : ''} ${blocked ? styles.blocked : ''}`}
      onClick={onSelect}
      aria-pressed={selected}
    >
      <svg className={styles.engraving} viewBox="0 0 320 180" preserveAspectRatio="xMidYMid slice" aria-hidden>
        {rosette.map((d, i) => (
          <path key={i} d={d} />
        ))}
        {border.map((d, i) => (
          <path key={`b${i}`} d={d} />
        ))}
      </svg>
      <span className={styles.top}>
        <span className={styles.title}>{account.title}</span>
        <span className={styles.number}>{shortAccount(account.number)}</span>
      </span>
      <span className={styles.balance}>
        <Amount minor={account.availableMinor} size="large" />
      </span>
      <span className={styles.bottom}>
        {blocked ? (
          <span>Счёт заблокирован</span>
        ) : account.reservedMinor > 0 ? (
          <span>
            На проверке <Amount minor={account.reservedMinor} size="small" />
          </span>
        ) : (
          <span>Доступно</span>
        )}
      </span>
    </button>
  );
}
