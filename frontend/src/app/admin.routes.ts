import { Routes } from '@angular/router';
import { AuditLog } from './features/audit/audit-log';
import { Dashboard } from './features/dashboard/dashboard';
import { AdminNewOrder } from './features/orders/admin-new-order';
import { AdminOrderDetails } from './features/orders/admin-order-details';
import { AdminOrders } from './features/orders/admin-orders';
import { EditOrder } from './features/orders/edit-order';
import { AdminReturns } from './features/returns/admin-returns';
import { EditUser } from './features/users/edit-user';
import { NewUser } from './features/users/new-user';
import { UserDetails } from './features/users/user-details';
import { Users } from './features/users/users';
import { unsavedChangesGuard } from './shared/ui/unsaved-changes';

const canDeactivate = [unsavedChangesGuard];

/** Administration: admins only (adminGuard). */
export default [
  { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
  { path: 'dashboard', title: 'Dashboard', component: Dashboard },
  { path: 'users', title: 'Users', component: Users },
  { path: 'users/new', title: 'New user', component: NewUser, canDeactivate },
  { path: 'users/:id', title: 'User', component: UserDetails },
  { path: 'users/:id/edit', title: 'Edit user', component: EditUser, canDeactivate },
  { path: 'orders', title: 'Orders', component: AdminOrders },
  { path: 'orders/new', title: 'New order', component: AdminNewOrder, canDeactivate },
  { path: 'orders/:id', title: 'Order', component: AdminOrderDetails },
  {
    path: 'orders/:id/edit',
    title: 'Edit order',
    component: EditOrder,
    data: { scope: 'admin' },
    canDeactivate,
  },
  { path: 'return-requests', title: 'Return requests', component: AdminReturns },
  { path: 'audit-log', title: 'Audit log', component: AuditLog },
] satisfies Routes;
