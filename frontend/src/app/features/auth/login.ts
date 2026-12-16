import { Component, inject, input, signal } from '@angular/core';
import { email, form, FormField, FormRoot, readonly, required } from '@angular/forms/signals';
import { Router, RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { HlmInput } from '@spartan-ng/helm/input';
import { HlmSpinner } from '@spartan-ng/helm/spinner';
import { toFormErrors } from '../../core/api/form-errors';
import { AuthStore } from '../../core/auth/auth-store';
import { FormErrors } from '../../shared/ui/form-errors';
import { FormFieldBox } from '../../shared/ui/form-field';
import { RevealPassword } from '../../shared/ui/reveal-password';
import { VisitorPage } from './visitor-page';

@Component({
  selector: 'app-login',
  imports: [
    FormErrors,
    FormField,
    FormFieldBox,
    FormRoot,
    HlmButton,
    HlmInput,
    HlmSpinner,
    NgIcon,
    RevealPassword,
    RouterLink,
    VisitorPage,
  ],
  templateUrl: './login.html',
})
export class Login {
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);

  /** ?returnUrl=... in the address: the page asked for before logging in. */
  readonly returnUrl = input<string>();

  private readonly credentials = signal({ email: '', password: '' });

  protected readonly loginForm = form(
    this.credentials,
    (path) => {
      required(path.email, { message: 'Email is required.' });
      email(path.email, { message: 'Email is not valid.' });
      required(path.password, { message: 'Password is required.' });
      readonly(path, { when: ({ state }) => state.submitting() });
    },
    {
      submission: {
        // Called only when the fields are valid
        action: async (loginForm) => {
          try {
            await this.auth.login(this.credentials());
          } catch (error) {
            return toFormErrors(error, loginForm);
          }
          await this.router.navigateByUrl(this.returnUrl() ?? this.auth.homeUrl());
          return undefined;
        },
      },
    },
  );
}
