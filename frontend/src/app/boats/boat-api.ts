import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

/** A boat, as the backend sends it (decision record 0007). */
export interface Boat {
  id: number;
  name: string;
  description: string | null;
  /** The creation instant, in UTC (ISO 8601). */
  createdAt: string;
}

/** A page of boats, in Spring Data's page format. */
export interface BoatPage {
  content: Boat[];
  page: {
    size: number;
    number: number;
    totalElements: number;
    totalPages: number;
  };
}

/**
 * Calls the backend's boat API. The URLs are relative: the app and the API share one origin, so the
 * browser sends the session cookie, and Angular adds the CSRF header to the requests that change data.
 */
@Injectable({ providedIn: 'root' })
export class BoatApi {
  private readonly http = inject(HttpClient);

  /** The number of boats in the fleet: a page of one boat is enough to read the total. */
  count(): Observable<number> {
    return this.http
      .get<BoatPage>('/api/boats', { params: { size: 1 } })
      .pipe(map((page) => page.page.totalElements));
  }

  /** Temporary, for the minimal page: creates a boat, to check that requests that change data work. */
  addTestBoat(): Observable<Boat> {
    return this.http.post<Boat>('/api/boats', { name: 'Test boat' });
  }
}
