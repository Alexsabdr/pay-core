import { useQuery } from '@tanstack/react-query';
import { api } from '@/shared/api';

export const accountKeys = {
  all: ['accounts'] as const,
  statement: (id: number) => ['statement', id] as const,
};

export function useAccounts() {
  return useQuery({ queryKey: accountKeys.all, queryFn: () => api().accounts() });
}
