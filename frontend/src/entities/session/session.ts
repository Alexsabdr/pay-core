import type { Me, TokenStore } from '@/shared/api';

const TOKEN_KEY = 'paycore.token';
const USER_KEY = 'paycore.user';

/**
 * The access token lives in sessionStorage: it survives a reload but not closing the tab,
 * which is a reasonable default for a bank. A real product would prefer an httpOnly cookie.
 */
export const tokenStore: TokenStore = {
  get: () => sessionStorage.getItem(TOKEN_KEY),
  set: (token) => (token ? sessionStorage.setItem(TOKEN_KEY, token) : sessionStorage.removeItem(TOKEN_KEY)),
};

export function savedUser(): Me | null {
  const raw = sessionStorage.getItem(USER_KEY);
  try {
    return raw && tokenStore.get() ? (JSON.parse(raw) as Me) : null;
  } catch {
    return null;
  }
}

export function saveUser(user: Me | null): void {
  if (user) sessionStorage.setItem(USER_KEY, JSON.stringify(user));
  else sessionStorage.removeItem(USER_KEY);
}
