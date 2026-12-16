import { inject, Service } from '@angular/core';
import { toast } from '@spartan-ng/brain/sonner';
import { runAction } from '../../core/api/run-action';
import { OrderDetails, OrderSummary } from '../../core/models/order.model';
import { fullName } from '../../shared/format';
import { ActionDialogs } from '../../shared/ui/action-dialog';
import { OrdersApi } from './orders-api';

type Order = OrderSummary | OrderDetails;

/**
 * What can be done to an order, from a list, its page or the dashboard: the dialog, the call,
 * the message. Each resolves to true when the page should reload its data.
 */
@Service()
export class OrderActions {
  private readonly api = inject(OrdersApi);
  private readonly dialogs = inject(ActionDialogs);

  async cancelMine(order: Order): Promise<boolean> {
    const done = await this.dialogs.open({
      title: 'Cancel this order?',
      subject: `${order.title} #${order.id}`,
      text: ". This can't be undone.",
      field: { label: 'Reason', max: 1000 },
      confirm: { label: 'Cancel order', icon: 'lucideX', danger: true },
      keep: 'Keep order',
      action: (reason) => this.api.cancel('me', order.id, reason),
    });
    if (done) toast.success('Order cancelled.');
    return done;
  }

  async requestReturn(order: Order): Promise<boolean> {
    const done = await this.dialogs.open({
      title: 'Request a return',
      subject: `${order.title} #${order.id}`,
      text: '. Possible within 7 days of the delivery. An administrator will decide.',
      field: {
        label: "What's the problem?",
        max: 2000,
        requiredMessage: 'Please explain the problem.',
      },
      confirm: { label: 'Send the request', icon: 'lucideSend' },
      keep: 'Close',
      action: (reason) => this.api.requestReturn(order.id, reason),
    });
    if (done) toast.success('Return request sent.');
    return done;
  }

  confirm(order: Order): Promise<boolean> {
    return runAction(
      () => this.api.confirm(order.id),
      `Order confirmed. ${fullName(order.owner)} was notified.`,
    );
  }

  async deliver(order: Order): Promise<boolean> {
    const owner = fullName(order.owner);
    const done = await this.dialogs.open({
      title: 'Mark as delivered?',
      subject: `${order.title} #${order.id}`,
      text:
        `, for ${owner}. This can't be undone.` +
        (order.type === 'PRODUCT' ? ' The 7-day return period starts now.' : ''),
      confirm: { label: 'Mark as delivered', icon: 'lucidePackageCheck' },
      keep: 'Not yet',
      action: () => this.api.deliver(order.id),
    });
    if (done) toast.success(`Order delivered. ${owner} was notified.`);
    return done;
  }

  async cancelForOwner(order: Order): Promise<boolean> {
    const owner = fullName(order.owner);
    const done = await this.dialogs.open({
      title: 'Cancel this order?',
      subject: `${order.title} #${order.id}`,
      text: `, for ${owner}. This can't be undone.`,
      field: {
        label: 'Reason',
        max: 1000,
        hint: `${owner} will receive this reason.`,
        requiredMessage: 'A reason is required when an admin cancels an order.',
      },
      confirm: { label: 'Cancel order', icon: 'lucideX', danger: true },
      keep: 'Keep order',
      action: (reason) => this.api.cancel('admin', order.id, reason),
    });
    if (done) toast.success(`Order cancelled. ${owner} was notified.`);
    return done;
  }
}
