import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map, tap } from 'rxjs';
import { BrowserNavigation } from './browser-navigation';

/** The backend's login address: it redirects the browser to Keycloak's login page. */
export const LOGIN_URL = '/oauth2/authorization/keycloak';

/** The logged-in user, as the backend's /api/me sends it. */
export interface CurrentUser {
  username: string;
}

/**
 * Login, logout and the logged-in user. The backend holds the tokens (Backend for Frontend, decision record 0005): the app
 * only sends the browser to the right addresses.
 */
@Injectable({ providedIn: 'root' })
export class Auth {
  private readonly http = inject(HttpClient);
  private readonly navigation = inject(BrowserNavigation);

  login(): void {
    this.navigation.goTo(LOGIN_URL);
  }

  /** Who is logged in: the backend reads it from the session, the app never holds a token. */
  currentUser(): Observable<CurrentUser> {
    return this.http.get<CurrentUser>('/api/me');
  }

  /**
   * Ends the session in the backend, then sends the browser to Keycloak's logout page, which ends the
   * Keycloak session too. A request from JavaScript cannot take the browser to Keycloak by following a
   * redirection, so the backend answers with Keycloak's logout address in JSON. The request goes through
   * HttpClient, which adds the CSRF header.
   */
  logout(): Observable<void> {
    return this.http
      .post<{ logoutUrl: string }>('/logout', null)
      .pipe(
        tap((response) => this.navigation.goTo(response.logoutUrl)),
        map(() => undefined),
      );
  }
}
