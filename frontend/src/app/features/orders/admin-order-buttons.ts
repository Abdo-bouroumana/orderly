import { Component, computed, inject, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { HlmDropdownMenuImports } from '@spartan-ng/helm/dropdown-menu';
import { AuthStore } from '../../core/auth/auth-store';
import { OrderSummary } from '../../core/models/order.model';
import { OwnNote } from '../../shared/ui/own-note';
import { OrderActions } from './order-actions';

/** The actions on a row: the main one is a button, the others are in the menu. */
@Component({
  selector: 'app-admin-order-buttons',
  imports: [HlmButton, HlmDropdownMenuImports, NgIcon, OwnNote, RouterLink],
  host: { class: 'flex items-center justify-end gap-1.5 max-md:w-full' },
  template: `
    @let can = order().allowedActions;
    @if (can.includes('CONFIRM')) {
      <button
        hlmBtn
        size="sm"
        type="button"
        [attr.aria-label]="'Confirm ' + order().title"
        (click)="run(actions.confirm(order()))"
      >
        <ng-icon name="lucideCheck" aria-hidden="true" />Confirm
      </button>
    }
    @if (can.includes('DELIVER')) {
      <button
        hlmBtn
        variant="outline"
        size="sm"
        type="button"
        [attr.aria-label]="'Mark as delivered: ' + order().title"
        (click)="run(actions.deliver(order()))"
      >
        <ng-icon name="lucidePackageCheck" aria-hidden="true" />Mark as delivered
      </button>
    }
    @if (menu() && (can.includes('EDIT') || can.includes('CANCEL'))) {
      <button
        hlmBtn
        variant="ghost"
        size="icon-sm"
        type="button"
        align="end"
        [hlmDropdownMenuTrigger]="more"
        [attr.aria-label]="'More actions for ' + order().title"
      >
        <ng-icon name="lucideEllipsis" aria-hidden="true" />
      </button>
      <ng-template #more>
        <hlm-dropdown-menu>
          @if (can.includes('EDIT')) {
            <a hlmDropdownMenuItem [routerLink]="['/admin/orders', order().id, 'edit']">
              <ng-icon name="lucidePencil" aria-hidden="true" />Edit
            </a>
          }
          @if (can.includes('CANCEL')) {
            <button
              hlmDropdownMenuItem
              variant="destructive"
              type="button"
              (triggered)="run(actions.cancelForOwner(order()))"
            >
              <ng-icon name="lucideX" aria-hidden="true" />Cancel order
            </button>
          }
        </hlm-dropdown-menu>
      </ng-template>
    }
    @if (mineAndOpen()) {
      <app-own-note>Your order: another admin must handle it.</app-own-note>
    }
  `,
})
export class AdminOrderButtons {
  private readonly auth = inject(AuthStore);
  protected readonly actions = inject(OrderActions);

  readonly order = input.required<OrderSummary>();
  /** false on the dashboard: only the main action. */
  readonly menu = input(true);
  readonly changed = output<void>();

  protected readonly mineAndOpen = computed(
    () =>
      this.order().owner.id === this.auth.user()?.id &&
      ['PENDING', 'CONFIRMED'].includes(this.order().status),
  );

  protected async run(action: Promise<boolean>): Promise<void> {
    if (await action) this.changed.emit();
  }
}
