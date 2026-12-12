import styles from './RiskMeter.module.css';

const ZONES = [
  { from: 0, to: 0.6, label: 'пропуск' },
  { from: 0.6, to: 0.9, label: 'проверка' },
  { from: 0.9, to: 1, label: 'отказ' },
];

/** The score on the same scale the backend uses for its decision, with the thresholds drawn in. */
export function RiskMeter({ score }: { score: number }) {
  const percent = Math.round(score * 100);
  return (
    <div className={styles.meter} role="meter" aria-valuemin={0} aria-valuemax={100} aria-valuenow={percent}>
      <div className={styles.head}>
        <span>Оценка риска</span>
        <span className={styles.value}>{percent}</span>
      </div>
      <div className={styles.scale}>
        {ZONES.map((z) => (
          <span key={z.label} className={styles.zone} style={{ flexGrow: z.to - z.from }}>
            <span className={styles.zoneLabel}>{z.label}</span>
          </span>
        ))}
        <span className={styles.needle} style={{ left: `${percent}%` }} />
      </div>
    </div>
  );
}
