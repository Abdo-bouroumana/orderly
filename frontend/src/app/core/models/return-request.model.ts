import { UserRef } from './user.model';

export type ReturnRequestStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'WITHDRAWN';
export type ReturnAction = 'WITHDRAW' | 'ACCEPT' | 'REJECT';

export interface ReturnRequest {
  id: number;
  order: { id: number; title: string; owner: UserRef };
  reason: string;
  status: ReturnRequestStatus;
  adminComment: string | null;
  createdAt: string;
  decidedAt: string | null;
  decidedBy: UserRef | null;
  allowedActions: ReturnAction[];
}
