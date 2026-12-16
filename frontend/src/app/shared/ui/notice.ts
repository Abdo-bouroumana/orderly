import { Component, input } from '@angular/core';
import { NgIcon } from '@ng-icons/core';

const TONES = {
  info: 'bg-muted text-neutral-800',
  warning: 'border-neutral-950',
  strong: 'bg-primary border-primary text-white',
  error: 'border-red-200 bg-red-50 text-red-800',
};

/** A message inside a page. The [action] slot is for a button or a link at the end. */
@Component({
  selector: 'app-notice',
  imports: [NgIcon],
  host: {
    class: 'flex items-start gap-2.5 rounded-lg border px-3.5 py-3 text-sm font-medium',
    '[class]': 'tones[tone()]',
    '[attr.role]': "tone() === 'error' ? 'alert' : 'note'",
  },
  template: `
    <ng-icon [name]="icon()" class="mt-px shrink-0 text-lg" aria-hidden="true" />
    <div class="min-w-0 flex-1 wrap-break-word"><ng-content /></div>
    <ng-content select="[action]" />
  `,
})
export class Notice {
  readonly icon = input('lucideInfo');
  readonly tone = input<keyof typeof TONES>('info');
  protected readonly tones = TONES;
}
