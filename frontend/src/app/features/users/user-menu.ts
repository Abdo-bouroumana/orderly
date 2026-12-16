import { Component, computed, inject, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { NgIcon } from '@ng-icons/core';
import { HlmButton } from '@spartan-ng/helm/button';
import { HlmDropdownMenuImports } from '@spartan-ng/helm/dropdown-menu';
import { UserSummary } from '../../core/models/user.model';
import { UserActions } from './user-actions';

/** The "..." menu of an account: only what the API allows. Empty menu = no button. */
@Component({
  selector: 'app-user-menu',
  imports: [HlmButton, HlmDropdownMenuImports, NgIcon, RouterLink],
  host: { class: 'contents' },
  template: `
    @let can = user().allowedActions;
    @if (hasActions()) {
      <button
        hlmBtn
        variant="ghost"
        type="button"
        align="end"
        [size]="withEdit() ? 'icon-sm' : 'icon'"
        [hlmDropdownMenuTrigger]="more"
        [attr.aria-label]="'More actions for ' + user().firstName + ' ' + user().lastName"
      >
        <ng-icon name="lucideEllipsis" aria-hidden="true" />
      </button>
      <ng-template #more>
        <hlm-dropdown-menu>
          @if (withEdit() && can.includes('EDIT')) {
            <a hlmDropdownMenuItem [routerLink]="['/admin/users', user().id, 'edit']">
              <ng-icon name="lucidePencil" aria-hidden="true" />Edit
            </a>
          }
          @if (can.includes('RESEND_INVITATION')) {
            <button
              hlmDropdownMenuItem
              type="button"
              (triggered)="run(actions.resendInvitation(user()))"
            >
              <ng-icon name="lucideSend" aria-hidden="true" />Resend invitation
            </button>
          }
          @if (can.includes('SEND_PASSWORD_RESET')) {
            <button
              hlmDropdownMenuItem
              type="button"
              (triggered)="run(actions.sendPasswordReset(user()))"
            >
              <ng-icon name="lucideKeyRound" aria-hidden="true" />Send password reset
            </button>
          }
          @if (can.includes('REACTIVATE')) {
            <button hlmDropdownMenuItem type="button" (triggered)="run(actions.reactivate(user()))">
              <ng-icon name="lucideUserCheck" aria-hidden="true" />Reactivate
            </button>
          }
          @if (can.includes('DELETE')) {
            <hlm-dropdown-menu-separator />
          }
          @if (can.includes('DEACTIVATE')) {
            <button
              hlmDropdownMenuItem
              variant="destructive"
              type="button"
              (triggered)="run(actions.deactivate(user()))"
            >
              <ng-icon name="lucideUserX" aria-hidden="true" />Deactivate
            </button>
          }
          @if (can.includes('DELETE')) {
            <button
              hlmDropdownMenuItem
              variant="destructive"
              type="button"
              (triggered)="run(actions.delete(user()))"
            >
              <ng-icon name="lucideTrash2" aria-hidden="true" />Delete
            </button>
          }
        </hlm-dropdown-menu>
      </ng-template>
    }
  `,
})
export class UserMenu {
  protected readonly actions = inject(UserActions);
  readonly user = input.required<UserSummary>();
  /** false where "Edit" is already a button next to the menu. */
  readonly withEdit = input(true);
  readonly changed = output<void>();

  protected readonly hasActions = computed(() =>
    this.user().allowedActions.some(
      (action) =>
        action !== 'RESTORE' && action !== 'CHANGE_ROLE' && (action !== 'EDIT' || this.withEdit()),
    ),
  );

  protected async run(action: Promise<boolean>): Promise<void> {
    if (await action) this.changed.emit();
  }
}
