import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';
import { Auth } from './auth/auth';

/**
 * The layout around every page: a header with the app's name, which leads to the boat list, and the
 * logout button. The router shows the current page below it.
 */
@Component({
  imports: [RouterLink, RouterOutlet],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  private readonly auth = inject(Auth);

  /** True while the logout request runs, so that it cannot be sent twice. */
  protected readonly loggingOut = signal(false);
  protected readonly logoutFailed = signal(false);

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
