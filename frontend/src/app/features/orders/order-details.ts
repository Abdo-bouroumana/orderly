import { Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { apiResource } from '../../core/api/api-resource';
import { OrderDetails as Order } from '../../core/models/order.model';
import { pageTrail } from '../../core/page-trail';
import { DayAndTimePipe, DayPipe, FullNamePipe } from '../../shared/format';
import { Detail } from '../../shared/ui/detail';
import { LoadProblem } from '../../shared/ui/load-problem';
import { LoadingRows } from '../../shared/ui/loading-rows';
import { Notice } from '../../shared/ui/notice';
import { StatusBadge } from '../../shared/ui/status-badge';
import { ReturnActions } from '../returns/return-actions';
import { OrderActions } from './order-actions';
import { typeLabel } from './order-labels';
import { OrderProgress } from './order-progress';
import { ordersUrl } from './orders-api';

/** One of my orders. The page of the admins is admin-order-details. */
@Component({
  selector: 'app-order-details',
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
    OrderProgress,
    RouterLink,
    StatusBadge,
  ],
  host: { class: 'contents' },
  templateUrl: './order-details.html',
})
export class OrderDetails {
  protected readonly actions = inject(OrderActions);
  protected readonly returnActions = inject(ReturnActions);
  protected readonly typeLabel = typeLabel;

  readonly id = input.required<string>();
  protected readonly order = apiResource<Order>(() => `${ordersUrl('me')}/${this.id()}`);

  /** What the end of the 7 days means: after an accepted return, no other one is possible. */
  protected readonly returnDateLabel = computed(() => {
    if (this.returnPeriodOver()) return 'Return period ended';
    const accepted = this.order.value()?.returnRequests.some((r) => r.status === 'ACCEPTED');
    return accepted ? 'Return period ends' : 'Return possible until';
  });

  protected readonly returnPeriodOver = computed(() => {
    const end = this.order.value()?.returnWindowEndsAt;
    return !!end && new Date(end).getTime() <= Date.now();
  });

  constructor() {
    pageTrail(() => [
      { label: 'My orders', url: '/my/orders' },
      { label: this.order.value()?.title ?? `#${this.id()}` },
    ]);
  }

  protected async after(action: Promise<boolean>): Promise<void> {
    if (await action) this.order.reload();
  }
}
