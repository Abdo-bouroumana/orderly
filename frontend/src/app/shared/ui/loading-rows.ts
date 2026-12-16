import { Component } from '@angular/core';
import { HlmSkeleton } from '@spartan-ng/helm/skeleton';

/** Grey rows with the shape of a list, while it's loading. */
@Component({
  selector: 'app-loading-rows',
  imports: [HlmSkeleton],
  host: { class: 'rounded-card block border', role: 'status', 'aria-label': 'Loading' },
  template: `
    @for (row of [1, 2, 3, 4, 5, 6]; track row) {
      <div class="border-line flex items-center gap-6 border-b px-4 py-4 last:border-b-0">
        <hlm-skeleton class="h-4 w-2/5" />
        <hlm-skeleton class="h-4 w-1/5" />
        <hlm-skeleton class="ms-auto h-4 w-1/6" />
      </div>
    }
  `,
})
export class LoadingRows {}
