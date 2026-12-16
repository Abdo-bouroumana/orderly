import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { AuthStore } from './auth-store';

/**
 * Adds the access token to every API request. When the token has expired (every 15 min),
 * gets a new one and sends the request again: the user notices nothing.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  // Only our API gets the token. /api/auth/** doesn't need it, and a 401 there is final.
  if (!req.url.startsWith('/api/') || req.url.startsWith('/api/auth/')) {
    return next(req);
  }

  const auth = inject(AuthStore);
  const router = inject(Router);
  const sentToken = auth.accessToken;

  return next(withToken(req, sentToken)).pipe(
    catchError((error: unknown) => {
      if (!isUnauthorized(error)) {
        return throwError(() => error);
      }
      // Another request may have refreshed the token while this one was travelling
      const current = auth.accessToken;
      const newToken = current && current !== sentToken ? Promise.resolve(current) : auth.refresh();

      return from(newToken).pipe(
        catchError((refreshError: unknown) => {
          // 401: the session is over. Anything else (no network...) doesn't log anyone out.
          if (isUnauthorized(refreshError) && auth.isLoggedIn()) {
            auth.clear();
            void router.navigate(['/login'], { queryParams: { returnUrl: router.url } });
          }
          return throwError(() => refreshError);
        }),
        // Sent again once only: a second 401 goes to the caller
        switchMap((token) => next(withToken(req, token))),
      );
    }),
  );
};

function withToken(req: HttpRequest<unknown>, token: string | null): HttpRequest<unknown> {
  return token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;
}

function isUnauthorized(error: unknown): boolean {
  return error instanceof HttpErrorResponse && error.status === 401;
}
