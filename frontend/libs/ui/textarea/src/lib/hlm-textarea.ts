import { Directive } from '@angular/core';
import { BrnFieldControlDescribedBy } from '@spartan-ng/brain/field';
import { BrnTextarea } from '@spartan-ng/brain/textarea';
import { classes } from '@spartan-ng/helm/utils';

@Directive({
  selector: '[hlmTextarea]',
  exportAs: 'hlmTextarea',
  hostDirectives: [
    { directive: BrnTextarea, inputs: ['id', 'forceInvalid', 'aria-invalid'] },
    { directive: BrnFieldControlDescribedBy, inputs: ['aria-describedby'] },
  ],
  host: { 'data-slot': 'textarea' },
})
export class HlmTextarea {
  constructor() {
    classes(
      () =>
        'px-3 py-2.5 leading-relaxed resize-y border-input bg-background placeholder:text-subtle w-full min-w-0 rounded-md border text-base md:text-sm disabled:cursor-not-allowed disabled:bg-neutral-50 disabled:text-neutral-700 data-[matches-spartan-invalid=true]:border-destructive data-[matches-spartan-invalid=true]:ring-destructive data-[matches-spartan-invalid=true]:ring-1',
    );
  }
}
