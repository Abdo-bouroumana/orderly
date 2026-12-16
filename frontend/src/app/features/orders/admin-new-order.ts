import { Component, computed, inject, input, viewChild } from '@angular/core';
import { Router } from '@angular/router';
import { toast } from '@spartan-ng/brain/sonner';
import { apiResource } from '../../core/api/api-resource';
import { OrderCreate } from '../../core/models/order.model';
import { UserSummary } from '../../core/models/user.model';
import { pageTrail } from '../../core/page-trail';
import { fullName } from '../../shared/format';
import { LoadingRows } from '../../shared/ui/loading-rows';
import { FormPage } from '../../shared/ui/unsaved-changes';
import { USERS_URL } from '../users/users-api';
import { OrderForm } from './order-form';
import { OrdersApi } from './orders-api';

/** An admin places an order for someone who asked by phone or in person (ORD-04). */
@Component({
  selector: 'app-admin-new-order',
  imports: [LoadingRows, OrderForm],
  host: { class: 'contents' },
  template: `
    <h1 class="page-title">New order for an employee</h1>
    @if (ready()) {
      <app-order-form
        forEmployee
        submitLabel="Create the order"
        cancelUrl="/admin/orders"
        whyLabel="Why does this person need it?"
        whyRequired="Please explain why the user needs this."
        [employee]="employee()"
        [save]="save"
      />
    } @else {
      <app-loading-rows class="max-w-[760px]" />
    }
  `,
})
export class AdminNewOrder implements FormPage {
  private readonly api = inject(OrdersApi);
  private readonly router = inject(Router);
  private readonly orderForm = viewChild(OrderForm);

  /** ?userId=12, when coming from the page of a user: the employee is already chosen. */
  readonly userId = input<string>();
  private readonly user = apiResource<UserSummary>(() =>
    this.userId() ? `${USERS_URL}/${this.userId()}` : undefined,
  );
  protected readonly ready = computed(
    () => !this.userId() || !!this.user.value() || !!this.user.problem(),
  );
  protected readonly employee = computed(() => {
    const user = this.user.value();
    return user?.status === 'ACTIVE' && !user.deleted && !user.founder ? user : null;
  });

  constructor() {
    pageTrail(() => [
      { label: 'Orders', url: '/admin/orders' },
      { label: 'New order for an employee' },
    ]);
  }

  protected readonly save = async (
    order: OrderCreate,
    employee: UserSummary | null,
  ): Promise<void> => {
    const { id, owner } = await this.api.createFor(employee!.id, order);
    toast.success(`Order created. ${fullName(owner)} was notified.`);
    await this.router.navigate(['/admin/orders', id]);
  };

  hasUnsavedChanges(): boolean {
    return this.orderForm()?.hasUnsavedChanges() ?? false;
  }
}
