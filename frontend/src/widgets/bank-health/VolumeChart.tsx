import type { Stats } from '@/shared/api';
import { formatMoney } from '@/shared/lib/money';
import styles from './BankHealth.module.css';

const W = 560;
const H = 180;
const PAD = { top: 12, bottom: 26, left: 4, right: 4 };
const dayFormat = new Intl.DateTimeFormat('ru-RU', { day: 'numeric' });
const weekday = new Intl.DateTimeFormat('ru-RU', { weekday: 'short' });

/**
 * Two weeks of customer transfers, drawn by hand in SVG: bars for the money that moved,
 * ticks above them for transfers stopped by the fraud check. No chart library for one small chart.
 */
export function VolumeChart({ days }: { days: Stats['days'] }) {
  const max = Math.max(1, ...days.map((d) => d.volumeMinor));
  const slot = (W - PAD.left - PAD.right) / days.length;
  const plot = H - PAD.top - PAD.bottom;
  const total = days.reduce((s, d) => s + d.volumeMinor, 0);

  return (
    <figure className={styles.figure}>
      <figcaption className={styles.caption}>
        <span>Оборот за 14 дней</span>
        <strong>{formatMoney(total)}</strong>
      </figcaption>
      <svg viewBox={`0 0 ${W} ${H}`} className={styles.chart} role="img" aria-label="Оборот по дням">
        {[0.25, 0.5, 0.75, 1].map((f) => (
          <line
            key={f}
            className={styles.grid}
            x1={0}
            x2={W}
            y1={PAD.top + plot * (1 - f)}
            y2={PAD.top + plot * (1 - f)}
          />
        ))}
        {days.map((d, i) => {
          const height = (d.volumeMinor / max) * plot;
          const x = PAD.left + i * slot + slot * 0.18;
          const date = new Date(`${d.date}T12:00:00`);
          const weekend = date.getDay() === 0 || date.getDay() === 6;
          return (
            <g key={d.date}>
              <title>
                {`${d.date}: ${d.count} переводов, ${formatMoney(d.volumeMinor)}, на проверке ${d.reviewed}, отклонено ${d.declined}`}
              </title>
              <rect
                className={i === days.length - 1 ? styles.today : styles.bar}
                x={x}
                y={PAD.top + plot - height}
                width={slot * 0.64}
                height={Math.max(height, 1)}
              />
              {Array.from({ length: d.declined }, (_, k) => (
                <circle
                  key={k}
                  className={styles.declined}
                  cx={x + slot * 0.32}
                  cy={PAD.top + plot - height - 6 - k * 7}
                  r={2.5}
                />
              ))}
              <text className={`${styles.day} ${weekend ? styles.weekend : ''}`} x={x + slot * 0.32} y={H - 10}>
                {dayFormat.format(date)}
              </text>
              {i % 7 === 0 && (
                <text className={styles.weekday} x={x + slot * 0.32} y={H}>
                  {weekday.format(date)}
                </text>
              )}
            </g>
          );
        })}
      </svg>
      <div className={styles.legend}>
        <span>
          <i className={styles.legendBar} /> проведено
        </span>
        <span>
          <i className={styles.legendDot} /> остановлено антифродом
        </span>
      </div>
    </figure>
  );
}
