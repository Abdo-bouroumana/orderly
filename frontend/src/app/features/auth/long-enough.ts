import { Component, input } from '@angular/core';
import { NgIcon } from '@ng-icons/core';

/** Under a new password: says when the only length rule is met, while typing. */
@Component({
  selector: 'app-long-enough',
  imports: [NgIcon],
  host: { class: '-mt-3 block empty:hidden', 'aria-live': 'polite' },
  template: `
    @if (password().length >= 8) {
      <span class="flex items-center gap-1.5 text-[13px] font-medium">
        <ng-icon name="lucideCheck" aria-hidden="true" />8 characters reached
      </span>
    }
  `,
})
export class LongEnough {
  readonly password = input.required<string>();
}
