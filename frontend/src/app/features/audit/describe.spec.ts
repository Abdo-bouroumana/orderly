import { describeDetails, describeHistory } from './describe';

describe('Audit log in words', () => {
  it('describes the details', () => {
    const cases: [string, Record<string, unknown> | null, string][] = [
      ['ORDER_STATUS_CHANGED', { from: 'PENDING', to: 'CONFIRMED' }, 'Pending → Confirmed'],
      ['ORDER_EDITED', { quantity: { from: 2, to: 1 } }, 'Quantity: 2 → 1'],
      ['USER_EDITED', { role: { from: 'USER', to: 'ADMIN' } }, 'Role: User → Admin'],
      ['LOGIN_FAILED', { email: 'x@y.z', reason: 'UNKNOWN_EMAIL' }, 'Email tried: x@y.z'],
      ['LOGIN_FAILED', { reason: 'WRONG_PASSWORD' }, 'Wrong password'],
      [
        'USER_DEACTIVATED',
        { cancelledOrders: [51, 48] },
        'Orders cancelled: #51, #48. Returns withdrawn: none',
      ],
      ['ORDER_CANCELLED', { from: 'PENDING', reason: 'No space.' }, 'No space.'],
      ['LOGIN_SUCCESS', null, ''],
    ];
    for (const [action, details, words] of cases) {
      expect(describeDetails(action, details)).toBe(words);
    }
  });

  it('describes the history of an order', () => {
    const line = (action: string, details: Record<string, unknown> | null) =>
      describeHistory({ action, details, by: null, at: '2026-10-10T09:15:00Z' }, 'Ali Benali');
    expect(line('ORDER_CREATED', null)).toBe('Order created');
    expect(line('ORDER_CREATED', { onBehalfOf: 12 })).toBe('Order created for Ali Benali');
    expect(line('ORDER_EDITED', { title: { from: 'A', to: 'B' } })).toBe(
      'Title changed from "A" to "B"',
    );
    expect(line('ORDER_EDITED', { comment: { from: 'x', to: 'y' } })).toBe('Explanation changed');
    expect(line('ORDER_AUTO_CANCELLED', { reason: 'Account deleted' })).toBe(
      'Cancelled automatically: "Account deleted"',
    );
  });
});
