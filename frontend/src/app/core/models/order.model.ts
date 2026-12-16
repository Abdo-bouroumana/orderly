import { ReturnRequest } from './return-request.model';
import { UserRef } from './user.model';

export type OrderType = 'PRODUCT' | 'SERVICE';
export type OrderStatus = 'PENDING' | 'CONFIRMED' | 'DELIVERED' | 'CANCELLED';
export type OrderAction = 'EDIT' | 'CANCEL' | 'CONFIRM' | 'DELIVER' | 'REQUEST_RETURN';

/** An order in a list. */
export interface OrderSummary {
  id: number;
  title: string;
  type: OrderType;
  /** null for a SERVICE. */
  quantity: number | null;
  status: OrderStatus;
  owner: UserRef;
  createdAt: string;
  hasPendingReturn: boolean;
  allowedActions: OrderAction[];
}

/** One order with everything about it. */
export interface OrderDetails {
  id: number;
  title: string;
  type: OrderType;
  quantity: number | null;
  comment: string;
  status: OrderStatus;
  owner: UserRef;
  createdBy: UserRef;
  createdAt: string;
  updatedAt: string;
  deliveredAt: string | null;
  returnWindowEndsAt: string | null;
  cancelledAt: string | null;
  cancelledBy: UserRef | null;
  cancelReason: string | null;
  returnRequests: ReturnRequest[];
  /** Filled only for admins. */
  history: OrderHistoryEntry[];
  allowedActions: OrderAction[];
}

export interface OrderHistoryEntry {
  action: string;
  by: UserRef | null;
  at: string;
  details: Record<string, unknown> | null;
}

/** Body to create an order. An admin ordering for someone else adds userId. */
export interface OrderCreate {
  title: string;
  type: OrderType;
  quantity: number | null;
  comment: string;
}

/** Body to edit an order: the type can't be changed. */
export type OrderUpdate = Omit<OrderCreate, 'type'>;
