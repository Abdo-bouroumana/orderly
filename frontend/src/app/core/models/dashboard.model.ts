import { OrderStatus, OrderSummary } from './order.model';
import { ReturnRequest } from './return-request.model';
import { UserStatus } from './user.model';

export interface Dashboard {
  /** Number of accounts: "invited", "active", "inactive", "deleted". */
  users: Record<Lowercase<UserStatus> | 'deleted', number>;
  orders: Record<Lowercase<OrderStatus>, number>;
  pendingReturnRequests: number;
  recentOrders: OrderSummary[];
  recentReturnRequests: ReturnRequest[];
}
