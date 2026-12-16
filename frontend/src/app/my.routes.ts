import { Routes } from '@angular/router';
import { EditOrder } from './features/orders/edit-order';
import { MyOrders } from './features/orders/my-orders';
import { NewOrder } from './features/orders/new-order';
import { OrderDetails } from './features/orders/order-details';
import { MyReturns } from './features/returns/my-returns';
import { unsavedChangesGuard } from './shared/ui/unsaved-changes';

const canDeactivate = [unsavedChangesGuard];

/** "My space": every logged-in user. */
export default [
  { path: '', pathMatch: 'full', redirectTo: 'orders' },
  { path: 'orders', title: 'My orders', component: MyOrders },
  // Before orders/:id, or "new" would be taken for a number
  { path: 'orders/new', title: 'New order', component: NewOrder, canDeactivate },
  { path: 'orders/:id', title: 'Order', component: OrderDetails },
  {
    path: 'orders/:id/edit',
    title: 'Edit order',
    component: EditOrder,
    data: { scope: 'me' },
    canDeactivate,
  },
  { path: 'return-requests', title: 'My return requests', component: MyReturns },
] satisfies Routes;
