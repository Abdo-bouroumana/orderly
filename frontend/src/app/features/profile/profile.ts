import { Component, inject, signal } from '@angular/core';
import { form, FormField, FormRoot, required } from '@angular/forms/signals';
import { NgIcon } from '@ng-icons/core';
import { toast } from '@spartan-ng/brain/sonner';
import { HlmButton } from '@spartan-ng/helm/button';
import { HlmInput } from '@spartan-ng/helm/input';
import { HlmSpinner } from '@spartan-ng/helm/spinner';
import { toFormErrors } from '../../core/api/form-errors';
import { toProblem } from '../../core/api/problem';
import { AuthStore } from '../../core/auth/auth-store';
import { pageTrail } from '../../core/page-trail';
import { DayAndTimePipe, DayPipe, FullNamePipe } from '../../shared/format';
import { Detail } from '../../shared/ui/detail';
import { FormErrors } from '../../shared/ui/form-errors';
import { FormFieldBox } from '../../shared/ui/form-field';
import { Notice } from '../../shared/ui/notice';
import { RevealPassword } from '../../shared/ui/reveal-password';
import { LongEnough } from '../auth/long-enough';
import { newPasswordRules } from '../auth/new-password';

const EMPTY = { currentPassword: '', newPassword: '', confirmation: '' };

@Component({
  selector: 'app-profile',
  imports: [
    DayAndTimePipe,
    DayPipe,
    Detail,
    FormErrors,
    FormField,
    FormFieldBox,
    FormRoot,
    FullNamePipe,
    HlmButton,
    HlmInput,
    HlmSpinner,
    LongEnough,
    NgIcon,
    Notice,
    RevealPassword,
  ],
  host: { class: 'contents' },
  templateUrl: './profile.html',
})
export class Profile {
  protected readonly auth = inject(AuthStore);
  private readonly model = signal(EMPTY);

  protected readonly passwordForm = form(
    this.model,
    (path) => {
      required(path.currentPassword, { message: 'Current password is required.' });
      newPasswordRules(
        { password: path.newPassword, confirmation: path.confirmation },
        () => this.auth.user()?.email,
      );
    },
    {
      submission: {
        action: async (passwordForm) => {
          const { currentPassword, newPassword } = this.model();
          try {
            await this.auth.changePassword({ currentPassword, newPassword });
          } catch (error) {
            const problem = toProblem(error);
            return problem.code === 'WRONG_CURRENT_PASSWORD'
              ? { kind: 'wrong', message: problem.detail, fieldTree: passwordForm.currentPassword }
              : toFormErrors(error, passwordForm);
          }
          toast.success("Password changed. You've been signed out on your other devices.");
          passwordForm().reset(EMPTY);
          return undefined;
        },
      },
    },
  );

  constructor() {
    pageTrail(() => [{ label: 'Profile' }]);
  }
}
