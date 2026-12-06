import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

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
    /** Counted from 0. */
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

  /**
   * One page of boats, newest first. Pages are counted from 0, as in the API; the page size is the
   * backend's default (10).
   */
  list(page: number): Observable<BoatPage> {
    return this.http.get<BoatPage>('/api/boats', { params: { page } });
  }

  /** One boat. The backend answers 404 when it does not exist. */
  get(id: number): Observable<Boat> {
    return this.http.get<Boat>(`/api/boats/${id}`);
  }
}
