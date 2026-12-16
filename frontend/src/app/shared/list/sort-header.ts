import { Component, computed, inject, input } from '@angular/core';
import { NgIcon } from '@ng-icons/core';
import { ListQuery } from './list-query';

/** A column title that sorts the list: <th appSort="title">Order</th> */
@Component({
  selector: 'th[appSort]',
  imports: [NgIcon],
  host: { scope: 'col', '[attr.aria-sort]': 'ariaSort()' },
  template: `
    <button
      type="button"
      class="hover:text-foreground -ms-1.5 inline-flex h-7 items-center gap-1 rounded-sm px-1.5"
      [class]="direction() ? 'text-foreground font-semibold' : ''"
      (click)="toggle()"
    >
      <ng-content />
      <ng-icon [name]="icon()" [class.text-neutral-400]="!direction()" aria-hidden="true" />
    </button>
  `,
})
export class SortHeader {
  private readonly query = inject(ListQuery);
  readonly field = input.required<string>({ alias: 'appSort' });

  /** Without a sort in the address, the API gives the newest first. */
  protected readonly direction = computed(() => {
    const [field, direction] = (this.query.value('sort') || 'createdAt,desc').split(',');
    return field === this.field() ? direction : null;
  });
  private readonly ascending = computed(() => this.direction() === 'asc');

  protected readonly ariaSort = computed(() =>
    this.direction() ? (this.ascending() ? 'ascending' : 'descending') : null,
  );
  protected readonly icon = computed(() => {
    if (!this.direction()) return 'lucideChevronsUpDown';
    return this.ascending() ? 'lucideArrowUp' : 'lucideArrowDown';
  });

  protected toggle(): void {
    this.query.filter('sort', `${this.field()},${this.ascending() ? 'desc' : 'asc'}`);
  }
}
