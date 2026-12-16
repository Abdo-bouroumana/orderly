import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { HlmSwitch } from '@spartan-ng/helm/switch';
import { HlmTooltip } from '@spartan-ng/helm/tooltip';
import { apiResource } from '../../core/api/api-resource';
import { AuthStore } from '../../core/auth/auth-store';
import { Page } from '../../core/models/page.model';
import { UserSummary } from '../../core/models/user.model';
import { pageTrail } from '../../core/page-trail';
import { DayPipe, FullNamePipe } from '../../shared/format';
import { FilterImports } from '../../shared/list/filters';
import { ListQuery } from '../../shared/list/list-query';
import { NoResults } from '../../shared/list/no-results';
import { Pagination } from '../../shared/list/pagination';
import { SortHeader } from '../../shared/list/sort-header';
import { LoadProblem } from '../../shared/ui/load-problem';
import { LoadingRows } from '../../shared/ui/loading-rows';
import { Notice } from '../../shared/ui/notice';
import { StatusBadge, statusLabel } from '../../shared/ui/status-badge';
import { Tag } from '../../shared/ui/tag';
import { UserActions } from './user-actions';
import { UserMenu } from './user-menu';
import { USERS_URL } from './users-api';

@Component({
  selector: 'app-users',
  imports: [
    DayPipe,
    FilterImports,
    FullNamePipe,
    HlmButton,
    HlmSwitch,
    HlmTooltip,
    LoadingRows,
    LoadProblem,
    NgIcon,
    NoResults,
    Notice,
    Pagination,
    RouterLink,
    SortHeader,
    StatusBadge,
    Tag,
    UserMenu,
  ],
  providers: [ListQuery],
  host: { class: 'contents' },
  templateUrl: './users.html',
})
export class Users {
  protected readonly query = inject(ListQuery);
  protected readonly auth = inject(AuthStore);
  protected readonly actions = inject(UserActions);

  protected readonly roles = [
    { value: 'USER', label: 'User' },
    { value: 'ADMIN', label: 'Admin' },
  ];
  protected readonly statuses = (['INVITED', 'ACTIVE', 'INACTIVE'] as const).map((value) => ({
    value,
    label: statusLabel(value),
  }));

  /** ?deleted=true shows only the deleted accounts, instead of the others (USR-05). */
  protected readonly showDeleted = computed(() => this.query.value('deleted') === 'true');

  protected readonly users = apiResource<Page<UserSummary>>(() => ({
    url: USERS_URL,
    params: this.query.toApi(),
  }));

  constructor() {
    pageTrail(() => [{ label: 'Administration' }, { label: 'Users' }]);
  }

  protected async after(action: Promise<boolean>): Promise<void> {
    if (await action) this.users.reload();
  }
}
