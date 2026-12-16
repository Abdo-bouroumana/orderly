import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Page } from '../../core/models/page.model';
import { Role, UserSummary } from '../../core/models/user.model';

export const USERS_URL = '/api/admin/users';

export interface UserForm {
  firstName: string;
  lastName: string;
  email: string;
  role: Role;
}

@Service()
export class UsersApi {
  private readonly http = inject(HttpClient);

  create(user: UserForm): Promise<UserSummary> {
    return firstValueFrom(this.http.post<UserSummary>(USERS_URL, user));
  }

  update(id: number, user: UserForm): Promise<UserSummary> {
    return firstValueFrom(this.http.put<UserSummary>(`${USERS_URL}/${id}`, user));
  }

  delete(id: number): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`${USERS_URL}/${id}`));
  }

  run(
    id: number,
    action: 'deactivate' | 'reactivate' | 'restore' | 'resend-invitation' | 'send-password-reset',
  ): Promise<unknown> {
    return firstValueFrom(this.http.post(`${USERS_URL}/${id}/${action}`, null));
  }

  /**
   * People whose first or last name contains the text ("rah", "nadia r"). The API filters the
   * two names separately, so one word needs two searches.
   */
  async search(text: string, onlyActive: boolean): Promise<UserSummary[]> {
    const [first, ...rest] = text.trim().split(/\s+/);
    if (!first) return [];
    const filters: Record<string, string>[] = rest.length
      ? [{ firstName: first, lastName: rest.join(' ') }]
      : [{ lastName: first }, { firstName: first }];
    const pages = await Promise.all(
      filters.map((filter) =>
        firstValueFrom(
          this.http.get<Page<UserSummary>>(USERS_URL, {
            params: { ...filter, size: 8, ...(onlyActive && { status: 'ACTIVE' }) },
          }),
        ),
      ),
    );
    const found = new Map(pages.flatMap((page) => page.content).map((user) => [user.id, user]));
    return [...found.values()];
  }
}
