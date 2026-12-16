import { Component, input } from '@angular/core';

/** One line of a details card: <dl><app-detail label="Type">Product</app-detail></dl> */
@Component({
  selector: 'app-detail',
  host: {
    class:
      'border-line grid gap-x-4 gap-y-1 border-t py-3 first:border-t-0 sm:grid-cols-[10rem_minmax(0,1fr)]',
  },
  template: `
    <dt class="text-muted-foreground">{{ label() }}</dt>
    <dd class="min-w-0 wrap-break-word"><ng-content /></dd>
  `,
})
export class Detail {
  readonly label = input.required<string>();
}
