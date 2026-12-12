import { useMutation, useQueryClient } from '@tanstack/react-query';
import { transferKeys } from '@/entities/transfer';
import { api, type Transfer } from '@/shared/api';

/**
 * Removes the card from the queue at once and puts it back if the server refuses. A 409 means another
 * analyst decided first: the card stays removed and the queue is refetched to show the truth.
 */
export function useDecision() {
  const queries = useQueryClient();
  return useMutation({
    mutationFn: ({ id, approve, note }: { id: string; approve: boolean; note: string }) =>
      approve ? api().approve(id, note) : api().decline(id, note),
    onMutate: async ({ id }) => {
      await queries.cancelQueries({ queryKey: transferKeys.reviews });
      const previous = queries.getQueryData<Transfer[]>(transferKeys.reviews);
      queries.setQueryData<Transfer[]>(transferKeys.reviews, (list) => list?.filter((t) => t.id !== id));
      return { previous };
    },
    onError: (error, _vars, context) => {
      const conflict = typeof error === 'object' && error !== null && 'status' in error && error.status === 409;
      if (!conflict && context?.previous) queries.setQueryData(transferKeys.reviews, context.previous);
    },
    onSettled: () => {
      queries.invalidateQueries({ queryKey: transferKeys.reviews });
      queries.invalidateQueries({ queryKey: ['stats'] });
      queries.invalidateQueries({ queryKey: ['reconciliation'] });
    },
  });
}
