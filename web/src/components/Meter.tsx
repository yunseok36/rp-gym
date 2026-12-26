import type { MetricType } from '../health/metrics'
import { METRICS, formatNumber } from '../health/metrics'
import styles from './Meter.module.css'

interface Props {
  metric: MetricType
  value: number
  target: number
  /** 0~100 */
  rate: number
}

export function Meter({ metric, value, target, rate }: Props) {
  const { label, unit } = METRICS[metric]
  return (
    <div data-metric={metric} className={styles.meter}>
      <div className={styles.figures}>
        <span>{label}</span>
        <span><strong>{formatNumber(value)}</strong> / {formatNumber(target)}{unit}</span>
      </div>
      <div className={styles.bar} role="progressbar" aria-label={label} aria-valuenow={rate} aria-valuemin={0} aria-valuemax={100}>
        <div style={{ width: `${rate}%` }} />
      </div>
    </div>
  )
}
