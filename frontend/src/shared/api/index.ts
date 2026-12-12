import type { PaycoreApi } from './contract';

let instance: PaycoreApi | null = null;

/** Set once at start-up: the HTTP implementation or the in-browser demo bank. */
export function initApi(api: PaycoreApi): void {
  instance = api;
}

export function api(): PaycoreApi {
  if (!instance) throw new Error('API is not initialised');
  return instance;
}

export type { PaycoreApi, TokenStore } from './contract';
export { ApiError } from './errors';
export * from './schemas';
