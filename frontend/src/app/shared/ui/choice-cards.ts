import { Component, input, model, output } from '@angular/core';
import { FormValueControl } from '@angular/forms/signals';

export interface Choice {
  value: string;
  label: string;
  help: string;
}

/** Two visible choices: the type of an order, the role of a user. */
@Component({
  selector: 'app-choice-cards',
  template: `
    <fieldset [disabled]="disabled()">
      <legend class="mb-2 text-sm font-medium">{{ label() }}</legend>
      <div class="grid gap-3 sm:grid-cols-2">
        @for (choice of choices(); track choice.value) {
          <label
            class="has-checked:border-primary has-checked:ring-primary border-input has-focus-visible:outline-ring flex items-start gap-3 rounded-lg border px-4 py-3.5 has-checked:ring-1 has-focus-visible:outline-2 has-focus-visible:outline-offset-3 has-disabled:bg-neutral-50"
          >
            <input
              type="radio"
              class="accent-primary mt-0.5 size-4 shrink-0 outline-none"
              [name]="label()"
              [value]="choice.value"
              [checked]="value() === choice.value"
              (change)="value.set(choice.value)"
              (blur)="touch.emit()"
            />
            <span class="flex flex-col gap-0.5">
              <span class="font-semibold">{{ choice.label }}</span>
              <span class="text-muted-foreground text-[13px]">{{ choice.help }}</span>
            </span>
          </label>
        }
      </div>
    </fieldset>
  `,
})
export class ChoiceCards implements FormValueControl<string> {
  readonly label = input.required<string>();
  readonly choices = input.required<Choice[]>();
  readonly value = model('');
  readonly disabled = input(false);
  readonly touch = output<void>();
}
