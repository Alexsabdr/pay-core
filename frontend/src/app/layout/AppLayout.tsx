import { useEffect, useState } from 'react';
import { NavLink, Outlet } from 'react-router';
import { useSession } from '@/entities/session';
import { isDemo } from '@/shared/config/env';
import styles from './AppLayout.module.css';

type Theme = 'light' | 'dark';

function initialTheme(): Theme {
  const saved = localStorage.getItem('paycore.theme');
  if (saved === 'light' || saved === 'dark') return saved;
  return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
}

export function AppLayout() {
  const { user, logout } = useSession();
  const [theme, setTheme] = useState<Theme>(initialTheme);

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
    localStorage.setItem('paycore.theme', theme);
  }, [theme]);

  return (
    <div className={styles.shell}>
      <header className={styles.header}>
        <NavLink to="/" className={styles.brand}>
          Paycore
        </NavLink>
        {isDemo && <span className={styles.demo}>демо · данные живут в браузере</span>}
        <nav className={styles.nav}>
          {user?.role === 'CLIENT' && <NavLink to="/">Счета</NavLink>}
          {user?.role === 'ADMIN' && <NavLink to="/analyst">Проверка</NavLink>}
        </nav>
        <div className={styles.user}>
          <span>{user?.fullName}</span>
          <button
            type="button"
            className={styles.link}
            onClick={() => setTheme(theme === 'dark' ? 'light' : 'dark')}
            aria-label="Сменить тему"
          >
            {theme === 'dark' ? 'Светлая' : 'Тёмная'}
          </button>
          <button type="button" className={styles.link} onClick={logout}>
            Выйти
          </button>
        </div>
      </header>
      <main className={styles.main}>
        <Outlet />
      </main>
    </div>
  );
}
