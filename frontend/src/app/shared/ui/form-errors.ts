import { Component, computed, input } from '@angular/core';
import { ValidationError } from '@angular/forms/signals';
import { Notice } from './notice';

/** The errors about the form as a whole, shown at its top: refused, server down... */
@Component({
  selector: 'app-form-errors',
  imports: [Notice],
  host: { class: 'contents' },
  template: `
    @for (error of errors(); track $index) {
      <app-notice tone="error" icon="lucideCircleAlert">{{ error.message }}</app-notice>
    }
  `,
})
export class FormErrors {
  /** [form]="orderForm()" */
  readonly form = input.required<{ errors: () => ValidationError[] }>();
  protected readonly errors = computed(() => this.form().errors());
}
