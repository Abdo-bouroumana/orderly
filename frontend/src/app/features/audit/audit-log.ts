import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmNativeSelectImports } from '@spartan-ng/helm/native-select';
import { apiResource } from '../../core/api/api-resource';
import { AuditEntry } from '../../core/models/audit.model';
import { Page } from '../../core/models/page.model';
import { UserSummary } from '../../core/models/user.model';
import { pageTrail } from '../../core/page-trail';
import { fullName } from '../../shared/format';
import { datesToApi, FilterImports } from '../../shared/list/filters';
import { ListQuery } from '../../shared/list/list-query';
import { NoResults } from '../../shared/list/no-results';
import { Pagination } from '../../shared/list/pagination';
import { SortHeader } from '../../shared/list/sort-header';
import { LoadProblem } from '../../shared/ui/load-problem';
import { LoadingRows } from '../../shared/ui/loading-rows';
import { UserPicker } from '../users/user-picker';
import { USERS_URL } from '../users/users-api';
import { actionLabel, actorName, AUDIT_ACTIONS, describeDetails } from './describe';

/** Details longer than this are shortened, with "Show all". */
const LONG = 90;

@Component({
  selector: 'app-audit-log',
  imports: [
    DatePipe,
    FilterImports,
    HlmNativeSelectImports,
    LoadingRows,
    LoadProblem,
    NgIcon,
    NoResults,
    Pagination,
    RouterLink,
    SortHeader,
    UserPicker,
  ],
  providers: [ListQuery],
  host: { class: 'contents' },
  templateUrl: './audit-log.html',
})
export class AuditLog {
  protected readonly query = inject(ListQuery);
  protected readonly groups = AUDIT_ACTIONS.map(({ group, actions }) => ({
    group,
    actions: Object.entries(actions).map(([value, label]) => ({ value, label })),
  }));
  protected readonly targets = [
    { value: 'USER', label: 'User' },
    { value: 'ORDER', label: 'Order' },
    { value: 'RETURN_REQUEST', label: 'Return request' },
  ];

  protected readonly log = apiResource<Page<AuditEntry>>(() => ({
    url: '/api/admin/audit-log',
    params: this.query.toApi(datesToApi(this.query)),
  }));

  protected readonly rows = computed(() =>
    this.log.value()?.content.map((entry) => {
      const details = describeDetails(entry.action, entry.details);
      const long = details.length > LONG;
      return {
        ...entry,
        who: actorName(entry.actor, 'Unknown'),
        label: actionLabel(entry.action),
        target: targetOf(entry),
        details,
        long,
        short: long ? `${details.slice(0, LONG).trimEnd()}...` : details,
      };
    }),
  );
  /** The entry whose long details are fully shown. */
  protected readonly opened = signal<number | null>(null);

  /** The address holds the id of the person: their name must be asked for. */
  private readonly actor = apiResource<UserSummary>(() =>
    this.query.value('actorId') ? `${USERS_URL}/${this.query.value('actorId')}` : undefined,
  );
  protected readonly actorLabel = computed(() => {
    const id = this.query.value('actorId');
    const actor = this.actor.value();
    return id && (actor ? fullName(actor) : `User #${id}`);
  });

  constructor() {
    pageTrail(() => [{ label: 'Administration' }, { label: 'Audit log' }]);
  }

  protected choose(person: UserSummary | null): void {
    if (person) this.query.filter('actorId', String(person.id));
  }
}

/** The log only keeps the number of what it's about, not its title. */
function targetOf({ targetType, targetId }: AuditEntry): { label: string; url?: string } | null {
  switch (targetType) {
    case 'ORDER':
      return { label: `Order #${targetId}`, url: `/admin/orders/${targetId}` };
    case 'USER':
      return targetId ? { label: `User #${targetId}`, url: `/admin/users/${targetId}` } : null;
    case 'RETURN_REQUEST':
      return { label: `Return request #${targetId}` };
    default:
      return null;
  }
}
