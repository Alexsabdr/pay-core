import { splitMoney } from '@/shared/lib/money';
import styles from './Amount.module.css';

interface Props {
  minor: number;
  currency?: string;
  signed?: boolean;
  size?: 'small' | 'medium' | 'large' | 'hero';
  tone?: 'auto' | 'plain';
}

/** Rubles in the serif, kopecks raised and smaller: the way amounts are set in printed statements. */
export function Amount({ minor, currency = 'RUB', signed, size = 'medium', tone = 'plain' }: Props) {
  const { sign, whole, fraction } = splitMoney(minor);
  const shownSign = sign || (signed && minor > 0 ? '+' : '');
  const toneClass = tone === 'auto' && minor > 0 ? styles.income : '';
  return (
    <span className={`${styles.amount} ${styles[size]} ${toneClass}`}>
      {shownSign}
      {whole}
      <span className={styles.fraction}>,{fraction}</span>
      <span className={styles.currency}>{currency === 'RUB' ? '₽' : currency}</span>
    </span>
  );
}
