import {
  booleanAttribute,
  Component,
  DestroyRef,
  inject,
  input,
  model,
  output,
  signal,
} from '@angular/core';
import { FormValueControl } from '@angular/forms/signals';
import { NgIcon } from '@ng-icons/core';
import { HlmInput } from '@spartan-ng/helm/input';
import { toProblem } from '../../core/api/problem';
import { UserSummary } from '../../core/models/user.model';
import { FullNamePipe } from '../../shared/format';
import { Initials } from '../../shared/ui/initials';
import { UsersApi } from './users-api';

/** Type a name, choose a person. Works with the arrows, Enter and Escape too. */
@Component({
  selector: 'app-user-picker',
  imports: [FullNamePipe, HlmInput, Initials, NgIcon],
  host: { class: 'relative block', '(focusout)': 'left($event)' },
  template: `
    <ng-icon
      name="lucideSearch"
      class="text-subtle absolute start-3 top-1/2 -translate-y-1/2 text-base"
      aria-hidden="true"
    />
    <input
      hlmInput
      type="text"
      role="combobox"
      autocomplete="off"
      aria-autocomplete="list"
      [class]="compact() ? 'h-10 ps-9' : 'ps-9'"
      [id]="inputId()"
      [placeholder]="placeholder()"
      [attr.aria-expanded]="open()"
      [attr.aria-controls]="inputId() + '-list'"
      [attr.aria-activedescendant]="open() && results().length ? optionId(active()) : null"
      [value]="text()"
      (input)="typed($any($event.target).value)"
      (keydown)="key($event)"
    />
    @if (open()) {
      <div
        class="shadow-float absolute inset-x-0 top-full z-20 mt-2 min-w-64 rounded-lg border bg-white p-1.5"
      >
        @if (problem(); as problem) {
          <p class="px-2.5 py-2" role="alert">{{ problem }}</p>
        } @else if (!results().length) {
          <p class="px-2.5 py-2" role="status">{{ nobody() }}</p>
        }
        <ul role="listbox" [id]="inputId() + '-list'" [attr.aria-label]="'People'">
          @for (user of results(); track user.id; let index = $index) {
            <li
              role="option"
              class="aria-selected:bg-accent flex cursor-pointer items-center gap-2.5 rounded-sm px-2.5 py-2"
              [id]="optionId(index)"
              [attr.aria-selected]="index === active()"
              (mouseenter)="active.set(index)"
              (mousedown)="$event.preventDefault()"
              (click)="choose(user)"
            >
              <app-initials [person]="user" />
              <span class="flex min-w-0 flex-col">
                <span class="truncate font-medium">{{ user | fullName }}</span>
                <span class="text-muted-foreground truncate text-[13px]">{{ user.email }}</span>
              </span>
            </li>
          }
        </ul>
      </div>
    }
  `,
})
export class UserPicker implements FormValueControl<UserSummary | null> {
  private readonly api = inject(UsersApi);

  readonly inputId = input.required<string>();
  readonly placeholder = input('Search by name');
  readonly nobody = input('Nobody has this name.');
  readonly onlyActive = input(false, { transform: booleanAttribute });
  readonly compact = input(false, { transform: booleanAttribute });
  /** People who can't be chosen, by id. */
  readonly canChoose = input<(user: UserSummary) => boolean>(() => true);

  readonly value = model<UserSummary | null>(null);
  readonly touch = output<void>();

  protected readonly text = signal('');
  protected readonly results = signal<UserSummary[]>([]);
  protected readonly problem = signal<string | null>(null);
  protected readonly open = signal(false);
  protected readonly active = signal(0);

  private timer?: ReturnType<typeof setTimeout>;

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.timer));
  }

  protected optionId(index: number): string {
    return `${this.inputId()}-option-${index}`;
  }

  protected typed(text: string): void {
    this.text.set(text);
    clearTimeout(this.timer);
    this.timer = setTimeout(() => void this.search(text), 250);
  }

  protected key(event: KeyboardEvent): void {
    const last = this.results().length - 1;
    if (event.key === 'Escape') {
      this.open.set(false);
    } else if (event.key === 'ArrowDown') {
      this.active.update((index) => Math.min(last, index + 1));
    } else if (event.key === 'ArrowUp') {
      this.active.update((index) => Math.max(0, index - 1));
    } else if (event.key === 'Enter') {
      const user = this.open() ? this.results()[this.active()] : undefined;
      if (user) this.choose(user);
    } else {
      return; // a normal key: let the browser handle it
    }
    event.preventDefault();
  }

  protected choose(user: UserSummary): void {
    this.open.set(false);
    this.text.set('');
    this.value.set(user);
  }

  protected left(event: FocusEvent): void {
    if (!(event.currentTarget as HTMLElement).contains(event.relatedTarget as Node | null)) {
      this.open.set(false);
      this.touch.emit();
    }
  }

  private async search(text: string): Promise<void> {
    if (!text.trim()) {
      this.open.set(false);
      return;
    }
    let found: UserSummary[] = [];
    let problem: string | null = null;
    try {
      found = await this.api.search(text, this.onlyActive());
    } catch (error) {
      problem = toProblem(error).detail;
    }
    if (text !== this.text()) return; // the answer to an older question
    this.results.set(found.filter(this.canChoose()));
    this.problem.set(problem);
    this.active.set(0);
    this.open.set(true);
  }
}
