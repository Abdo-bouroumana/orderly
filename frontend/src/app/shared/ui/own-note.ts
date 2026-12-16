import { Component } from '@angular/core';
import { NgIcon } from '@ng-icons/core';

/** Four-eyes rule: shown where the buttons would be, on the admin's own orders and returns. */
@Component({
  selector: 'app-own-note',
  imports: [NgIcon],
  host: {
    class:
      'text-muted-foreground inline-flex max-w-52 items-start gap-1.5 text-left text-[13px] leading-[18px]',
  },
  template: `
    <ng-icon name="lucideLock" class="mt-0.5 shrink-0" aria-hidden="true" />
    <span><ng-content /></span>
  `,
})
export class OwnNote {}
