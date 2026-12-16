import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { VisitorPage } from '../features/auth/visitor-page';

@Component({
  selector: 'app-not-found',
  imports: [HlmButton, NgIcon, RouterLink, VisitorPage],
  template: `
    <app-visitor-page>
      <span
        class="bg-muted flex size-12 items-center justify-center rounded-full border text-xl"
        aria-hidden="true"
      >
        <ng-icon name="lucideSearch" />
      </span>
      <div class="flex flex-col gap-2">
        <h1 class="text-[28px] leading-tight font-semibold tracking-tight">Page not found</h1>
        <p class="text-muted-foreground text-[15px]">This address doesn't match any page.</p>
      </div>
      <a hlmBtn size="lg" routerLink="/">
        <ng-icon name="lucideArrowLeft" aria-hidden="true" />Back to the start page
      </a>
    </app-visitor-page>
  `,
})
export class NotFound {}
