import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { Amount } from './Amount';

describe('Amount', () => {
  it('sets kopecks apart and shows a real minus', () => {
    const { container } = render(<Amount minor={-123456} />);
    expect(container.textContent).toBe('−1 234,56₽');
  });

  it('adds a plus to signed income', () => {
    const { container } = render(<Amount minor={500} signed />);
    expect(container.textContent).toBe('+5,00₽');
  });
});
