import { UserRef } from './user.model';

export type AuditTargetType = 'USER' | 'ORDER' | 'RETURN_REQUEST';

export interface AuditEntry {
  id: number;
  /** null = the system, or an unknown person (failed login). */
  actor: UserRef | null;
  action: string;
  targetType: AuditTargetType | null;
  targetId: number | null;
  details: Record<string, unknown> | null;
  ipAddress: string | null;
  createdAt: string;
}
