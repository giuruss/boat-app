import { DOCUMENT, Injectable, inject } from '@angular/core';

/**
 * Asks the user to confirm an action, with the browser's own dialog (decision record 0012).
 * In its own class so that tests can replace it: a real dialog would block the test.
 */
@Injectable({ providedIn: 'root' })
export class Confirmation {
  private readonly window = inject(DOCUMENT).defaultView;

  /** True when the user clicks OK, false on Cancel. */
  ask(question: string): boolean {
    return this.window?.confirm(question) ?? false;
  }
}
