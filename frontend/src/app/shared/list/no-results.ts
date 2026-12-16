import { Component, computed, inject, input } from '@angular/core';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { ListQuery } from './list-query';

/** An empty list: because of the filters, or because there is nothing yet. */
@Component({
  selector: 'app-no-results',
  imports: [HlmButton, NgIcon],
  host: { class: 'rounded-card flex flex-col items-center gap-4 border px-6 py-14 text-center' },
  template: `
    <span
      class="bg-muted flex size-12 items-center justify-center rounded-full border text-xl"
      aria-hidden="true"
    >
      <ng-icon [name]="narrowed() ? 'lucideSearch' : icon()" />
    </span>
    @if (narrowed()) {
      <p>No results match these filters.</p>
      <button hlmBtn variant="outline" type="button" (click)="query.clear()">Clear filters</button>
    } @else {
      <p>{{ empty() }}</p>
    }
  `,
})
export class NoResults {
  protected readonly query = inject(ListQuery);
  /** What to say when there is nothing at all. */
  readonly empty = input.required<string>();
  readonly icon = input('lucideInbox');
  /** For a page that has its own idea of "filtered". */
  readonly filtered = input<boolean>();
  protected readonly narrowed = computed(
    () => this.filtered() ?? (this.query.isFiltered() || this.query.page() > 1),
  );
}
