import { useMemo, useState } from 'react';
import { useNavigate } from 'react-router';
import { useSession } from '@/entities/session';
import { guillochePaths } from '@/shared/lib/guilloche';
import { Button, Field } from '@/shared/ui';
import styles from './LoginPage.module.css';

const DEMO_PEOPLE = [
  { username: 'anna', name: 'Анна Смирнова', role: 'клиент, два счёта' },
  { username: 'ivan', name: 'Иван Петров', role: 'клиент, перевод на проверке' },
  { username: 'olga', name: 'Ольга Кузнецова', role: 'клиент' },
  { username: 'analyst', name: 'Мария Соколова', role: 'аналитик антифрода' },
];

export default function LoginPage() {
  const { login } = useSession();
  const navigate = useNavigate();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const rosette = useMemo(() => guillochePaths('paycore', { cx: 300, cy: 300, radius: 280, lines: 28 }), []);

  const submit = async (name = username, secret = password) => {
    setBusy(true);
    setError(null);
    try {
      const user = await login(name, secret);
      navigate(user.role === 'ADMIN' ? '/analyst' : '/', { replace: true });
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось войти');
    } finally {
      setBusy(false);
    }
  };

  return (
    <main className={styles.page}>
      <section className={styles.brand}>
        <svg className={styles.rosette} viewBox="0 0 600 600" aria-hidden>
          {rosette.map((d, i) => (
            <path key={i} d={d} />
          ))}
        </svg>
        <div className={styles.brandText}>
          <h1>Paycore</h1>
          <p>Счета, переводы по двойной записи и проверка подозрительных платежей.</p>
        </div>
      </section>

      <section className={styles.panel}>
        <form
          className={styles.form}
          onSubmit={(e) => {
            e.preventDefault();
            submit();
          }}
        >
          <h2>Вход</h2>
          <Field label="Логин" autoComplete="username" value={username} onChange={(e) => setUsername(e.target.value)} />
          <Field
            label="Пароль"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            error={error}
          />
          <Button variant="primary" type="submit" busy={busy} disabled={!username || !password}>
            Войти
          </Button>
        </form>

        <div className={styles.demo}>
          <div className={styles.demoTitle}>Демо-пользователи · пароль demo</div>
          <ul>
            {DEMO_PEOPLE.map((p) => (
              <li key={p.username}>
                <button type="button" disabled={busy} onClick={() => submit(p.username, 'demo')}>
                  <span className={styles.person}>{p.name}</span>
                  <span className={styles.role}>{p.role}</span>
                </button>
              </li>
            ))}
          </ul>
        </div>
      </section>
    </main>
  );
}
