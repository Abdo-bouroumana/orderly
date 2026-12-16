import { computed, inject, Injectable } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';

const PAGE_SIZE = 20;

/**
 * The filters, the sort and the page of a list. They live in the address
 * (?status=PENDING&page=2), so a list can be bookmarked, and "back" finds it unchanged.
 * Not shared: each list page provides its own, with providers: [ListQuery].
 */
@Injectable()
export class ListQuery {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly params = toSignal(this.route.queryParamMap, { requireSync: true });

  /** People count pages from 1, the API from 0. */
  readonly page = computed(() => Math.max(1, Math.trunc(Number(this.value('page'))) || 1));
  readonly isFiltered = computed(() =>
    this.params().keys.some((key) => key !== 'page' && key !== 'sort'),
  );

  value(name: string): string {
    return this.params().get(name) ?? '';
  }

  /** Changes a filter (empty removes it) and goes back to the first page. */
  filter(name: string, value: string | null | undefined): void {
    // replaceUrl: otherwise "back" would undo a filter letter by letter
    this.navigate({ [name]: value || null, page: null }, true);
  }

  goTo(page: number): void {
    this.navigate({ page: page === 1 ? null : page }, false);
  }

  clear(): void {
    const filters = this.params().keys.filter((key) => key !== 'sort');
    this.navigate(Object.fromEntries(filters.map((key) => [key, null])), true);
  }

  /** What the API expects. overrides: for a filter that the page translates itself. */
  toApi(overrides: Record<string, string | null> = {}): Record<string, string> {
    const fromUrl = Object.fromEntries(this.params().keys.map((key) => [key, this.value(key)]));
    const all = { ...fromUrl, ...overrides, page: `${this.page() - 1}`, size: `${PAGE_SIZE}` };
    return Object.fromEntries(
      Object.entries(all).filter((entry): entry is [string, string] => !!entry[1]),
    );
  }

  private navigate(queryParams: Record<string, string | number | null>, replaceUrl: boolean): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams,
      queryParamsHandling: 'merge',
      replaceUrl,
    });
  }
}
