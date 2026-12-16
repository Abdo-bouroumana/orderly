import { booleanAttribute, Component, input } from '@angular/core';
import { NgIcon } from '@ng-icons/core';

/** A small mark next to a name: "You", "Founder", "Return pending". */
@Component({
  selector: 'app-tag',
  imports: [NgIcon],
  host: {
    class:
      'inline-flex h-5 items-center gap-1 rounded-[4px] border px-1.5 align-middle text-[11px] font-medium whitespace-nowrap',
    '[class]': "strong() ? 'border-neutral-950' : 'border-input text-neutral-800'",
  },
  template: `
    @if (icon(); as name) {
      <ng-icon [name]="name" aria-hidden="true" />
    }
    <ng-content />
  `,
})
export class Tag {
  readonly icon = input<string>();
  readonly strong = input(false, { transform: booleanAttribute });
}
