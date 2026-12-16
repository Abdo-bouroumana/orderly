import { Component, computed, inject, input, viewChild } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { toast } from '@spartan-ng/brain/sonner';
import { apiResource } from '../../core/api/api-resource';
import { OrderCreate, OrderDetails } from '../../core/models/order.model';
import { pageTrail } from '../../core/page-trail';
import { FullNamePipe } from '../../shared/format';
import { Initials } from '../../shared/ui/initials';
import { LoadProblem } from '../../shared/ui/load-problem';
import { LoadingRows } from '../../shared/ui/loading-rows';
import { Notice } from '../../shared/ui/notice';
import { FormPage } from '../../shared/ui/unsaved-changes';
import { OrderForm } from './order-form';
import { OrdersApi, ordersUrl, Scope } from './orders-api';

/** Two addresses, one page: my order, or someone else's for an admin (ORD-06, ORD-10). */
@Component({
  selector: 'app-edit-order',
  imports: [FullNamePipe, Initials, LoadingRows, LoadProblem, Notice, OrderForm, RouterLink],
  host: { class: 'contents' },
  template: `
    <div class="flex flex-col gap-1.5">
      <h1 class="page-title">Edit order</h1>
      @if (order.value(); as order) {
        <p class="text-muted-foreground">{{ order.title }} #{{ order.id }}</p>
        @if (scope() === 'admin') {
          <p class="flex items-center gap-2">
            <app-initials [person]="order.owner" size="xs" />
            <span>
              Order of
              <a class="text-link" [routerLink]="['/admin/users', order.owner.id]">{{
                order.owner | fullName
              }}</a>
            </span>
          </p>
        }
      }
    </div>

    @if (order.problem(); as problem) {
      <app-load-problem [problem]="problem" (retry)="order.reload()" />
    } @else if (order.value(); as order) {
      @if (order.allowedActions.includes('EDIT')) {
        @if (scope() === 'admin') {
          <app-notice class="max-w-[760px]">
            {{ order.owner | fullName }} will be notified of this change.
          </app-notice>
        }
        <app-order-form
          submitLabel="Save changes"
          [whyLabel]="scope() === 'admin' ? 'Why is it needed?' : 'Why do you need it?'"
          [initial]="order"
          [cancelUrl]="url()"
          [save]="save"
        />
      } @else {
        <app-notice icon="lucideLock">
          This order can't be edited any more.
          <a action class="text-link" [routerLink]="url()">Back to the order</a>
        </app-notice>
      }
    } @else {
      <app-loading-rows class="max-w-[760px]" />
    }
  `,
})
export class EditOrder implements FormPage {
  private readonly api = inject(OrdersApi);
  private readonly router = inject(Router);
  private readonly orderForm = viewChild(OrderForm);

  readonly id = input.required<string>();
  /** From the route. */
  readonly scope = input.required<Scope>();

  protected readonly order = apiResource<OrderDetails>(
    () => `${ordersUrl(this.scope())}/${this.id()}`,
  );
  private readonly listUrl = computed(() =>
    this.scope() === 'admin' ? '/admin/orders' : '/my/orders',
  );
  protected readonly url = computed(() => `${this.listUrl()}/${this.id()}`);

  constructor() {
    pageTrail(() => [
      { label: this.scope() === 'admin' ? 'Orders' : 'My orders', url: this.listUrl() },
      { label: this.order.value()?.title ?? `#${this.id()}`, url: this.url() },
      { label: 'Edit' },
    ]);
  }

  protected readonly save = async (order: OrderCreate): Promise<void> => {
    const { title, quantity, comment } = order;
    await this.api.update(this.scope(), Number(this.id()), { title, quantity, comment });
    toast.success('Order updated.');
    await this.router.navigateByUrl(this.url());
  };

  hasUnsavedChanges(): boolean {
    return this.orderForm()?.hasUnsavedChanges() ?? false;
  }
}
