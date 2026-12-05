import { Component, inject, signal } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Auth } from './auth/auth';
import { BoatApi } from './boats/boat-api';

/**
 * Temporary minimal page (step 3), to test the login, the API calls with the CSRF header and the logout
 * end to end: the boat count, a button that adds a test boat, and a logout button. The real pages
 * replace it in step 4.
 */
@Component({
  imports: [RouterOutlet],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  private readonly boatApi = inject(BoatApi);
  private readonly auth = inject(Auth);

  protected readonly count = signal<number | null>(null);
  protected readonly loading = signal(true);
  /** True while a button's request runs, so that it cannot be sent twice. */
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.loadCount();
  }

  protected addTestBoat(): void {
    this.busy.set(true);
    this.error.set(null);
    this.boatApi.addTestBoat().subscribe({
      next: () => {
        this.busy.set(false);
        this.loadCount();
      },
      error: () => {
        this.busy.set(false);
        this.error.set('The test boat could not be added. Please try again.');
      },
    });
  }

  protected logout(): void {
    this.busy.set(true);
    this.error.set(null);
    // On success the browser leaves for Keycloak's logout page: the button stays disabled.
    this.auth.logout().subscribe({
      error: () => {
        this.busy.set(false);
        this.error.set('Logout failed. Please try again.');
      },
    });
  }

  private loadCount(): void {
    this.loading.set(true);
    this.boatApi.count().subscribe({
      next: (count) => {
        this.count.set(count);
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.error.set('The boats could not be loaded. Please try again later.');
      },
    });
  }
}
