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

/**
 * A boat as the app sends it to create or update it: the backend sets the id and the creation date.
 * An update replaces both fields (PUT).
 */
export interface BoatRequest {
  name: string;
  description: string;
}

/** One invalid field and its message, as listed in the backend's 400 answer (Problem Details). */
export interface FieldError {
  field: string;
  message: string;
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
   * backend's default (10). With a search text, only the boats whose name or description contains it
   * (decision record 0013); without one, the request has no q parameter.
   */
  list(page: number, search = ''): Observable<BoatPage> {
    const params: Record<string, string | number> = { page };
    if (search) {
      params['q'] = search;
    }
    return this.http.get<BoatPage>('/api/boats', { params });
  }

  /** One boat. The backend answers 404 when it does not exist. */
  get(id: number): Observable<Boat> {
    return this.http.get<Boat>(`/api/boats/${id}`);
  }

  /**
   * Creates a boat and returns it, with its id. The backend trims the values; on invalid values it
   * answers 400 with the list of invalid fields.
   */
  create(boat: BoatRequest): Observable<Boat> {
    return this.http.post<Boat>('/api/boats', boat);
  }

  /**
   * Replaces a boat's name and description, and returns the updated boat. The backend answers 400 on
   * invalid values, as for a creation, and 404 when the boat does not exist.
   */
  update(id: number, boat: BoatRequest): Observable<Boat> {
    return this.http.put<Boat>(`/api/boats/${id}`, boat);
  }

  /** Deletes a boat. The backend answers 204 No Content, or 404 when the boat does not exist. */
  delete(id: number): Observable<void> {
    return this.http.delete<void>(`/api/boats/${id}`);
  }
}
