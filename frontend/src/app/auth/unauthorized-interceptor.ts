import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { EMPTY, catchError, throwError } from 'rxjs';
import { Auth } from './auth';

/**
 * Without a session, the API answers 401 instead of redirecting (decision record 0005): the app then
 * sends the browser to the login address. The browser is leaving the page, so the request ends without a
 * value or an error, and the page keeps its loading state instead of flashing an error message.
 * Every other error goes on to the caller.
 */
export const unauthorizedInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(Auth);
  return next(request).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401) {
        auth.login();
        return EMPTY;
      }
      return throwError(() => error);
    }),
  );
};
