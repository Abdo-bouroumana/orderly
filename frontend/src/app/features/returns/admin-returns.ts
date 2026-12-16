import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { apiResource } from '../../core/api/api-resource';
import { AuthStore } from '../../core/auth/auth-store';
import { Dashboard } from '../../core/models/dashboard.model';
import { Page } from '../../core/models/page.model';
import { ReturnRequest } from '../../core/models/return-request.model';
import { pageTrail } from '../../core/page-trail';
import { DayPipe, FullNamePipe } from '../../shared/format';
import { datesToApi, FilterImports, Tab } from '../../shared/list/filters';
import { ListQuery } from '../../shared/list/list-query';
import { NoResults } from '../../shared/list/no-results';
import { Pagination } from '../../shared/list/pagination';
import { LoadProblem } from '../../shared/ui/load-problem';
import { LoadingRows } from '../../shared/ui/loading-rows';
import { StatusBadge } from '../../shared/ui/status-badge';
import { Tag } from '../../shared/ui/tag';
import { ReturnDecision } from './return-decision';
import { RETURN_SORTS, RETURN_STATUSES } from './return-labels';

/** Opens on the pending requests, the work to do: "all" must be asked for (?status=ALL). */
@Component({
  selector: 'app-admin-returns',
  imports: [
    DayPipe,
    FilterImports,
    FullNamePipe,
    LoadingRows,
    LoadProblem,
    NoResults,
    Pagination,
    ReturnDecision,
    RouterLink,
    StatusBadge,
    Tag,
  ],
  providers: [ListQuery],
  host: { class: 'contents' },
  template: `
    <h1 class="page-title">Return requests</h1>
    <div class="flex flex-col gap-4">
      <app-status-tabs [tabs]="tabs()" />
      <div class="flex flex-wrap items-end gap-3">
        <app-text-filter label="Employee first name" name="firstName" />
        <app-text-filter label="Employee last name" name="lastName" />
        <app-dates-filter label="Sent between" />
        <app-select-filter
          class="sm:w-[200px]"
          label="Sort by"
          name="sort"
          all="Sent, newest first"
          [options]="sorts"
        />
        <app-clear-filters />
      </div>

      @if (requests.problem(); as problem) {
        <app-load-problem [problem]="problem" (retry)="requests.reload()" />
      } @else if (requests.value(); as page) {
        @for (request of page.content; track request.id) {
          <article
            class="rounded-card grid gap-x-7 gap-y-5 border p-5 lg:grid-cols-[200px_minmax(0,1fr)_240px]"
          >
            <div class="flex min-w-0 flex-col gap-2">
              <span class="text-[15px] wrap-anywhere">
                <a
                  class="font-medium hover:underline"
                  [routerLink]="['/admin/orders', request.order.id]"
                  >{{ request.order.title }}</a
                >
                <span class="text-subtle">&nbsp;#{{ request.order.id }}</span>
              </span>
              <span class="flex flex-wrap items-center gap-1.5">
                {{ request.order.owner | fullName }}
                @if (request.order.owner.id === auth.user()?.id) {
                  <app-tag>You</app-tag>
                }
              </span>
              <span class="text-muted-foreground text-[13px]"
                >Sent {{ request.createdAt | day }}</span
              >
            </div>
            <div class="flex min-w-0 flex-col gap-1.5">
              <span class="caps">Explanation</span>
              <p
                class="text-[15px] leading-relaxed wrap-break-word whitespace-pre-line"
                [textContent]="request.reason"
              ></p>
            </div>
            <div class="flex min-w-0 flex-col items-start gap-2.5">
              <app-status [status]="request.status" />
              @if (request.status === 'PENDING') {
                <app-return-decision [request]="request" (changed)="reload()" />
              }
              @if (request.decidedBy; as admin) {
                <p class="text-[13px] leading-5 wrap-break-word whitespace-pre-line">
                  <span class="font-medium"
                    >{{ admin | fullName }}, {{ request.decidedAt | day }}</span
                  >{{ request.adminComment ? ': "' + request.adminComment + '"' : '. No comment.' }}
                </p>
              }
            </div>
          </article>
        } @empty {
          <app-no-results class="w-full" icon="lucideCheck" empty="No return requests to review." />
        }
        @if (page.content.length) {
          <app-pagination [page]="page" />
        }
      } @else {
        <app-loading-rows />
      }
    </div>
  `,
})
export class AdminReturns {
  protected readonly query = inject(ListQuery);
  protected readonly auth = inject(AuthStore);
  protected readonly sorts = RETURN_SORTS;

  protected readonly requests = apiResource<Page<ReturnRequest>>(() => {
    const status = this.query.value('status') || 'PENDING';
    return {
      url: '/api/admin/return-requests',
      params: this.query.toApi({
        status: status === 'ALL' ? null : status,
        ...datesToApi(this.query),
      }),
    };
  });

  private readonly dashboard = apiResource<Dashboard>(() => '/api/admin/dashboard');
  protected readonly tabs = computed<Tab[]>(() => [
    { value: '', label: 'Pending', count: this.dashboard.value()?.pendingReturnRequests },
    ...RETURN_STATUSES.slice(1),
    { value: 'ALL', label: 'All' },
  ]);

  constructor() {
    pageTrail(() => [{ label: 'Administration' }, { label: 'Return requests' }]);
  }

  protected reload(): void {
    this.requests.reload();
    this.dashboard.reload();
  }
}
