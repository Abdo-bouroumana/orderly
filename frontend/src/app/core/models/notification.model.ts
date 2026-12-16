import { AuditTargetType } from './audit.model';

export type NotificationType =
  | 'ORDER_CREATED_FOR_YOU'
  | 'ORDER_STATUS_CHANGED'
  | 'ORDER_EDITED'
  | 'RETURN_DECIDED'
  | 'ORDER_TO_REVIEW'
  | 'RETURN_TO_REVIEW'
  | 'ACCOUNT_CHANGED';

/** Named AppNotification because "Notification" already exists in the browser. */
export interface AppNotification {
  id: number;
  type: NotificationType;
  /** Ready to display. */
  message: string;
  /** The page to open on click. */
  target: { type: AuditTargetType; id: number };
  createdAt: string;
  /** null = unread. */
  readAt: string | null;
}
