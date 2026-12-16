import { Component, input, output } from '@angular/core';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { Problem } from '../../core/api/problem';

/** Shown instead of the content when it couldn't be loaded. */
@Component({
  selector: 'app-load-problem',
  imports: [NgIcon, HlmButton],
  host: {
    class: 'rounded-card flex flex-col items-center gap-4 border px-6 py-14 text-center',
    role: 'alert',
  },
  template: `
    <span class="bg-muted flex size-12 items-center justify-center rounded-full border text-xl">
      <ng-icon name="lucideCircleAlert" aria-hidden="true" />
    </span>
    <p>{{ problem().detail }}</p>
    <button hlmBtn variant="outline" type="button" (click)="retry.emit()">Try again</button>
  `,
})
export class LoadProblem {
  readonly problem = input.required<Problem>();
  readonly retry = output<void>();
}
