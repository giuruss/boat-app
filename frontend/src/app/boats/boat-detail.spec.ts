import { Location } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Subject, of, throwError } from 'rxjs';
import { Confirmation } from '../shared/confirmation';
import { Boat, BoatApi } from './boat-api';
import { BoatDetail } from './boat-detail';

/** Stands for the edit form, which these tests do not need. */
@Component({ template: '' })
class EditFormStub {}

/** Stands for the list, where the app goes after deleting. */
@Component({ template: '' })
class BoatListStub {}

describe('BoatDetail', () => {
  let boatApi: { get: ReturnType<typeof vi.fn>; delete: ReturnType<typeof vi.fn> };
  let confirmation: { ask: ReturnType<typeof vi.fn> };
  let harness: RouterTestingHarness;

  const seaBreeze: Boat = {
    id: 12,
    name: 'Sea Breeze',
    description: 'A fast sloop',
    createdAt: '2026-12-05T10:00:00Z',
  };

  beforeEach(async () => {
    boatApi = { get: vi.fn(), delete: vi.fn() };
    confirmation = { ask: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'boats', component: BoatListStub },
          { path: 'boats/:id', component: BoatDetail },
          { path: 'boats/:id/edit', component: EditFormStub },
        ]),
        { provide: BoatApi, useValue: boatApi },
        { provide: Confirmation, useValue: confirmation },
      ],
    });
    harness = await RouterTestingHarness.create();
  });

  async function open(url: string): Promise<void> {
    await harness.navigateByUrl(url, BoatDetail);
    await harness.fixture.whenStable();
  }

  function element(): HTMLElement {
    return harness.routeNativeElement as HTMLElement;
  }

  function text(): string {
    return element().textContent ?? '';
  }

  function backLink(): HTMLAnchorElement {
    return element().querySelector('a.back') as HTMLAnchorElement;
  }

  it('shows a loading state, then the boat', async () => {
    const answer = new Subject<Boat>();
    boatApi.get.mockReturnValue(answer);

    await open('/boats/12');
    expect(text()).toContain('Loading…');

    answer.next(seaBreeze);
    await harness.fixture.whenStable();

    expect(boatApi.get).toHaveBeenCalledWith(12);
    expect(text()).not.toContain('Loading…');
    expect(element().querySelector('h1')?.textContent).toBe('Sea Breeze');
    expect(text()).toContain('A fast sloop');
    expect(text()).toContain('Added');
  });

  it('says when the boat has no description', async () => {
    boatApi.get.mockReturnValue(of({ ...seaBreeze, description: null }));

    await open('/boats/12');

    expect(text()).toContain('No description.');
  });

  it('shows that the boat does not exist when the backend answers 404', async () => {
    boatApi.get.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 404 })));

    await open('/boats/12');

    expect(element().querySelector('h1')?.textContent).toBe('Boat not found');
    expect(text()).toContain('This boat does not exist. It may have been deleted.');
    expect(element().querySelector('button')).toBeNull();
  });

  it.each(['abc', '0', '-1', '1.5', '99999999999999999999'])(
    'shows that the boat does not exist for the id %s, without asking the backend',
    async (id) => {
      await open(`/boats/${id}`);

      expect(boatApi.get).not.toHaveBeenCalled();
      expect(element().querySelector('h1')?.textContent).toBe('Boat not found');
    },
  );

  it('shows an error when the boat cannot be loaded, and loads it again on request', async () => {
    boatApi.get.mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 500 })));
    await open('/boats/12');

    expect(text()).toContain('The boat could not be loaded. Please try again later.');

    boatApi.get.mockReturnValueOnce(of(seaBreeze));
    (element().querySelector('.alert button') as HTMLButtonElement).click();
    await harness.fixture.whenStable();

    expect(boatApi.get).toHaveBeenCalledTimes(2);
    expect(element().querySelector('h1')?.textContent).toBe('Sea Breeze');
    expect(text()).not.toContain('could not be loaded');
  });

  it('leads back to the first page of the list when opened directly', async () => {
    boatApi.get.mockReturnValue(of(seaBreeze));

    await open('/boats/12');

    expect(backLink().getAttribute('href')).toBe('/boats');
  });

  it('leads back to the page of the list the user came from', async () => {
    boatApi.get.mockReturnValue(of(seaBreeze));

    // As the list's link sends it: its page number, in the browser history's state.
    await TestBed.inject(Router).navigateByUrl('/boats/12', { state: { listPage: 3 } });
    await harness.fixture.whenStable();

    expect(backLink().getAttribute('href')).toBe('/boats?page=3');
  });

  it.each([
    [{ listPage: 3, search: 'sea breeze' }, '/boats?page=3&q=sea%20breeze'],
    [{ listPage: 1, search: 'sea' }, '/boats?q=sea'],
    [{ listPage: 1, search: '' }, '/boats'],
  ])('leads back to the search results the user came from: %o', async (state, href) => {
    boatApi.get.mockReturnValue(of(seaBreeze));

    await TestBed.inject(Router).navigateByUrl('/boats/12', { state });
    await harness.fixture.whenStable();

    expect(backLink().getAttribute('href')).toBe(href);
  });

  it('leads to the edit form, passing on the list page and search the user came from', async () => {
    boatApi.get.mockReturnValue(of(seaBreeze));
    await TestBed.inject(Router).navigateByUrl('/boats/12', { state: { listPage: 3, search: 'sea' } });
    await harness.fixture.whenStable();

    const edit = Array.from(element().querySelectorAll('a')).find(
      (link) => link.textContent?.trim() === 'Edit',
    ) as HTMLAnchorElement;
    expect(edit.getAttribute('href')).toBe('/boats/12/edit');

    edit.click();
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/boats/12/edit');
    expect(TestBed.inject(Location).getState()).toMatchObject({ listPage: 3, search: 'sea' });
  });

  it('offers no Edit link when the boat does not exist', async () => {
    boatApi.get.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 404 })));

    await open('/boats/12');

    expect(text()).not.toContain('Edit');
    expect(text()).not.toContain('Delete');
  });

  describe('deleting', () => {
    function deleteButton(): HTMLButtonElement {
      return element().querySelector('button.delete') as HTMLButtonElement;
    }

    async function clickDelete(): Promise<void> {
      deleteButton().click();
      await harness.fixture.whenStable();
    }

    it('asks for confirmation, and deletes nothing when the user cancels', async () => {
      boatApi.get.mockReturnValue(of(seaBreeze));
      confirmation.ask.mockReturnValue(false);
      await open('/boats/12');

      await clickDelete();

      expect(confirmation.ask).toHaveBeenCalledWith('Delete "Sea Breeze"? This cannot be undone.');
      expect(boatApi.delete).not.toHaveBeenCalled();
      expect(TestBed.inject(Router).url).toBe('/boats/12');
    });

    it('deletes the boat once confirmed, then shows the list page and search the user came from', async () => {
      boatApi.get.mockReturnValue(of(seaBreeze));
      confirmation.ask.mockReturnValue(true);
      const answer = new Subject<void>();
      boatApi.delete.mockReturnValue(answer);
      await TestBed.inject(Router).navigateByUrl('/boats/12', { state: { listPage: 3, search: 'sea' } });
      await harness.fixture.whenStable();

      await clickDelete();

      expect(boatApi.delete).toHaveBeenCalledWith(12);
      expect(deleteButton().textContent?.trim()).toBe('Deleting…');
      expect(deleteButton().disabled).toBe(true);

      const replaceState = vi.spyOn(TestBed.inject(Location), 'replaceState');
      answer.next();
      answer.complete();
      await harness.fixture.whenStable();

      expect(TestBed.inject(Router).url).toBe('/boats?page=3&q=sea');
      expect(replaceState).toHaveBeenCalled();
    });

    it('shows the list when the boat was already deleted (404)', async () => {
      boatApi.get.mockReturnValue(of(seaBreeze));
      confirmation.ask.mockReturnValue(true);
      boatApi.delete.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 404 })));
      await open('/boats/12');

      await clickDelete();

      expect(TestBed.inject(Router).url).toBe('/boats');
    });

    it('shows an error when the boat cannot be deleted, and lets the user try again', async () => {
      boatApi.get.mockReturnValue(of(seaBreeze));
      confirmation.ask.mockReturnValue(true);
      boatApi.delete.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 500 })));
      await open('/boats/12');

      await clickDelete();

      expect(text()).toContain('The boat could not be deleted. Please try again later.');
      expect(TestBed.inject(Router).url).toBe('/boats/12');
      expect(deleteButton().disabled).toBe(false);
      expect(deleteButton().textContent?.trim()).toBe('Delete');
    });
  });
});
