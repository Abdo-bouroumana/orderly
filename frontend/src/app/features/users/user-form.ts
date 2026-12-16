import { Component, computed, input, linkedSignal, signal } from '@angular/core';
import { email, form, FormField, FormRoot, maxLength, validate } from '@angular/forms/signals';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { HlmInput } from '@spartan-ng/helm/input';
import { HlmSpinner } from '@spartan-ng/helm/spinner';
import { toFormErrors } from '../../core/api/form-errors';
import { toProblem } from '../../core/api/problem';
import { Role, UserSummary } from '../../core/models/user.model';
import { ChoiceCards } from '../../shared/ui/choice-cards';
import { FormErrors } from '../../shared/ui/form-errors';
import { FormFieldBox } from '../../shared/ui/form-field';
import { Notice } from '../../shared/ui/notice';
import { UserForm as UserFormValue } from './users-api';

/** The form of an account: a new one, or a change. */
@Component({
  selector: 'app-user-form',
  imports: [
    ChoiceCards,
    FormErrors,
    FormField,
    FormFieldBox,
    FormRoot,
    HlmButton,
    HlmInput,
    HlmSpinner,
    NgIcon,
    Notice,
    RouterLink,
  ],
  host: { class: 'rounded-card block max-w-[760px] border p-5 md:p-7' },
  templateUrl: './user-form.html',
})
export class UserForm {
  /** The account to change. Without it, a new one. */
  readonly initial = input<UserSummary>();
  readonly save = input.required<(user: UserFormValue) => Promise<unknown>>();
  readonly cancelUrl = input.required<string>();

  protected readonly roles = [
    { value: 'USER', label: 'User', help: 'Places orders and follows them.' },
    { value: 'ADMIN', label: 'Admin', help: 'Also manages all users, orders and returns.' },
  ];

  private readonly saved = signal(false);
  private readonly model = linkedSignal(() => {
    const user = this.initial();
    return {
      firstName: user?.firstName ?? '',
      lastName: user?.lastName ?? '',
      email: user?.email ?? '',
      role: (user?.role ?? 'USER') as string,
    };
  });

  protected readonly userForm = form(
    this.model,
    (path) => {
      for (const [field, label, max] of [
        [path.firstName, 'First name', 100],
        [path.lastName, 'Last name', 100],
        [path.email, 'Email', 255],
      ] as const) {
        validate(field, ({ value }) =>
          value().trim() ? undefined : { kind: 'required', message: `${label} is required.` },
        );
        maxLength(field, max, { message: `${label} must be at most ${max} characters.` });
      }
      email(path.email, { message: 'Email is not valid.' });
    },
    {
      submission: {
        action: async (userForm) => {
          const { firstName, lastName, email, role } = this.model();
          this.saved.set(true); // save() goes to the next page: don't ask to stay here
          try {
            await this.save()({
              firstName: firstName.trim(),
              lastName: lastName.trim(),
              email: email.trim(),
              role: role as Role,
            });
          } catch (error) {
            this.saved.set(false);
            const problem = toProblem(error);
            return problem.code === 'EMAIL_ALREADY_USED'
              ? { kind: problem.code, message: problem.detail, fieldTree: userForm.email }
              : toFormErrors(error, userForm);
          }
          return undefined;
        },
      },
    },
  );

  protected readonly canChangeRole = computed(
    () => this.initial()?.allowedActions.includes('CHANGE_ROLE') ?? true,
  );

  /** What changing the role means, said before saving. */
  protected readonly roleWarning = computed(() => {
    const before = this.initial();
    const { role, firstName } = this.model();
    if (!before || before.role === role) return null;
    return role === 'ADMIN'
      ? `${firstName} will be able to manage all users, orders and returns.`
      : `${firstName} will lose access to the administration, and will be notified.`;
  });
  protected readonly emailWarning = computed(() => {
    const before = this.initial();
    const { email, firstName } = this.model();
    return before && before.email !== email.trim().toLowerCase()
      ? `${firstName} will sign in with this new address.`
      : undefined;
  });

  hasUnsavedChanges(): boolean {
    return this.userForm().dirty() && !this.saved();
  }
}
