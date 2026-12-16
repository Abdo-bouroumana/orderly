import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { apiResource } from '../../core/api/api-resource';
import { OrderSummary } from '../../core/models/order.model';
import { Page } from '../../core/models/page.model';
import { pageTrail } from '../../core/page-trail';
import { DayPipe } from '../../shared/format';
import { FilterImports } from '../../shared/list/filters';
import { ListQuery } from '../../shared/list/list-query';
import { NoResults } from '../../shared/list/no-results';
import { Pagination } from '../../shared/list/pagination';
import { SortHeader } from '../../shared/list/sort-header';
import { LoadProblem } from '../../shared/ui/load-problem';
import { LoadingRows } from '../../shared/ui/loading-rows';
import { StatusBadge } from '../../shared/ui/status-badge';
import { Tag } from '../../shared/ui/tag';
import { OrderActions } from './order-actions';
import { ORDER_STATUSES, ORDER_TYPES, typeLabel } from './order-labels';
import { ordersUrl } from './orders-api';

@Component({
  selector: 'app-my-orders',
  imports: [
    DayPipe,
    FilterImports,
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
  templateUrl: './my-orders.html',
})
export class MyOrders {
  protected readonly query = inject(ListQuery);
  protected readonly actions = inject(OrderActions);
  protected readonly types = ORDER_TYPES;
  protected readonly statuses = ORDER_STATUSES;
  protected readonly typeLabel = typeLabel;

  protected readonly orders = apiResource<Page<OrderSummary>>(() => ({
    url: ordersUrl('me'),
    params: this.query.toApi(),
  }));

  constructor() {
    pageTrail(() => [{ label: 'My orders' }]);
  }

  protected async after(action: Promise<boolean>): Promise<void> {
    if (await action) this.orders.reload();
  }
}
