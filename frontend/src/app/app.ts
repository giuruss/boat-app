import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';
import { Auth } from './auth/auth';

/**
 * The layout around every page: a header with the app's name, which leads to the boat list, the
 * logged-in user's name and the logout button. The router shows the current page below it.
 */
@Component({
  imports: [RouterLink, RouterOutlet],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  private readonly auth = inject(Auth);

  /** The logged-in user's name, once the backend has answered. */
  protected readonly username = signal<string | null>(null);
  /** True while the logout request runs, so that it cannot be sent twice. */
  protected readonly loggingOut = signal(false);
  protected readonly logoutFailed = signal(false);

  constructor() {
    // The name is only a reminder of who is logged in: if it cannot be loaded, the header shows none,
    // and the page itself shows its own errors. Without a session, the 401 interceptor sends the
    // browser to the login page, as for any API call.
    this.auth.currentUser().subscribe({
      next: (user) => this.username.set(user.username),
      error: () => this.username.set(null),
    });
  }

  protected logout(): void {
    this.loggingOut.set(true);
    this.logoutFailed.set(false);
    // On success the browser leaves for Keycloak's logout page: the button stays disabled.
    this.auth.logout().subscribe({
      error: () => {
        this.loggingOut.set(false);
        this.logoutFailed.set(true);
      },
    });
  }
}
