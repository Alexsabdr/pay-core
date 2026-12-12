import '@fontsource-variable/literata';
import '@fontsource/golos-text/400.css';
import '@fontsource/golos-text/500.css';
import '@fontsource/golos-text/600.css';
import '@fontsource/pt-mono/400.css';
import './app/styles/global.css';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { App } from './app/App';
import { tokenStore } from './entities/session';
import { initApi } from './shared/api';
import { createHttpApi } from './shared/api/httpApi';
import { isDemo } from './shared/config/env';

async function start() {
  if (isDemo) {
    const { DemoBank } = await import('./app/demo/demoBank');
    initApi(new DemoBank());
  } else {
    initApi(
      createHttpApi(tokenStore, () => {
        // The token expired or was revoked: drop it and start over at the login page.
        tokenStore.set(null);
        sessionStorage.removeItem('paycore.user');
        window.location.hash = '#/login';
        window.location.reload();
      }),
    );
  }
  createRoot(document.getElementById('root')!).render(
    <StrictMode>
      <App />
    </StrictMode>,
  );
}

start();
