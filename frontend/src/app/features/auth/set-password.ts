import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { form, FormField, FormRoot } from '@angular/forms/signals';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { HlmInput } from '@spartan-ng/helm/input';
import { HlmSpinner } from '@spartan-ng/helm/spinner';
import { firstValueFrom } from 'rxjs';
import { toFormErrors } from '../../core/api/form-errors';
import { Problem, toProblem } from '../../core/api/problem';
import { FormErrors } from '../../shared/ui/form-errors';
import { FormFieldBox } from '../../shared/ui/form-field';
import { LoadProblem } from '../../shared/ui/load-problem';
import { Notice } from '../../shared/ui/notice';
import { RevealPassword } from '../../shared/ui/reveal-password';
import { LongEnough } from './long-enough';
import { newPasswordRules } from './new-password';
import { VisitorPage } from './visitor-page';

interface TokenInfo {
  type: 'INVITE' | 'RESET';
  firstName: string;
  email: string;
}

/**
 * Opened from an email: /set-password#token=... The token is after the "#" because that part
 * is never sent to a server, so it can't end up in a log. It goes to the API in the body.
 */
@Component({
  selector: 'app-set-password',
  imports: [
    FormErrors,
    FormField,
    FormFieldBox,
    FormRoot,
    HlmButton,
    HlmInput,
    HlmSpinner,
    LoadProblem,
    LongEnough,
    NgIcon,
    Notice,
    RevealPassword,
    RouterLink,
    VisitorPage,
  ],
  templateUrl: './set-password.html',
})
export class SetPassword {
  private readonly http = inject(HttpClient);
  private readonly token =
    new URLSearchParams(inject(ActivatedRoute).snapshot.fragment ?? '').get('token') ?? '';

  protected readonly step = signal<'checking' | 'form' | 'invalid' | 'saved'>('checking');
  protected readonly info = signal<TokenInfo | null>(null);
  protected readonly problem = signal<Problem | null>(null);

  private readonly model = signal({ newPassword: '', confirmation: '' });

  protected readonly passwordForm = form(
    this.model,
    (path) =>
      newPasswordRules(
        { password: path.newPassword, confirmation: path.confirmation },
        () => this.info()?.email,
      ),
    {
      submission: {
        action: async (passwordForm) => {
          const body = { token: this.token, newPassword: this.model().newPassword };
          try {
            await firstValueFrom(this.http.post('/api/auth/set-password', body));
          } catch (error) {
            if (toProblem(error).code === 'INVALID_TOKEN') {
              this.step.set('invalid'); // it expired while the page was open
              return undefined;
            }
            return toFormErrors(error, passwordForm);
          }
          this.step.set('saved');
          return undefined;
        },
      },
    },
  );

  constructor() {
    void this.checkLink();
  }

  protected async checkLink(): Promise<void> {
    this.problem.set(null);
    this.step.set('checking');
    if (!this.token) {
      this.step.set('invalid');
      return;
    }
    try {
      const check = this.http.post<TokenInfo>('/api/auth/token/check', { token: this.token });
      this.info.set(await firstValueFrom(check));
      this.step.set('form');
    } catch (error) {
      const problem = toProblem(error);
      if (problem.code === 'UNREACHABLE') this.problem.set(problem);
      else this.step.set('invalid');
    }
  }
}
