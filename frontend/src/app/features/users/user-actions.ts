import { inject, Service } from '@angular/core';
import { toast } from '@spartan-ng/brain/sonner';
import { runAction } from '../../core/api/run-action';
import { UserSummary } from '../../core/models/user.model';
import { fullName } from '../../shared/format';
import { ActionDialogs } from '../../shared/ui/action-dialog';
import { UsersApi } from './users-api';

const CLOSING_EFFECTS = [
  { icon: 'lucideLogOut', text: "They're signed out everywhere and can't sign in any more." },
  { icon: 'lucideBan', text: 'Their pending and confirmed orders are cancelled.' },
  { icon: 'lucideUndo2', text: 'Their pending return requests are withdrawn.' },
];

/** What an admin can do to an account. true = the page should reload its data. */
@Service()
export class UserActions {
  private readonly api = inject(UsersApi);
  private readonly dialogs = inject(ActionDialogs);

  resendInvitation(user: UserSummary): Promise<boolean> {
    return runAction(
      () => this.api.run(user.id, 'resend-invitation'),
      `Invitation sent to ${user.email}.`,
    );
  }

  sendPasswordReset(user: UserSummary): Promise<boolean> {
    return runAction(
      () => this.api.run(user.id, 'send-password-reset'),
      `Reset link sent to ${user.email}.`,
    );
  }

  reactivate(user: UserSummary): Promise<boolean> {
    return runAction(
      () => this.api.run(user.id, 'reactivate'),
      `${fullName(user)} can sign in again.`,
    );
  }

  restore(user: UserSummary): Promise<boolean> {
    return runAction(() => this.api.run(user.id, 'restore'), 'Account restored.');
  }

  async deactivate(user: UserSummary): Promise<boolean> {
    const done = await this.dialogs.open({
      title: `Deactivate ${fullName(user)}?`,
      effects: CLOSING_EFFECTS,
      note: "You can reactivate the account later, but the cancelled orders won't come back.",
      confirm: { label: 'Deactivate', icon: 'lucideUserX', danger: true },
      keep: 'Keep active',
      action: () => this.api.run(user.id, 'deactivate'),
    });
    if (done) toast.success('Account deactivated.');
    return done;
  }

  async delete(user: UserSummary): Promise<boolean> {
    const done = await this.dialogs.open({
      title: `Delete ${fullName(user)}?`,
      effects: [
        ...CLOSING_EFFECTS,
        { icon: 'lucideTrash2', text: 'The account leaves the list of users.' },
      ],
      note: `You can restore it later from "Show deleted", but the cancelled orders won't come back.`,
      confirm: { label: 'Delete', icon: 'lucideTrash2', danger: true },
      keep: 'Keep account',
      action: () => this.api.delete(user.id),
    });
    if (done) toast.success('Account deleted.');
    return done;
  }
}
