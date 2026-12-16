import { Component, computed, inject, input } from '@angular/core';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { Page } from '../../core/models/page.model';
import { ListQuery } from './list-query';

/** "1–20 of 57", Previous, Next. */
@Component({
  selector: 'app-pagination',
  imports: [HlmButton, NgIcon],
  host: { class: 'flex flex-wrap items-center justify-between gap-3' },
  template: `
    <span class="text-muted-foreground text-[13px]" aria-live="polite">{{ range() }}</span>
    <nav class="flex gap-2" aria-label="Pages">
      <button
        hlmBtn
        variant="outline"
        type="button"
        class="h-9 px-3 text-[13px] font-medium"
        [disabled]="page().page === 0"
        (click)="query.goTo(page().page)"
      >
        <ng-icon name="lucideChevronLeft" aria-hidden="true" />Previous
      </button>
      <button
        hlmBtn
        variant="outline"
        type="button"
        class="h-9 px-3 text-[13px] font-medium"
        [disabled]="page().page + 1 >= page().totalPages"
        (click)="query.goTo(page().page + 2)"
      >
        Next<ng-icon name="lucideChevronRight" aria-hidden="true" />
      </button>
    </nav>
  `,
})
export class Pagination {
  protected readonly query = inject(ListQuery);
  readonly page = input.required<Page<unknown>>();
  protected readonly range = computed(() => {
    const { page, size, content, totalElements } = this.page();
    const first = page * size + 1;
    return `${first}–${first + content.length - 1} of ${totalElements}`;
  });
}
