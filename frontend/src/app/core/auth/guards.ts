import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthStore } from './auth-store';

/*
 * Guards only choose which page to show. They protect nothing: anyone can change the
 * JavaScript in their browser. The backend checks every request (AUTH-08).
 */

/** Logged-in users only. Others go to the login page, then come back to the page they asked for. */
export const authGuard: CanActivateFn = (_route, state) =>
  inject(AuthStore).isLoggedIn() ||
  inject(Router).createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });

/** Admins only. Used inside authGuard, so someone is logged in. */
export const adminGuard: CanActivateFn = () => {
  const auth = inject(AuthStore);
  return auth.isAdmin() || inject(Router).parseUrl(auth.homeUrl());
};

/** The login page is useless to someone already logged in. */
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthStore);
  return !auth.isLoggedIn() || inject(Router).parseUrl(auth.homeUrl());
};
