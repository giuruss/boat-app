import { Location } from '@angular/common';

/**
 * What the boat pages pass to each other, besides the URL: the list page the user came from. It
 * travels in the browser history's state, invisible in the URL, so that the boat's page, and the form
 * that edits it, can lead back to the same list page.
 */
export interface FromList {
  listPage: number;
}

/** The list page passed with the current page, if it came from the list. */
export function readFromList(location: Location): FromList | undefined {
  const listPage = (location.getState() as Partial<FromList> | null)?.listPage;
  return typeof listPage === 'number' && Number.isInteger(listPage) && listPage >= 1
    ? { listPage }
    : undefined;
}

/** The id in the URL, or null when it cannot be a boat's id (`abc`, `0`, `-1`, `1.5`). */
export function boatIdFrom(value: string | null): number | null {
  const id = Number(value);
  return Number.isSafeInteger(id) && id >= 1 ? id : null;
}
