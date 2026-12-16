import { Component, inject, viewChild } from '@angular/core';
import { Router } from '@angular/router';
import { toast } from '@spartan-ng/brain/sonner';
import { pageTrail } from '../../core/page-trail';
import { FormPage } from '../../shared/ui/unsaved-changes';
import { UserForm } from './user-form';
import { UserForm as UserFormValue, UsersApi } from './users-api';

@Component({
  selector: 'app-new-user',
  imports: [UserForm],
  host: { class: 'contents' },
  template: `
    <div class="flex flex-col gap-1.5">
      <h1 class="page-title">New user</h1>
      <p class="text-muted-foreground">Invite someone. They choose their own password.</p>
    </div>
    <app-user-form cancelUrl="/admin/users" [save]="save" />
  `,
})
export class NewUser implements FormPage {
  private readonly api = inject(UsersApi);
  private readonly router = inject(Router);
  private readonly userForm = viewChild.required(UserForm);

  constructor() {
    pageTrail(() => [{ label: 'Users', url: '/admin/users' }, { label: 'New user' }]);
  }

  protected readonly save = async (user: UserFormValue): Promise<void> => {
    const { id, email } = await this.api.create(user);
    toast.success(`Invitation sent to ${email}.`);
    await this.router.navigate(['/admin/users', id]);
  };

  hasUnsavedChanges(): boolean {
    return this.userForm().hasUnsavedChanges();
  }
}
