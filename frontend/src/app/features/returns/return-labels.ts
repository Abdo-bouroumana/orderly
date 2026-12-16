import { ReturnRequestStatus } from '../../core/models/return-request.model';
import { statusLabel } from '../../shared/ui/status-badge';

const statuses: ReturnRequestStatus[] = ['PENDING', 'ACCEPTED', 'REJECTED', 'WITHDRAWN'];
export const RETURN_STATUSES = statuses.map((value) => ({ value, label: statusLabel(value) }));

/** "Sent, newest first" is what the API does by itself. */
export const RETURN_SORTS = [
  { value: 'createdAt,asc', label: 'Sent, oldest first' },
  { value: 'decidedAt,desc', label: 'Answer, newest first' },
  { value: 'status,asc', label: 'Status' },
];
