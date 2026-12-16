import { inject } from '@angular/core';
import { CanDeactivateFn } from '@angular/router';
import { AuthStore } from '../../core/auth/auth-store';
import { ActionDialogs } from './action-dialog';

/** A page with a form, which knows if something typed would be lost. */
export interface FormPage {
  hasUnsavedChanges(): boolean;
}

/** Asks before leaving a form that isn't saved. */
export const unsavedChangesGuard: CanDeactivateFn<FormPage> = (page) => {
  // Session over: staying here would be useless, nothing can be saved any more
  if (!page.hasUnsavedChanges() || !inject(AuthStore).isLoggedIn()) {
    return true;
  }
  return inject(ActionDialogs).open({
    title: 'Leave without saving?',
    text: 'Your changes will be lost.',
    confirm: { label: 'Leave', danger: true },
    keep: 'Stay on this page',
    action: async () => undefined,
  });
};
