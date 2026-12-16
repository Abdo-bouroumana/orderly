import { OrderHistoryEntry } from '../../core/models/order.model';
import { fullName } from '../../shared/format';
import { Status, statusLabel } from '../../shared/ui/status-badge';

/** The labels of the audited actions (requirements.md, section 9), grouped for the filter. */
export const AUDIT_ACTIONS: { group: string; actions: Record<string, string> }[] = [
  {
    group: 'Sign-in and passwords',
    actions: {
      LOGIN_SUCCESS: 'Signed in',
      LOGIN_FAILED: 'Sign-in failed',
      PASSWORD_CHANGED: 'Password changed',
      PASSWORD_RESET_REQUESTED: 'Password reset requested',
      PASSWORD_RESET_COMPLETED: 'Password reset completed',
    },
  },
  {
    group: 'Accounts',
    actions: {
      USER_CREATED: 'User created',
      INVITATION_RESENT: 'Invitation resent',
      INVITATION_ACCEPTED: 'Invitation accepted',
      USER_EDITED: 'User edited',
      USER_ACTIVATED: 'User reactivated',
      USER_DEACTIVATED: 'User deactivated',
      USER_DELETED: 'User deleted',
      USER_RESTORED: 'User restored',
      PASSWORD_RESET_SENT: 'Password reset sent',
    },
  },
  {
    group: 'Orders',
    actions: {
      ORDER_CREATED: 'Order created',
      ORDER_EDITED: 'Order edited',
      ORDER_CANCELLED: 'Order cancelled',
      ORDER_STATUS_CHANGED: 'Order status changed',
      ORDER_AUTO_CANCELLED: 'Order cancelled automatically',
    },
  },
  {
    group: 'Returns',
    actions: {
      RETURN_REQUESTED: 'Return requested',
      RETURN_ACCEPTED: 'Return accepted',
      RETURN_REJECTED: 'Return rejected',
      RETURN_WITHDRAWN: 'Return withdrawn',
      RETURN_AUTO_WITHDRAWN: 'Return withdrawn automatically',
    },
  },
];

const LABELS: Record<string, string> = Object.assign({}, ...AUDIT_ACTIONS.map((g) => g.actions));

export const actionLabel = (action: string): string => LABELS[action] ?? action;

const FIELDS: Record<string, string> = {
  title: 'Title',
  quantity: 'Quantity',
  comment: 'Explanation',
  firstName: 'First name',
  lastName: 'Last name',
  email: 'Email',
  role: 'Role',
};
const FAILURES: Record<string, string> = {
  WRONG_PASSWORD: 'Wrong password',
  ACCOUNT_NOT_ACTIVE: 'Account not active',
};
const ORDER_STATUSES = ['PENDING', 'CONFIRMED', 'DELIVERED', 'CANCELLED'];

type Details = Record<string, unknown>;
interface Change {
  from: unknown;
  to: unknown;
}

const isChange = (entry: [string, unknown]): entry is [string, Change] =>
  typeof entry[1] === 'object' && entry[1] !== null && 'from' in entry[1] && 'to' in entry[1];

/** A value of the log in words: Pending, Admin, or the value itself. */
function word(value: unknown): string {
  if (ORDER_STATUSES.includes(String(value))) return statusLabel(value as Status);
  if (value === 'ADMIN') return 'Admin';
  if (value === 'USER') return 'User';
  return String(value ?? '—');
}

const statusChange = (details: Details): string =>
  `${word(details['from'])} → ${word(details['to'])}`;
const numbers = (ids: unknown): string =>
  Array.isArray(ids) && ids.length ? ids.map((id) => `#${id}`).join(', ') : 'none';

/** The "Details" column of the audit log, in words. Empty when there is nothing to add. */
export function describeDetails(action: string, details: Details | null): string {
  if (!details) return '';
  switch (action) {
    case 'LOGIN_FAILED':
      return details['email']
        ? `Email tried: ${details['email']}`
        : (FAILURES[String(details['reason'])] ?? '');
    case 'ORDER_STATUS_CHANGED':
      return statusChange(details);
    case 'USER_DEACTIVATED':
    case 'USER_DELETED':
      return (
        `Orders cancelled: ${numbers(details['cancelledOrders'])}. ` +
        `Returns withdrawn: ${numbers(details['withdrawnReturns'])}`
      );
    case 'USER_CREATED':
      return `Role: ${word(details['role'])}`;
    case 'ORDER_CREATED':
      return details['onBehalfOf'] ? `For user #${details['onBehalfOf']}` : '';
    case 'RETURN_REQUESTED':
      return `Order #${details['orderId']}`;
    case 'ORDER_EDITED':
    case 'USER_EDITED':
      return Object.entries(details)
        .filter(isChange)
        .map(([field, { from, to }]) => `${FIELDS[field] ?? field}: ${word(from)} → ${word(to)}`)
        .join('; ');
    default:
      return String(details['reason'] ?? details['comment'] ?? '');
  }
}

/** One line of the history of an order. */
export function describeHistory(entry: OrderHistoryEntry, owner: string): string {
  const details = entry.details ?? {};
  const reason = details['reason'] ? `: "${details['reason']}"` : '';
  switch (entry.action) {
    case 'ORDER_CREATED':
      return details['onBehalfOf'] ? `Order created for ${owner}` : 'Order created';
    case 'ORDER_STATUS_CHANGED':
      return statusChange(details);
    case 'ORDER_CANCELLED':
      return `Cancelled${reason}`;
    case 'ORDER_AUTO_CANCELLED':
      return `Cancelled automatically${reason}`;
    case 'ORDER_EDITED':
      return Object.entries(details).filter(isChange).map(describeChange).join('. ');
    default:
      return actionLabel(entry.action);
  }
}

function describeChange([field, { from, to }]: [string, Change]): string {
  if (field === 'comment') return 'Explanation changed'; // too long to show both texts
  const quote = field === 'title' ? '"' : '';
  return `${FIELDS[field] ?? field} changed from ${quote}${from}${quote} to ${quote}${to}${quote}`;
}

export const actorName = (
  actor: { firstName: string; lastName: string } | null,
  nobody: string,
): string => (actor ? fullName(actor) : nobody);
