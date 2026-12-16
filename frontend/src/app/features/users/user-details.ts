import { Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { apiResource } from '../../core/api/api-resource';
import { AuthStore } from '../../core/auth/auth-store';
import { OrderSummary } from '../../core/models/order.model';
import { Page } from '../../core/models/page.model';
import { UserSummary } from '../../core/models/user.model';
import { pageTrail } from '../../core/page-trail';
import { DayAndTimePipe, DayPipe, fullName, FullNamePipe } from '../../shared/format';
import { Detail } from '../../shared/ui/detail';
import { Initials } from '../../shared/ui/initials';
import { LoadProblem } from '../../shared/ui/load-problem';
import { LoadingRows } from '../../shared/ui/loading-rows';
import { Notice } from '../../shared/ui/notice';
import { StatusBadge } from '../../shared/ui/status-badge';
import { Tag } from '../../shared/ui/tag';
import { typeLabel } from '../orders/order-labels';
import { ordersUrl } from '../orders/orders-api';
import { UserActions } from './user-actions';
import { UserMenu } from './user-menu';
import { USERS_URL } from './users-api';

@Component({
  selector: 'app-user-details',
  imports: [
    DayAndTimePipe,
    DayPipe,
    Detail,
    FullNamePipe,
    HlmButton,
    Initials,
    LoadingRows,
    LoadProblem,
    NgIcon,
    Notice,
    RouterLink,
    StatusBadge,
    Tag,
    UserMenu,
  ],
  host: { class: 'contents' },
  templateUrl: './user-details.html',
})
export class UserDetails {
  private readonly auth = inject(AuthStore);
  protected readonly actions = inject(UserActions);
  protected readonly typeLabel = typeLabel;

  readonly id = input.required<string>();
  protected readonly user = apiResource<UserSummary>(() => `${USERS_URL}/${this.id()}`);
  protected readonly orders = apiResource<Page<OrderSummary>>(() => ({
    url: ordersUrl('admin'),
    params: { userId: this.id(), size: 5 },
  }));

  protected readonly me = computed(() => this.user.value()?.id === this.auth.user()?.id);
  protected readonly canOrder = computed(() => {
    const user = this.user.value();
    return !!user && user.status === 'ACTIVE' && !user.deleted && !user.founder && !this.me();
  });

  constructor() {
    pageTrail(() => {
      const user = this.user.value();
      return [
        { label: 'Users', url: '/admin/users' },
        { label: user ? fullName(user) : `#${this.id()}` },
      ];
    });
  }

  protected reload(): void {
    this.user.reload();
    this.orders.reload(); // closing an account cancels its orders
  }

  protected async after(action: Promise<boolean>): Promise<void> {
    if (await action) this.reload();
  }
}
