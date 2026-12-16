export type Role = 'USER' | 'ADMIN';
export type UserStatus = 'INVITED' | 'ACTIVE' | 'INACTIVE';
export type UserAction =
  | 'EDIT'
  | 'CHANGE_ROLE'
  | 'DEACTIVATE'
  | 'REACTIVATE'
  | 'DELETE'
  | 'RESTORE'
  | 'RESEND_INVITATION'
  | 'SEND_PASSWORD_RESET';

/** A person, as mentioned inside another object: the owner of an order, for example. */
export interface UserRef {
  id: number;
  firstName: string;
  lastName: string;
}

/** The logged-in user. */
export interface UserProfile extends UserRef {
  email: string;
  role: Role;
  founder: boolean;
  createdAt: string;
  lastLoginAt: string | null;
}

/** A user as admins see it. */
export interface UserSummary extends UserProfile {
  status: UserStatus;
  deleted: boolean;
  allowedActions: UserAction[];
}
