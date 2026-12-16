import {
  booleanAttribute,
  Component,
  computed,
  inject,
  input,
  linkedSignal,
  signal,
} from '@angular/core';
import { form, FormField, FormRoot, maxLength, validate } from '@angular/forms/signals';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { HlmInput } from '@spartan-ng/helm/input';
import { HlmSpinner } from '@spartan-ng/helm/spinner';
import { HlmTextarea } from '@spartan-ng/helm/textarea';
import { toFormErrors } from '../../core/api/form-errors';
import { AuthStore } from '../../core/auth/auth-store';
import { OrderCreate, OrderType } from '../../core/models/order.model';
import { UserSummary } from '../../core/models/user.model';
import { FullNamePipe } from '../../shared/format';
import { ChoiceCards } from '../../shared/ui/choice-cards';
import { FormErrors } from '../../shared/ui/form-errors';
import { FormFieldBox } from '../../shared/ui/form-field';
import { Initials } from '../../shared/ui/initials';
import { Notice } from '../../shared/ui/notice';
import { UserPicker } from '../users/user-picker';

/**
 * The form of an order: a new one for me, a new one for an employee, or a change. The page
 * around it gives the words and the save function.
 */
@Component({
  selector: 'app-order-form',
  imports: [
    ChoiceCards,
    FormErrors,
    FormField,
    FormFieldBox,
    FormRoot,
    FullNamePipe,
    HlmButton,
    HlmInput,
    HlmSpinner,
    HlmTextarea,
    Initials,
    NgIcon,
    Notice,
    RouterLink,
    UserPicker,
  ],
  host: { class: 'rounded-card block max-w-[760px] border p-5 md:p-7' },
  templateUrl: './order-form.html',
})
export class OrderForm {
  private readonly auth = inject(AuthStore);

  /** The order to change. Without it, a new order. */
  readonly initial = input<OrderCreate>();
  readonly forEmployee = input(false, { transform: booleanAttribute });
  readonly employee = input<UserSummary | null>(null);
  readonly whyLabel = input('Why do you need it?');
  readonly whyRequired = input('Please explain why you need this.');
  readonly submitLabel = input.required<string>();
  readonly cancelUrl = input.required<string>();
  readonly save =
    input.required<(order: OrderCreate, employee: UserSummary | null) => Promise<unknown>>();

  protected readonly types = [
    { value: 'PRODUCT', label: 'Product', help: 'Something to deliver.' },
    { value: 'SERVICE', label: 'Service', help: 'Something to be done.' },
  ];

  private readonly saved = signal(false);
  private readonly model = linkedSignal(() => {
    const order = this.initial();
    return {
      employee: this.employee(),
      type: (order?.type ?? 'PRODUCT') as string,
      title: order?.title ?? '',
      quantity: (order ? order.quantity : 1) as number | null,
      comment: order?.comment ?? '',
    };
  });

  protected readonly orderForm = form(
    this.model,
    (path) => {
      validate(path.employee, ({ value }) =>
        this.forEmployee() && !value() ? required('The user is required.') : undefined,
      );
      validate(path.title, ({ value }) =>
        value().trim() ? undefined : required('Title is required.'),
      );
      maxLength(path.title, 150, { message: 'Title must be at most 150 characters.' });
      validate(path.quantity, ({ value, valueOf }) => {
        if (valueOf(path.type) === 'SERVICE') return undefined;
        const quantity = value();
        if (quantity === null || Number.isNaN(quantity)) {
          return required('Quantity is required for a product.');
        }
        if (!Number.isInteger(quantity)) return required('Quantity must be a whole number.');
        return quantity < 1 ? required('Quantity must be at least 1.') : undefined;
      });
      validate(path.comment, ({ value }) =>
        value().trim() ? undefined : required(this.whyRequired()),
      );
      maxLength(path.comment, 2000, { message: 'Comment must be at most 2000 characters.' });
    },
    {
      submission: {
        action: async (orderForm) => {
          const { employee, type, title, quantity, comment } = this.model();
          const order: OrderCreate = {
            type: type as OrderType,
            title: title.trim(),
            quantity: type === 'SERVICE' ? null : quantity,
            comment: comment.trim(),
          };
          this.saved.set(true); // save() goes to the next page: don't ask to stay here
          try {
            await this.save()(order, employee);
          } catch (error) {
            this.saved.set(false);
            return toFormErrors(error, orderForm);
          }
          return undefined;
        },
      },
    },
  );

  protected readonly isService = computed(() => this.model().type === 'SERVICE');
  protected readonly chosen = computed(() => this.model().employee);

  /** Nobody orders for themselves here, and the founder never has orders. */
  protected readonly canOrder = (user: UserSummary): boolean =>
    !user.founder && user.id !== this.auth.user()?.id;

  hasUnsavedChanges(): boolean {
    return this.orderForm().dirty() && !this.saved();
  }

  protected changeEmployee(): void {
    this.orderForm.employee().value.set(null);
  }
}

const required = (message: string) => ({ kind: 'invalid', message });
