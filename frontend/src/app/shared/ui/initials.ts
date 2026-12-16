import { Component, computed, input } from '@angular/core';

const SIZES = {
  xs: 'size-6 text-[10px]',
  sm: 'size-[30px] text-xs',
  md: 'size-10 text-sm',
  lg: 'size-14 text-lg',
};

/** The round picture of a person: their initials. */
@Component({
  selector: 'app-initials',
  host: {
    class:
      'bg-primary text-primary-foreground inline-flex shrink-0 items-center justify-center rounded-full font-semibold uppercase',
    '[class]': 'sizes[size()]',
    'aria-hidden': 'true',
  },
  template: `{{ initials() }}`,
})
export class Initials {
  readonly person = input.required<{ firstName: string; lastName: string }>();
  readonly size = input<keyof typeof SIZES>('sm');
  protected readonly sizes = SIZES;
  protected readonly initials = computed(
    () => this.person().firstName.charAt(0) + this.person().lastName.charAt(0),
  );
}
