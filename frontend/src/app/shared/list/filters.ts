import { Component, DestroyRef, inject, input } from '@angular/core';
import { NgIcon } from '@ng-icons/core';
import { HlmInput } from '@spartan-ng/helm/input';
import { HlmNativeSelectImports } from '@spartan-ng/helm/native-select';
import { ListQuery } from './list-query';

const FILTER = 'flex w-full flex-col gap-1.5 text-[13px]';

/** Filters while typing, after a short pause. */
@Component({
  selector: 'app-text-filter',
  imports: [HlmInput, NgIcon],
  host: { class: `${FILTER} sm:w-44` },
  template: `
    <label class="font-medium" [for]="'filter-' + name()">{{ label() }}</label>
    <div class="relative">
      @if (placeholder()) {
        <ng-icon
          name="lucideSearch"
          class="text-subtle absolute start-3 top-3 text-base"
          aria-hidden="true"
        />
      }
      <input
        hlmInput
        type="text"
        autocomplete="off"
        [class]="placeholder() ? 'h-10 ps-9' : 'h-10'"
        [id]="'filter-' + name()"
        [placeholder]="placeholder()"
        [value]="query.value(name())"
        (input)="typed($any($event.target).value)"
      />
    </div>
  `,
})
export class TextFilter {
  protected readonly query = inject(ListQuery);
  readonly label = input.required<string>();
  /** The name of the filter in the API, and in the address. */
  readonly name = input.required<string>();
  readonly placeholder = input('');
  private timer?: ReturnType<typeof setTimeout>;

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.timer));
  }

  protected typed(text: string): void {
    clearTimeout(this.timer);
    this.timer = setTimeout(() => this.query.filter(this.name(), text.trim()), 300);
  }
}

export interface Option {
  value: string;
  label: string;
}

@Component({
  selector: 'app-select-filter',
  imports: [HlmNativeSelectImports],
  host: { class: `${FILTER} sm:w-40` },
  template: `
    <label class="font-medium" [for]="'filter-' + name()">{{ label() }}</label>
    <hlm-native-select
      class="w-full"
      [selectId]="'filter-' + name()"
      (valueChange)="query.filter(name(), $event)"
    >
      <option value="" [selected]="!query.value(name())">{{ all() }}</option>
      @for (option of options(); track option.value) {
        <option [value]="option.value" [selected]="query.value(name()) === option.value">
          {{ option.label }}
        </option>
      }
    </hlm-native-select>
  `,
})
export class SelectFilter {
  protected readonly query = inject(ListQuery);
  readonly label = input.required<string>();
  readonly name = input.required<string>();
  /** The first choice, which removes the filter: "All types". */
  readonly all = input.required<string>();
  readonly options = input.required<Option[]>();
}

/** From one day to another, both included. */
@Component({
  selector: 'app-dates-filter',
  imports: [HlmInput],
  host: { class: `${FILTER} sm:w-auto` },
  template: `
    <span class="font-medium">{{ label() }}</span>
    <div class="flex items-center gap-1.5">
      @for (name of ['from', 'to']; track name) {
        <input
          hlmInput
          class="h-10 sm:w-40"
          type="date"
          [attr.aria-label]="label() + ', ' + name"
          [value]="query.value(name)"
          (change)="query.filter(name, $any($event.target).value)"
        />
        @if (name === 'from') {
          <span class="text-subtle" aria-hidden="true">–</span>
        }
      }
    </div>
  `,
})
export class DatesFilter {
  protected readonly query = inject(ListQuery);
  readonly label = input.required<string>();
}

/**
 * The address holds days (2026-10-06), the API wants instants. Midnight is midnight for the
 * user, and the API excludes "to" itself: to include that day, the limit is the next midnight.
 */
export function datesToApi(query: ListQuery): { from: string | null; to: string | null } {
  const midnight = (day: string, plusDays: number): string | null => {
    const [year, month, date] = day.split('-').map(Number);
    const instant = new Date(year, month - 1, date + plusDays);
    return Number.isNaN(instant.getTime()) ? null : instant.toISOString();
  };
  return { from: midnight(query.value('from'), 0), to: midnight(query.value('to'), 1) };
}

export interface Tab extends Option {
  count?: number;
}

/** The statuses as visible buttons: the most useful filter, in one click. */
@Component({
  selector: 'app-status-tabs',
  host: { class: 'flex flex-col gap-1.5' },
  template: `
    <span class="text-[13px] font-medium" id="status-tabs">Status</span>
    <div
      role="group"
      aria-labelledby="status-tabs"
      class="bg-accent flex w-fit max-w-full flex-wrap gap-0.5 rounded-lg p-1"
    >
      @for (tab of tabs(); track tab.value) {
        <button
          type="button"
          class="inline-flex h-8 items-center gap-1.5 rounded-[7px] px-3 text-[13px] font-medium whitespace-nowrap text-neutral-700 aria-pressed:bg-white aria-pressed:font-semibold aria-pressed:text-neutral-950 aria-pressed:shadow-[0_1px_2px_rgb(0_0_0/0.08),0_0_0_1px_#e5e5e5]"
          [attr.aria-pressed]="query.value('status') === tab.value"
          (click)="query.filter('status', tab.value)"
        >
          {{ tab.label }}
          @if (tab.count !== undefined) {
            <span
              class="min-w-5 rounded-full px-1.5 text-center text-[11px] leading-5 font-semibold"
              [class]="
                tab.label === 'Pending' && tab.count
                  ? 'bg-primary text-white'
                  : 'bg-neutral-200 text-neutral-800'
              "
              >{{ tab.count }}</span
            >
          }
        </button>
      }
    </div>
  `,
})
export class StatusTabs {
  protected readonly query = inject(ListQuery);
  readonly tabs = input.required<Tab[]>();
}

@Component({
  selector: 'app-clear-filters',
  host: { class: 'flex h-10 items-center empty:hidden' },
  template: `
    @if (query.isFiltered()) {
      <button type="button" class="text-link text-[13px]" (click)="query.clear()">
        Clear filters
      </button>
    }
  `,
})
export class ClearFilters {
  protected readonly query = inject(ListQuery);
}

export const FilterImports = [
  TextFilter,
  SelectFilter,
  DatesFilter,
  StatusTabs,
  ClearFilters,
] as const;
