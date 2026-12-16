import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { apiResource } from '../../core/api/api-resource';
import { Page } from '../../core/models/page.model';
import { ReturnRequest } from '../../core/models/return-request.model';
import { pageTrail } from '../../core/page-trail';
import { DayPipe, FullNamePipe } from '../../shared/format';
import { FilterImports } from '../../shared/list/filters';
import { ListQuery } from '../../shared/list/list-query';
import { NoResults } from '../../shared/list/no-results';
import { Pagination } from '../../shared/list/pagination';
import { LoadProblem } from '../../shared/ui/load-problem';
import { LoadingRows } from '../../shared/ui/loading-rows';
import { Notice } from '../../shared/ui/notice';
import { StatusBadge } from '../../shared/ui/status-badge';
import { ReturnActions } from './return-actions';
import { RETURN_SORTS, RETURN_STATUSES } from './return-labels';

@Component({
  selector: 'app-my-returns',
  imports: [
    DayPipe,
    FilterImports,
    FullNamePipe,
    HlmButton,
    LoadingRows,
    LoadProblem,
    NgIcon,
    NoResults,
    Notice,
    Pagination,
    RouterLink,
    StatusBadge,
  ],
  providers: [ListQuery],
  host: { class: 'contents' },
  template: `
    <h1 class="page-title">My return requests</h1>
    <app-notice>
      To request a return, open a delivered order.
      <a class="text-link" routerLink="/my/orders">Go to My orders</a>
    </app-notice>

    <div class="flex flex-col gap-4">
      <div class="flex flex-wrap items-end gap-3">
        <app-select-filter
          class="sm:w-[200px]"
          label="Status"
          name="status"
          all="All statuses"
          [options]="statuses"
        />
        <app-select-filter
          class="sm:w-[220px]"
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
          <article class="rounded-card flex flex-col gap-3 border p-5">
            <div class="flex flex-wrap items-center gap-x-3 gap-y-2">
              <span class="text-[15px] wrap-anywhere">
                <a
                  class="font-medium hover:underline"
                  [routerLink]="['/my/orders', request.order.id]"
                  >{{ request.order.title }}</a
                >
                <span class="text-subtle">&nbsp;#{{ request.order.id }}</span>
              </span>
              <app-status [status]="request.status" />
              <span class="text-muted-foreground ms-auto text-[13px]"
                >Sent {{ request.createdAt | day }}</span
              >
              @if (request.allowedActions.includes('WITHDRAW')) {
                <button
                  hlmBtn
                  variant="outline"
                  size="sm"
                  type="button"
                  (click)="after(actions.withdraw(request))"
                >
                  <ng-icon name="lucideUndo2" aria-hidden="true" />Withdraw
                </button>
              }
            </div>
            <div class="grid gap-x-7 gap-y-3 md:grid-cols-2">
              <div class="flex min-w-0 flex-col gap-1">
                <span class="caps">My explanation</span>
                <p
                  class="leading-relaxed wrap-break-word whitespace-pre-line"
                  [textContent]="request.reason"
                ></p>
              </div>
              <div class="flex min-w-0 flex-col gap-1">
                <span class="caps">Answer</span>
                @if (request.decidedBy; as admin) {
                  <p class="leading-relaxed wrap-break-word whitespace-pre-line">
                    <span class="font-medium"
                      >{{ admin | fullName }}, {{ request.decidedAt | day }}</span
                    >{{
                      request.adminComment ? ': "' + request.adminComment + '"' : '. No comment.'
                    }}
                  </p>
                } @else {
                  <p class="text-subtle">—</p>
                }
              </div>
            </div>
          </article>
        } @empty {
          <app-no-results
            empty="You haven't requested any return. You can return a product within 7 days of its delivery."
          />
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
export class MyReturns {
  private readonly query = inject(ListQuery);
  protected readonly actions = inject(ReturnActions);
  protected readonly statuses = RETURN_STATUSES;
  protected readonly sorts = RETURN_SORTS;

  protected readonly requests = apiResource<Page<ReturnRequest>>(() => ({
    url: '/api/me/return-requests',
    params: this.query.toApi(),
  }));

  constructor() {
    pageTrail(() => [{ label: 'My return requests' }]);
  }

  protected async after(action: Promise<boolean>): Promise<void> {
    if (await action) this.requests.reload();
  }
}
