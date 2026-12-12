import type { Transfer } from '@/shared/api';
import { ApiError } from '@/shared/api';

/**
 * The transfer form as a small state machine. The idempotency key is created when the user starts a new
 * transfer and kept through retries: if the network dropped after the server moved the money, the retry
 * returns the same transfer instead of paying twice. Editing the form after a failure makes a new key.
 */
export type Step =
  | { name: 'edit'; key: string }
  | { name: 'confirm'; key: string }
  | { name: 'sending'; key: string }
  | { name: 'done'; key: string; transfer: Transfer; replayed: boolean }
  | { name: 'failed'; key: string; error: ApiError; retryable: boolean };

export type Event =
  | { type: 'review' }
  | { type: 'back' }
  | { type: 'send' }
  | { type: 'sent'; transfer: Transfer; replayed: boolean }
  | { type: 'error'; error: unknown }
  | { type: 'edited' }
  | { type: 'restart' };

export function newKey(): string {
  return crypto.randomUUID();
}

export function initial(): Step {
  return { name: 'edit', key: newKey() };
}

export function reduce(step: Step, event: Event): Step {
  switch (event.type) {
    case 'review':
      return step.name === 'edit' ? { name: 'confirm', key: step.key } : step;
    case 'back':
      return { name: 'edit', key: step.key };
    case 'send':
      return step.name === 'confirm' || step.name === 'failed' ? { name: 'sending', key: step.key } : step;
    case 'sent':
      return { name: 'done', key: step.key, transfer: event.transfer, replayed: event.replayed };
    case 'error': {
      const error = event.error instanceof ApiError ? event.error : new ApiError(0, 'network', 'Нет связи с сервером');
      // Only an unknown outcome is worth repeating as is; a refusal will be refused again.
      const retryable = error.isNetwork || error.status >= 500 || error.code === 'conflict';
      return { name: 'failed', key: step.key, error, retryable };
    }
    case 'edited':
      return step.name === 'failed' ? { name: 'edit', key: newKey() } : step;
    case 'restart':
      return initial();
  }
}
