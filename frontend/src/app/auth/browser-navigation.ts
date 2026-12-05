import { DOCUMENT, Injectable, inject } from '@angular/core';

/**
 * Sends the browser to another address, leaving the Angular app (for the login and logout pages).
 * In its own class so that tests can replace it: a real navigation would leave the test page.
 */
@Injectable({ providedIn: 'root' })
export class BrowserNavigation {
  private readonly document = inject(DOCUMENT);

  goTo(url: string): void {
    this.document.location.assign(url);
  }
}
