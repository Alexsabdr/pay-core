import { useState } from 'react';
import { Button } from '@/shared/ui';
import { useDecision } from './useDecision';
import styles from './DecisionBar.module.css';

const QUICK_REASONS = ['Клиент подтвердил по телефону', 'Получатель в стоп-листе', 'Клиент не выходит на связь'];

export function DecisionBar({ transferId }: { transferId: string }) {
  const decision = useDecision();
  const [note, setNote] = useState('');
  const [declining, setDeclining] = useState(false);
  const busy = decision.isPending;

  return (
    <div className={styles.bar}>
      <div className={styles.quick}>
        {QUICK_REASONS.map((reason) => (
          <button key={reason} type="button" className={styles.reason} onClick={() => setNote(reason)}>
            {reason}
          </button>
        ))}
      </div>
      <input
        className={`${styles.note} ${declining && !note.trim() ? styles.required : ''}`}
        placeholder={declining ? 'Причина отказа — её увидит клиент' : 'Комментарий, необязательно'}
        value={note}
        maxLength={280}
        onChange={(e) => setNote(e.target.value)}
        aria-label="Комментарий к решению"
      />
      <div className={styles.buttons}>
        <Button
          variant="danger"
          disabled={busy}
          onClick={() => {
            if (!note.trim()) return setDeclining(true);
            decision.mutate({ id: transferId, approve: false, note });
          }}
        >
          Отклонить
        </Button>
        <Button variant="primary" busy={busy} onClick={() => decision.mutate({ id: transferId, approve: true, note })}>
          Провести
        </Button>
      </div>
      {decision.isError && <div className={styles.error}>{decision.error.message}</div>}
    </div>
  );
}
