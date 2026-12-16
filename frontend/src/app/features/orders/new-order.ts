import { Component, inject, viewChild } from '@angular/core';
import { Router } from '@angular/router';
import { toast } from '@spartan-ng/brain/sonner';
import { pageTrail } from '../../core/page-trail';
import { OrderCreate } from '../../core/models/order.model';
import { FormPage } from '../../shared/ui/unsaved-changes';
import { OrderForm } from './order-form';
import { OrdersApi } from './orders-api';

@Component({
  selector: 'app-new-order',
  imports: [OrderForm],
  host: { class: 'contents' },
  template: `
    <h1 class="page-title">New order</h1>
    <app-order-form submitLabel="Send the order" cancelUrl="/my/orders" [save]="save" />
  `,
})
export class NewOrder implements FormPage {
  private readonly api = inject(OrdersApi);
  private readonly router = inject(Router);
  private readonly orderForm = viewChild.required(OrderForm);

  constructor() {
    pageTrail(() => [{ label: 'My orders', url: '/my/orders' }, { label: 'New order' }]);
  }

  protected readonly save = async (order: OrderCreate): Promise<void> => {
    const { id } = await this.api.create(order);
    toast.success('Order sent. An administrator will review it.');
    await this.router.navigate(['/my/orders', id]);
  };

  hasUnsavedChanges(): boolean {
    return this.orderForm().hasUnsavedChanges();
  }
}
