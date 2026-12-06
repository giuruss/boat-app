import { DatePipe, Location } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Params, Router, RouterLink } from '@angular/router';
import { BehaviorSubject, Observable, catchError, combineLatest, map, of, startWith, switchMap } from 'rxjs';
import { Confirmation } from '../shared/confirmation';
import { Boat, BoatApi } from './boat-api';
import { boatIdFrom, readFromList } from './boat-navigation';

/** What the page shows: one state at a time. */
type DetailState =
  | { status: 'loading' }
  | { status: 'error' }
  | { status: 'not-found' }
  | { status: 'loaded'; boat: Boat };

/** A boat's details, at `/boats/:id` (decision record 0012). */
@Component({
  selector: 'app-boat-detail',
  imports: [DatePipe, RouterLink],
  templateUrl: './boat-detail.html',
  styleUrl: './boat-detail.css',
})
export class BoatDetail {
  private readonly boatApi = inject(BoatApi);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly confirmation = inject(Confirmation);

  protected readonly state = signal<DetailState>({ status: 'loading' });

  /** The list page the user came from, passed on to the form by the Edit link. */
  protected readonly fromList = readFromList(inject(Location));

  /**
   * The link back to the list leads to the page the user came from. Opened directly, it leads to
   * page 1.
   */
  protected readonly backToList: Params =
    this.fromList && this.fromList.listPage > 1 ? { page: this.fromList.listPage } : {};

  /** True while the delete request runs, so that it cannot be sent twice. */
  protected readonly deleting = signal(false);
  protected readonly deleteFailed = signal(false);

  /** Emits when the user asks to load the boat again, after an error. */
  private readonly retries = new BehaviorSubject<void>(undefined);

  constructor() {
    const ids = this.route.paramMap.pipe(map((params) => boatIdFrom(params.get('id'))));
    // As in the list: a new id in the URL, or a retry, loads the boat; switchMap drops an older answer.
    combineLatest([ids, this.retries])
      .pipe(
        switchMap(([id]) => this.load(id)),
        takeUntilDestroyed(),
      )
      .subscribe((state) => this.state.set(state));
  }

  protected retry(): void {
    this.retries.next();
  }

  /**
   * Deletes the boat after the user confirms it, since it cannot be undone (decision record 0012), then
   * goes back to the list page the user came from. A 404 means the boat is already gone: the result is
   * the same.
   */
  protected delete(boat: Boat): void {
    if (this.deleting() || !this.confirmation.ask(`Delete "${boat.name}"? This cannot be undone.`)) {
      return;
    }
    this.deleting.set(true);
    this.deleteFailed.set(false);
    this.boatApi.delete(boat.id).subscribe({
      next: () => this.backToTheList(),
      error: (error: unknown) => {
        if (error instanceof HttpErrorResponse && error.status === 404) {
          this.backToTheList();
          return;
        }
        this.deleting.set(false);
        this.deleteFailed.set(true);
      },
    });
  }

  /** The list replaces the deleted boat's page in the history: Back does not lead to it again. */
  private backToTheList(): void {
    this.router.navigate(['/boats'], { queryParams: this.backToList, replaceUrl: true });
  }

  private load(id: number | null): Observable<DetailState> {
    // An address such as /boats/abc names no boat: no need to ask the backend.
    if (id === null) {
      return of<DetailState>({ status: 'not-found' });
    }
    return this.boatApi.get(id).pipe(
      map((boat): DetailState => ({ status: 'loaded', boat })),
      catchError((error: unknown) =>
        of<DetailState>(
          error instanceof HttpErrorResponse && error.status === 404
            ? { status: 'not-found' }
            : { status: 'error' },
        ),
      ),
      startWith<DetailState>({ status: 'loading' }),
    );
  }
}
