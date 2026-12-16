import { Component, computed, inject, input, viewChild } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { toast } from '@spartan-ng/brain/sonner';
import { apiResource } from '../../core/api/api-resource';
import { AuthStore } from '../../core/auth/auth-store';
import { UserSummary } from '../../core/models/user.model';
import { pageTrail } from '../../core/page-trail';
import { fullName } from '../../shared/format';
import { LoadProblem } from '../../shared/ui/load-problem';
import { LoadingRows } from '../../shared/ui/loading-rows';
import { Notice } from '../../shared/ui/notice';
import { FormPage } from '../../shared/ui/unsaved-changes';
import { UserForm } from './user-form';
import { UserForm as UserFormValue, USERS_URL, UsersApi } from './users-api';

@Component({
  selector: 'app-edit-user',
  imports: [LoadingRows, LoadProblem, Notice, RouterLink, UserForm],
  host: { class: 'contents' },
  template: `
    <h1 class="page-title">Edit user</h1>
    @if (user.problem(); as problem) {
      <app-load-problem [problem]="problem" (retry)="user.reload()" />
    } @else if (user.value(); as user) {
      @if (user.allowedActions.includes('EDIT')) {
        <app-user-form [initial]="user" [cancelUrl]="url()" [save]="save" />
      } @else {
        <app-notice icon="lucideLock">
          This account can't be changed.
          <a action class="text-link" [routerLink]="url()">Back to the account</a>
        </app-notice>
      }
    } @else {
      <app-loading-rows class="max-w-[760px]" />
    }
  `,
})
export class EditUser implements FormPage {
  private readonly api = inject(UsersApi);
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);
  private readonly userForm = viewChild(UserForm);

  readonly id = input.required<string>();
  protected readonly user = apiResource<UserSummary>(() => `${USERS_URL}/${this.id()}`);
  protected readonly url = computed(() => `/admin/users/${this.id()}`);

  constructor() {
    pageTrail(() => {
      const user = this.user.value();
      return [
        { label: 'Users', url: '/admin/users' },
        { label: user ? fullName(user) : `#${this.id()}`, url: this.url() },
        { label: 'Edit' },
      ];
    });
  }

  protected readonly save = async (form: UserFormValue): Promise<void> => {
    const saved = await this.api.update(Number(this.id()), form);
    if (saved.id === this.auth.user()?.id) await this.auth.reloadUser();
    toast.success('Account updated.');
    await this.router.navigateByUrl(this.url());
  };

  hasUnsavedChanges(): boolean {
    return this.userForm()?.hasUnsavedChanges() ?? false;
  }
}
