import { Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { apiResource } from '../../core/api/api-resource';
import { AuthStore } from '../../core/auth/auth-store';
import { OrderDetails } from '../../core/models/order.model';
import { pageTrail } from '../../core/page-trail';
import { DayAndTimePipe, DayPipe, fullName, FullNamePipe } from '../../shared/format';
import { Detail } from '../../shared/ui/detail';
import { LoadProblem } from '../../shared/ui/load-problem';
import { LoadingRows } from '../../shared/ui/loading-rows';
import { Notice } from '../../shared/ui/notice';
import { StatusBadge } from '../../shared/ui/status-badge';
import { Tag } from '../../shared/ui/tag';
import { actorName, describeHistory } from '../audit/describe';
import { ReturnDecision } from '../returns/return-decision';
import { OrderActions } from './order-actions';
import { typeLabel } from './order-labels';
import { ordersUrl } from './orders-api';

/** Any order, for an admin: what's needed to decide, and who did what. */
@Component({
  selector: 'app-admin-order-details',
  imports: [
    DayAndTimePipe,
    DayPipe,
    Detail,
    FullNamePipe,
    HlmButton,
    LoadingRows,
    LoadProblem,
    NgIcon,
    Notice,
    ReturnDecision,
    RouterLink,
    StatusBadge,
    Tag,
  ],
  host: { class: 'contents' },
  templateUrl: './admin-order-details.html',
})
export class AdminOrderDetails {
  private readonly auth = inject(AuthStore);
  protected readonly actions = inject(OrderActions);
  protected readonly typeLabel = typeLabel;

  readonly id = input.required<string>();
  protected readonly order = apiResource<OrderDetails>(() => `${ordersUrl('admin')}/${this.id()}`);

  protected readonly mine = computed(() => this.order.value()?.owner.id === this.auth.user()?.id);
  protected readonly returnPending = computed(() =>
    this.order.value()?.returnRequests.some((request) => request.status === 'PENDING'),
  );
  protected readonly history = computed(() => {
    const order = this.order.value();
    return order?.history.map((entry) => ({
      text: describeHistory(entry, fullName(order.owner)),
      by: actorName(entry.by, 'System'),
      at: entry.at,
    }));
  });

  constructor() {
    pageTrail(() => [
      { label: 'Orders', url: '/admin/orders' },
      { label: this.order.value()?.title ?? `#${this.id()}` },
    ]);
  }

  protected reload(): void {
    this.order.reload();
  }

  protected async after(action: Promise<boolean>): Promise<void> {
    if (await action) this.reload();
  }
}
