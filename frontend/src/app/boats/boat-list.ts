import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Params, RouterLink } from '@angular/router';
import { BehaviorSubject, Observable, catchError, combineLatest, map, of, startWith, switchMap } from 'rxjs';
import { BoatApi, BoatPage } from './boat-api';

/** What the list passes to a boat's page, in the browser history: the list page the user was on. */
export interface FromList {
  listPage: number;
}

/** What the list shows: one state at a time. */
type ListState =
  | { status: 'loading' }
  | { status: 'error' }
  | { status: 'loaded'; boats: BoatPage };

/**
 * The paginated boat list, the landing page after login (decision record 0012).
 * <p>
 * The page number is in the URL (`/boats?page=2`), counted from 1 as the user sees it: going back from
 * a boat returns to the same page, and a reload keeps it. The API counts pages from 0.
 */
@Component({
  selector: 'app-boat-list',
  imports: [DatePipe, RouterLink],
  templateUrl: './boat-list.html',
  styleUrl: './boat-list.css',
})
export class BoatList {
  private readonly boatApi = inject(BoatApi);
  private readonly route = inject(ActivatedRoute);

  /** The page shown, counted from 1. */
  protected readonly page = signal(1);
  protected readonly state = signal<ListState>({ status: 'loading' });

  /** Emits when the user asks to load the same page again, after an error. */
  private readonly retries = new BehaviorSubject<void>(undefined);

  constructor() {
    const pages = this.route.queryParamMap.pipe(map((params) => pageFrom(params.get('page'))));
    // Each new page number in the URL, or each retry, loads the page. switchMap drops the answer of
    // a request still running when a newer one starts, so a slow answer never replaces a newer page.
    combineLatest([pages, this.retries])
      .pipe(
        switchMap(([page]) => {
          this.page.set(page);
          return this.load(page);
        }),
        takeUntilDestroyed(),
      )
      .subscribe((state) => this.state.set(state));
  }

  protected retry(): void {
    this.retries.next();
  }

  /** Kept in the browser history with the link to a boat, so that its page can lead back here. */
  protected fromList(): FromList {
    return { listPage: this.page() };
  }

  /** The query parameters of a page's link: none for the first page, so that its address is /boats. */
  protected linkTo(page: number): Params {
    return { page: page > 1 ? page : null };
  }

  private load(page: number): Observable<ListState> {
    return this.boatApi.list(page - 1).pipe(
      map((boats): ListState => ({ status: 'loaded', boats })),
      catchError(() => of<ListState>({ status: 'error' })),
      startWith<ListState>({ status: 'loading' }),
    );
  }
}

/** The page number in the URL, or 1 when it is missing or invalid (`abc`, `0`, `-1`, `2.5`). */
function pageFrom(value: string | null): number {
  const page = Number(value);
  return Number.isInteger(page) && page >= 1 ? page : 1;
}
