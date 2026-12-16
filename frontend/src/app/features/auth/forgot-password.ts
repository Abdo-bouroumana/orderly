import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { email, form, FormField, FormRoot, required } from '@angular/forms/signals';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { HlmInput } from '@spartan-ng/helm/input';
import { HlmSpinner } from '@spartan-ng/helm/spinner';
import { firstValueFrom } from 'rxjs';
import { toFormErrors } from '../../core/api/form-errors';
import { FormErrors } from '../../shared/ui/form-errors';
import { FormFieldBox } from '../../shared/ui/form-field';
import { Notice } from '../../shared/ui/notice';
import { VisitorPage } from './visitor-page';

/**
 * Always ends with the same message, whether the account exists or not: this page must not
 * help anyone find out which emails are registered (AUTH-05).
 */
@Component({
  selector: 'app-forgot-password',
  imports: [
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
    VisitorPage,
  ],
  template: `
    <app-visitor-page>
      @if (sent()) {
        <span
          class="bg-muted flex size-12 items-center justify-center rounded-full border text-xl"
          aria-hidden="true"
        >
          <ng-icon name="lucideMailCheck" />
        </span>
        <div class="flex flex-col gap-2" role="status">
          <h1 class="text-[28px] leading-tight font-semibold tracking-tight">Check your email</h1>
          <p class="text-muted-foreground text-[15px] leading-relaxed">
            If an account exists for this email, you'll receive a link. It works once, for 1 hour.
          </p>
        </div>
        <app-notice>
          Nothing after a few minutes? Check your spam folder, or ask an administrator.
        </app-notice>
        <a hlmBtn size="lg" routerLink="/login">
          <ng-icon name="lucideArrowLeft" aria-hidden="true" />Back to sign in
        </a>
        <button type="button" class="text-link self-center" (click)="sent.set(false)">
          Use another email
        </button>
      } @else {
        <div class="flex flex-col gap-2">
          <h1 class="text-[28px] leading-tight font-semibold tracking-tight">
            Forgot your password?
          </h1>
          <p class="text-muted-foreground text-[15px] leading-relaxed">
            Enter your email and we'll send you a link to choose a new one.
          </p>
        </div>
        <form [formRoot]="emailForm" class="flex flex-col gap-5">
          <app-form-errors [form]="emailForm()" />
          <app-form-field for="email" label="Email" [field]="emailForm.email">
            <input
              hlmInput
              id="email"
              type="email"
              autocomplete="username"
              placeholder="name@company.com"
              [formField]="emailForm.email"
            />
          </app-form-field>
          <button hlmBtn size="lg" type="submit" [disabled]="emailForm().submitting()">
            @if (emailForm().submitting()) {
              <hlm-spinner aria-hidden="true" />
            }
            Send the link
          </button>
        </form>
        <p class="flex items-center gap-2">
          <ng-icon name="lucideArrowLeft" aria-hidden="true" />
          <a routerLink="/login" class="text-link">Back to sign in</a>
        </p>
      }
    </app-visitor-page>
  `,
})
export class ForgotPassword {
  private readonly http = inject(HttpClient);
  private readonly model = signal({ email: '' });
  protected readonly sent = signal(false);

  protected readonly emailForm = form(
    this.model,
    (path) => {
      required(path.email, { message: 'Email is required.' });
      email(path.email, { message: 'Email is not valid.' });
    },
    {
      submission: {
        action: async (emailForm) => {
          try {
            await firstValueFrom(this.http.post('/api/auth/forgot-password', this.model()));
          } catch (error) {
            return toFormErrors(error, emailForm);
          }
          this.sent.set(true);
          return undefined;
        },
      },
    },
  );
}
