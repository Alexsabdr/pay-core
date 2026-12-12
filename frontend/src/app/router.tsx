import { lazy, Suspense, type ReactNode } from 'react';
import { createHashRouter, Navigate } from 'react-router';
import { useSession } from '@/entities/session';
import type { Me } from '@/shared/api';
import { Loading } from '@/shared/ui';
import { AppLayout } from './layout/AppLayout';

const LoginPage = lazy(() => import('@/pages/login/LoginPage'));
const WalletPage = lazy(() => import('@/pages/wallet/WalletPage'));
const AnalystPage = lazy(() => import('@/pages/analyst/AnalystPage'));

/** Sends people to the page of their role; the server enforces the same rule on every request. */
function Guard({ role, children }: { role: Me['role']; children: ReactNode }) {
  const { user } = useSession();
  if (!user) return <Navigate to="/login" replace />;
  if (user.role !== role) return <Navigate to={user.role === 'ADMIN' ? '/analyst' : '/'} replace />;
  return <Suspense fallback={<Loading />}>{children}</Suspense>;
}

function LoginRoute() {
  const { user } = useSession();
  if (user) return <Navigate to={user.role === 'ADMIN' ? '/analyst' : '/'} replace />;
  return (
    <Suspense fallback={null}>
      <LoginPage />
    </Suspense>
  );
}

// Hash routing: the demo is served from GitHub Pages, which cannot rewrite deep links to index.html.
export const router = createHashRouter([
  { path: '/login', element: <LoginRoute /> },
  {
    element: <AppLayout />,
    children: [
      {
        index: true,
        element: (
          <Guard role="CLIENT">
            <WalletPage />
          </Guard>
        ),
      },
      {
        path: 'accounts/:accountId',
        element: (
          <Guard role="CLIENT">
            <WalletPage />
          </Guard>
        ),
      },
      {
        path: 'analyst',
        element: (
          <Guard role="ADMIN">
            <AnalystPage />
          </Guard>
        ),
      },
    ],
  },
  { path: '*', element: <Navigate to="/" replace /> },
]);
