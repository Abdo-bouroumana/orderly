import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { apiResource } from '../../core/api/api-resource';
import { AuthStore } from '../../core/auth/auth-store';
import { Dashboard } from '../../core/models/dashboard.model';
import { OrderStatus, OrderSummary } from '../../core/models/order.model';
import { Page } from '../../core/models/page.model';
import { UserSummary } from '../../core/models/user.model';
import { pageTrail } from '../../core/page-trail';
import { DayPipe, fullName, FullNamePipe } from '../../shared/format';
import { FilterImports, Tab } from '../../shared/list/filters';
import { ListQuery } from '../../shared/list/list-query';
import { NoResults } from '../../shared/list/no-results';
import { Pagination } from '../../shared/list/pagination';
import { SortHeader } from '../../shared/list/sort-header';
import { LoadProblem } from '../../shared/ui/load-problem';
import { LoadingRows } from '../../shared/ui/loading-rows';
import { StatusBadge } from '../../shared/ui/status-badge';
import { Tag } from '../../shared/ui/tag';
import { USERS_URL } from '../users/users-api';
import { AdminOrderButtons } from './admin-order-buttons';
import { ORDER_STATUSES, ORDER_TYPES, typeLabel } from './order-labels';
import { ordersUrl } from './orders-api';

@Component({
  selector: 'app-admin-orders',
  imports: [
    AdminOrderButtons,
    DayPipe,
    FilterImports,
    FullNamePipe,
    HlmButton,
    LoadingRows,
    LoadProblem,
    NgIcon,
    NoResults,
    Pagination,
    RouterLink,
    SortHeader,
    StatusBadge,
    Tag,
  ],
  providers: [ListQuery],
  host: { class: 'contents' },
  templateUrl: './admin-orders.html',
})
export class AdminOrders {
  protected readonly query = inject(ListQuery);
  protected readonly auth = inject(AuthStore);
  protected readonly types = ORDER_TYPES;
  protected readonly typeLabel = typeLabel;

  protected readonly orders = apiResource<Page<OrderSummary>>(() => ({
    url: ordersUrl('admin'),
    params: this.query.toApi(),
  }));

  /** The numbers on the tabs: the totals, whatever the other filters. */
  private readonly dashboard = apiResource<Dashboard>(() => '/api/admin/dashboard');
  protected readonly tabs = computed<Tab[]>(() => {
    const counts = this.dashboard.value()?.orders;
    return [
      { value: '', label: 'All' },
      ...ORDER_STATUSES.map(({ value, label }) => ({
        value,
        label,
        count: counts?.[value.toLowerCase() as Lowercase<OrderStatus>],
      })),
    ];
  });

  /** ?userId=12, when coming from the page of a user. */
  private readonly owner = apiResource<UserSummary>(() =>
    this.query.value('userId') ? `${USERS_URL}/${this.query.value('userId')}` : undefined,
  );
  protected readonly ownerName = computed(() => {
    const id = this.query.value('userId');
    const owner = this.owner.value();
    return id && (owner ? fullName(owner) : `user #${id}`);
  });

  constructor() {
    pageTrail(() => [{ label: 'Administration' }, { label: 'Orders' }]);
  }

  protected reload(): void {
    this.orders.reload();
    this.dashboard.reload();
  }
}
