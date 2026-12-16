import { booleanAttribute, Component, computed, effect, inject, input } from '@angular/core';
import { ValidationError } from '@angular/forms/signals';
import { NgIcon } from '@ng-icons/core';
import { BrnFieldA11yService } from '@spartan-ng/brain/field';
import { HlmField, HlmFieldLabel } from '@spartan-ng/helm/field';

/** The part of a form field that is needed to show its errors, whatever its type. */
interface FieldView {
  touched: () => boolean;
  invalid: () => boolean;
  errors: () => ValidationError[];
  value: () => unknown;
}

/**
 * A label, the control put inside, its help text and its errors:
 *   <app-form-field for="title" label="Title" [field]="orderForm.title">
 *     <input hlmInput id="title" [formField]="orderForm.title" />
 *   </app-form-field>
 * The errors appear once the user has left the field, or tried to submit.
 */
@Component({
  selector: 'app-form-field',
  imports: [HlmFieldLabel, NgIcon],
  hostDirectives: [HlmField],
  template: `
    <div class="flex items-center justify-between gap-3">
      <label hlmFieldLabel [for]="for()" class="leading-5">
        {{ label() }}
        @if (optional()) {
          <span class="text-muted-foreground font-normal">(optional)</span>
        }
      </label>
      @if (counter(); as counter) {
        <span class="text-xs font-medium" [class.text-destructive]="counter.over">
          {{ counter.text }}
        </span>
      }
      <ng-content select="[aside]" />
    </div>
    <ng-content />
    @if (hint()) {
      <p [id]="for() + '-hint'" class="text-muted-foreground text-[13px]">{{ hint() }}</p>
    }
    @if (errors().length) {
      <div [id]="for() + '-error'" role="alert" class="flex flex-col gap-1">
        @for (error of errors(); track $index) {
          <p class="text-destructive flex items-center gap-1.5 text-[13px] font-medium">
            <ng-icon name="lucideCircleAlert" class="shrink-0" aria-hidden="true" />
            {{ error.message }}
          </p>
        }
      </div>
    }
  `,
})
export class FormFieldBox {
  readonly for = input.required<string>();
  readonly label = input.required<string>();
  /** [field]="orderForm.title" */
  readonly field = input.required<() => FieldView>();
  readonly hint = input<string>();
  readonly optional = input(false, { transform: booleanAttribute });
  /** Shows "1850 / 2000" when the text gets close to this length. */
  readonly max = input<number>();

  private readonly state = computed(() => this.field()());

  protected readonly errors = computed(() =>
    this.state().touched() && this.state().invalid() ? this.state().errors() : [],
  );

  protected readonly counter = computed(() => {
    const max = this.max();
    const length = String(this.state().value() ?? '').length;
    return max && length > max * 0.8 ? { text: `${length} / ${max}`, over: length > max } : null;
  });

  constructor() {
    // Links the help text and the errors to the control, for screen readers
    const a11y = inject(BrnFieldA11yService);
    effect((onCleanup) => {
      if (!this.hint()) return;
      const id = `${this.for()}-hint`;
      a11y.registerDescription(id);
      onCleanup(() => a11y.unregisterDescription(id));
    });
    effect((onCleanup) => {
      if (!this.errors().length) return;
      const id = `${this.for()}-error`;
      a11y.registerError(id);
      onCleanup(() => a11y.unregisterError(id));
    });
  }
}
