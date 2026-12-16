import { Component, computed } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { apiResource } from '../../core/api/api-resource';
import { Dashboard as DashboardData } from '../../core/models/dashboard.model';
import { pageTrail } from '../../core/page-trail';
import { DayPipe, FullNamePipe } from '../../shared/format';
import { LoadProblem } from '../../shared/ui/load-problem';
import { LoadingRows } from '../../shared/ui/loading-rows';
import { Status, StatusBadge } from '../../shared/ui/status-badge';
import { AdminOrderButtons } from '../orders/admin-order-buttons';
import { ReturnDecision } from '../returns/return-decision';

interface Total {
  status: Status;
  count: number;
  query: Record<string, string>;
}

@Component({
  selector: 'app-dashboard',
  imports: [
    AdminOrderButtons,
    DayPipe,
    FullNamePipe,
    HlmButton,
    LoadingRows,
    LoadProblem,
    NgIcon,
    ReturnDecision,
    RouterLink,
    StatusBadge,
  ],
  host: { class: 'contents' },
  templateUrl: './dashboard.html',
})
export class Dashboard {
  protected readonly dashboard = apiResource<DashboardData>(() => '/api/admin/dashboard');

  protected readonly attention = computed(() => {
    const data = this.dashboard.value();
    if (!data) return [];
    return [
      {
        label: 'Pending orders',
        count: data.orders.pending,
        text: 'Waiting for your decision',
        url: '/admin/orders',
        query: { status: 'PENDING' },
      },
      {
        label: 'Pending return requests',
        count: data.pendingReturnRequests,
        text: 'Waiting for your decision',
        url: '/admin/return-requests',
        query: {},
      },
      {
        label: 'Confirmed orders, to deliver',
        count: data.orders.confirmed,
        text: 'Waiting for delivery',
        url: '/admin/orders',
        query: { status: 'CONFIRMED' },
      },
    ];
  });
  protected readonly nothingWaits = computed(() => this.attention().every((card) => !card.count));

  protected readonly totals = computed<{ title: string; url: string; items: Total[] }[]>(() => {
    const data = this.dashboard.value();
    if (!data) return [];
    const total = (status: Status, count: number): Total => ({ status, count, query: { status } });
    return [
      {
        title: 'Orders',
        url: '/admin/orders',
        items: [
          total('PENDING', data.orders.pending),
          total('CONFIRMED', data.orders.confirmed),
          total('DELIVERED', data.orders.delivered),
          total('CANCELLED', data.orders.cancelled),
        ],
      },
      {
        title: 'Users',
        url: '/admin/users',
        items: [
          total('ACTIVE', data.users.active),
          total('INVITED', data.users.invited),
          total('INACTIVE', data.users.inactive),
          { status: 'DELETED', count: data.users.deleted, query: { deleted: 'true' } },
        ],
      },
    ];
  });

  constructor() {
    pageTrail(() => [{ label: 'Administration' }, { label: 'Dashboard' }]);
  }
}
