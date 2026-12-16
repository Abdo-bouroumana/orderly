import { effect, inject, Service, signal } from '@angular/core';

/** One step of the breadcrumb. Without url: the current page, or a plain word. */
export interface Crumb {
  label: string;
  url?: string;
}

/** The breadcrumb of the top bar. */
@Service()
export class PageTrail {
  readonly crumbs = signal<Crumb[]>([]);
}

/** Called by each page. A function, because a title may arrive later, with the data. */
export function pageTrail(crumbs: () => Crumb[]): void {
  const trail = inject(PageTrail);
  effect(() => trail.crumbs.set(crumbs()));
}
