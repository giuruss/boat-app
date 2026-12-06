import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Params, Router, RouterLink } from '@angular/router';
import { BehaviorSubject, Observable, catchError, combineLatest, map, of, startWith, switchMap } from 'rxjs';
import { BoatApi, BoatPage } from './boat-api';
import { FromList } from './boat-navigation';

/** What the list shows: one state at a time. */
type ListState =
  | { status: 'loading' }
  | { status: 'error' }
  | { status: 'loaded'; boats: BoatPage };

/** The backend's limit for a search text (decision record 0013). */
const SEARCH_MAX_LENGTH = 100;

/**
 * The paginated boat list, the landing page after login (decision record 0012), with its search
 * (decision record 0013).
 * <p>
 * The page number and the search text are in the URL (`/boats?q=sea&page=2`), the page counted from 1
 * as the user sees it: going back from a boat returns to the same page, and a reload keeps both. The
 * API counts pages from 0.
 */
@Component({
  selector: 'app-boat-list',
  imports: [DatePipe, ReactiveFormsModule, RouterLink],
  templateUrl: './boat-list.html',
  styleUrl: './boat-list.css',
})
export class BoatList {
  private readonly boatApi = inject(BoatApi);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  /** The page shown, counted from 1. */
  protected readonly page = signal(1);
  /** The search text in the URL, trimmed; empty when there is no search. */
  protected readonly search = signal('');
  protected readonly state = signal<ListState>({ status: 'loading' });

  /** The search field. It searches only when the form is submitted, never while typing. */
  protected readonly searchForm = new FormGroup({
    q: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(SEARCH_MAX_LENGTH)],
    }),
  });
  /** True once the user has tried to search: the field's message is then shown. */
  protected readonly searchSubmitted = signal(false);

  /** Emits when the user asks to load the same page again, after an error. */
  private readonly retries = new BehaviorSubject<void>(undefined);

  constructor() {
    const pages = this.route.queryParamMap.pipe(
      map((params) => ({ page: pageFrom(params.get('page')), search: searchFrom(params.get('q')) })),
    );
    // Each new page number or search text in the URL, or each retry, loads the page. switchMap drops
    // the answer of a request still running when a newer one starts, so a slow answer never replaces
    // a newer page.
    combineLatest([pages, this.retries])
      .pipe(
        switchMap(([{ page, search }]) => {
          this.page.set(page);
          this.search.set(search);
          // The field shows the search of the URL, also after Back or a reload.
          this.searchForm.setValue({ q: search });
          this.searchSubmitted.set(false);
          return this.load(page, search);
        }),
        takeUntilDestroyed(),
      )
      .subscribe((state) => this.state.set(state));
  }

  protected retry(): void {
    this.retries.next();
  }

  /**
   * Searches for the text typed, from the first page: the page number is dropped from the URL. A
   * blank text removes the search. A text that is too long shows its message and sends nothing.
   */
  protected submitSearch(): void {
    this.searchSubmitted.set(true);
    if (this.searchForm.invalid) {
      return;
    }
    const search = this.searchForm.controls.q.value.trim();
    this.router.navigate(['/boats'], { queryParams: { q: search || null } });
  }

  /** The message under the search field, or null. Shown once the user has left the field or tried to search. */
  protected searchError(): string | null {
    const control = this.searchForm.controls.q;
    if (!control.errors?.['maxlength'] || !(control.touched || this.searchSubmitted())) {
      return null;
    }
    return `Search must be at most ${SEARCH_MAX_LENGTH} characters.`;
  }

  /** Kept in the browser history with the link to a boat, so that its page can lead back here. */
  protected fromList(): FromList {
    return { listPage: this.page() };
  }

  /**
   * The query parameters of a page's link, keeping the search: no page number for the first page, so
   * that its address is /boats, and no q without a search.
   */
  protected linkTo(page: number): Params {
    return { page: page > 1 ? page : null, q: this.search() || null };
  }

  private load(page: number, search: string): Observable<ListState> {
    return this.boatApi.list(page - 1, search).pipe(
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

/** The search text in the URL, trimmed, or an empty text when there is none. */
function searchFrom(value: string | null): string {
  return value?.trim() ?? '';
}
