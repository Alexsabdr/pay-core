import styles from './Stamp.module.css';

interface Props {
  tone: 'green' | 'amber' | 'red' | 'muted';
  children: string;
}

/** Status as a rubber stamp on a paper statement: framed, uppercase, slightly turned. */
export function Stamp({ tone, children }: Props) {
  return <span className={`${styles.stamp} ${styles[tone]}`}>{children}</span>;
}
