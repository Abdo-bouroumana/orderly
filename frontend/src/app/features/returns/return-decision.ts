import { Component, computed, inject, input, output } from '@angular/core';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { AuthStore } from '../../core/auth/auth-store';
import { ReturnRequest } from '../../core/models/return-request.model';
import { OwnNote } from '../../shared/ui/own-note';
import { ReturnActions } from './return-actions';

/** Accept and Reject, or why this admin can't decide. */
@Component({
  selector: 'app-return-decision',
  imports: [HlmButton, NgIcon, OwnNote],
  host: { class: 'flex flex-wrap items-center gap-2' },
  template: `
    @if (request().allowedActions.includes('ACCEPT')) {
      <button hlmBtn size="sm" type="button" (click)="run(actions.accept(request()))">
        <ng-icon name="lucideCheck" aria-hidden="true" />Accept
      </button>
    }
    @if (request().allowedActions.includes('REJECT')) {
      <button
        hlmBtn
        variant="destructive-outline"
        size="sm"
        type="button"
        (click)="run(actions.reject(request()))"
      >
        <ng-icon name="lucideX" aria-hidden="true" />Reject
      </button>
    }
    @if (mineAndPending()) {
      <app-own-note>Your order: another admin must decide.</app-own-note>
    }
  `,
})
export class ReturnDecision {
  private readonly auth = inject(AuthStore);
  protected readonly actions = inject(ReturnActions);

  readonly request = input.required<ReturnRequest>();
  readonly changed = output<void>();

  protected readonly mineAndPending = computed(
    () =>
      this.request().status === 'PENDING' && this.request().order.owner.id === this.auth.user()?.id,
  );

  protected async run(action: Promise<boolean>): Promise<void> {
    if (await action) this.changed.emit();
  }
}
