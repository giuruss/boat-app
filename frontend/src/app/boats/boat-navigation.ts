import { Location } from '@angular/common';
import { Params } from '@angular/router';

/**
 * What the boat pages pass to each other, besides the URL: the list page the user came from, and the
 * search shown on it. It travels in the browser history's state, invisible in the URL, so that the
 * boat's page, and the form that edits it, can lead back to the same list page and search results.
 */
export interface FromList {
  listPage: number;
  /** The list's search text, empty without a search. */
  search: string;
}

/** The list page and search passed with the current page, if it came from the list. */
export function readFromList(location: Location): FromList | undefined {
  const state = location.getState() as Partial<FromList> | null;
  const listPage = state?.listPage;
  if (typeof listPage !== 'number' || !Number.isInteger(listPage) || listPage < 1) {
    return undefined;
  }
  return { listPage, search: typeof state?.search === 'string' ? state.search.trim() : '' };
}

/**
 * The query parameters of the list's address for a page and a search: no page number for the first
 * page, and no q without a search, so that the list without either is just /boats. Without anything
 * from the list, page 1 with no search.
 */
export function listQueryParams(fromList: FromList | undefined): Params {
  const params: Params = {};
  if (fromList && fromList.listPage > 1) {
    params['page'] = fromList.listPage;
  }
  if (fromList?.search) {
    params['q'] = fromList.search;
  }
  return params;
}

/** The id in the URL, or null when it cannot be a boat's id (`abc`, `0`, `-1`, `1.5`). */
export function boatIdFrom(value: string | null): number | null {
  const id = Number(value);
  return Number.isSafeInteger(id) && id >= 1 ? id : null;
}
