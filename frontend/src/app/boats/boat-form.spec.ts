import { Location } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Subject, of, throwError } from 'rxjs';
import { Boat, BoatApi } from './boat-api';
import { BoatForm } from './boat-form';
import { FromList } from './boat-navigation';

/** Stands for the boat's page, which these tests do not need. */
@Component({ template: '' })
class BoatPageStub {}

// Each test starts on the form to add a boat; the tests of editing then open the edit address.
describe('BoatForm', () => {
  let boatApi: {
    create: ReturnType<typeof vi.fn>;
    get: ReturnType<typeof vi.fn>;
    update: ReturnType<typeof vi.fn>;
  };
  let harness: RouterTestingHarness;

  const created: Boat = {
    id: 12,
    name: 'Sea Breeze',
    description: 'A fast sloop',
    createdAt: '2026-12-05T10:00:00Z',
  };

  beforeEach(async () => {
    boatApi = { create: vi.fn(), get: vi.fn(), update: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'boats/new', component: BoatForm },
          { path: 'boats/:id', component: BoatPageStub },
          { path: 'boats/:id/edit', component: BoatForm },
        ]),
        { provide: BoatApi, useValue: boatApi },
      ],
    });
    harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/boats/new', BoatForm);
  });

  function element(): HTMLElement {
    return harness.routeNativeElement as HTMLElement;
  }

  function field(id: 'name' | 'description'): HTMLInputElement | HTMLTextAreaElement {
    return element().querySelector(`#${id}`) as HTMLInputElement | HTMLTextAreaElement;
  }

  /** The message under a field, or null. */
  function errorUnder(id: 'name' | 'description'): string | null {
    return element().querySelector(`#${id}-error`)?.textContent?.trim() ?? null;
  }

  function saveButton(): HTMLButtonElement {
    return element().querySelector('button[type="submit"]') as HTMLButtonElement;
  }

  /** Types a value, as the user does: Angular reads the field on its input event. */
  async function type(id: 'name' | 'description', value: string): Promise<void> {
    field(id).value = value;
    field(id).dispatchEvent(new Event('input'));
    await harness.fixture.whenStable();
  }

  /** Leaves the field: from then on, its message is shown. */
  async function leave(id: 'name' | 'description'): Promise<void> {
    field(id).dispatchEvent(new Event('blur'));
    await harness.fixture.whenStable();
  }

  async function save(): Promise<void> {
    saveButton().click();
    await harness.fixture.whenStable();
  }

  function badRequest(errors: { field: string; message: string }[]): HttpErrorResponse {
    return new HttpErrorResponse({
      status: 400,
      error: { title: 'Bad Request', status: 400, detail: 'Invalid request content.', errors },
    });
  }

  it('starts empty, with no messages', () => {
    expect(element().querySelector('h1')?.textContent).toBe('Add a boat');
    expect(field('name').value).toBe('');
    expect(field('description').value).toBe('');
    expect(errorUnder('name')).toBeNull();
    expect(errorUnder('description')).toBeNull();
  });

  it('shows the message under the name once the user leaves it empty', async () => {
    await leave('name');

    expect(errorUnder('name')).toBe('Name is required.');
    expect(field('name').getAttribute('aria-invalid')).toBe('true');
    expect(field('name').getAttribute('aria-describedby')).toBe('name-error');
  });

  it('refuses to save without a name, and sends nothing', async () => {
    await save();

    expect(errorUnder('name')).toBe('Name is required.');
    expect(boatApi.create).not.toHaveBeenCalled();
  });

  it('treats a name made only of spaces as missing, as the backend does', async () => {
    await type('name', '   ');
    await save();

    expect(errorUnder('name')).toBe('Name is required.');
    expect(boatApi.create).not.toHaveBeenCalled();
  });

  it('refuses a name longer than 100 characters', async () => {
    await type('name', 'x'.repeat(101));
    await save();

    expect(errorUnder('name')).toBe('Name must be at most 100 characters.');
    expect(boatApi.create).not.toHaveBeenCalled();
  });

  it('refuses a description longer than 1000 characters', async () => {
    await type('name', 'Sea Breeze');
    await type('description', 'x'.repeat(1001));
    await save();

    expect(errorUnder('description')).toBe('Description must be at most 1000 characters.');
    expect(boatApi.create).not.toHaveBeenCalled();
  });

  it('removes the message once the value is corrected', async () => {
    await save();
    expect(errorUnder('name')).toBe('Name is required.');

    await type('name', 'Sea Breeze');

    expect(errorUnder('name')).toBeNull();
  });

  it("creates the boat, then shows its page in the form's place in the history", async () => {
    const answer = new Subject<Boat>();
    boatApi.create.mockReturnValue(answer);
    await type('name', 'Sea Breeze');
    await type('description', 'A fast sloop');

    await save();

    expect(boatApi.create).toHaveBeenCalledWith({ name: 'Sea Breeze', description: 'A fast sloop' });
    expect(saveButton().textContent?.trim()).toBe('Saving…');
    expect(saveButton().disabled).toBe(true);

    const replaceState = vi.spyOn(TestBed.inject(Location), 'replaceState');
    answer.next(created);
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/boats/12');
    expect(replaceState).toHaveBeenCalled();
  });

  it("shows the backend's message under its field, and keeps the values", async () => {
    boatApi.create.mockReturnValue(
      throwError(() => badRequest([{ field: 'name', message: 'Name is required.' }])),
    );
    await type('name', 'Sea Breeze');
    await type('description', 'A fast sloop');

    await save();

    expect(errorUnder('name')).toBe('Name is required.');
    expect(field('name').value).toBe('Sea Breeze');
    expect(field('description').value).toBe('A fast sloop');
    expect(saveButton().disabled).toBe(false);
  });

  it("removes the backend's message once the user changes the field", async () => {
    boatApi.create.mockReturnValue(
      throwError(() => badRequest([{ field: 'name', message: 'Name is required.' }])),
    );
    await type('name', 'Sea Breeze');
    await save();

    await type('name', 'Blue Whale');

    expect(errorUnder('name')).toBeNull();
  });

  it('shows a 400 about a field the form does not have above the form', async () => {
    boatApi.create.mockReturnValue(
      throwError(() => badRequest([{ field: 'colour', message: 'Colour is unknown.' }])),
    );
    await type('name', 'Sea Breeze');

    await save();

    expect(element().querySelector('.alert')?.textContent).toContain(
      'The boat could not be saved. Please check the values and try again.',
    );
  });

  it('shows any other error above the form, keeps the values and lets the user try again', async () => {
    boatApi.create.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 500 })));
    await type('name', 'Sea Breeze');

    await save();

    expect(element().querySelector('.alert')?.textContent).toContain(
      'The boat could not be saved. Please try again later.',
    );
    expect(field('name').value).toBe('Sea Breeze');
    expect(saveButton().disabled).toBe(false);
    expect(saveButton().textContent?.trim()).toBe('Save');
  });

  it('cancels back to the list', () => {
    const cancel = Array.from(element().querySelectorAll('a')).find(
      (link) => link.textContent?.trim() === 'Cancel',
    );

    expect(cancel?.getAttribute('href')).toBe('/boats');
  });

  describe('editing a boat', () => {
    async function open(url: string, state?: FromList): Promise<void> {
      await TestBed.inject(Router).navigateByUrl(url, { state });
      await harness.fixture.whenStable();
    }

    function text(): string {
      return element().textContent ?? '';
    }

    it('shows a loading state, then the form filled with the boat', async () => {
      const answer = new Subject<Boat>();
      boatApi.get.mockReturnValue(answer);

      await open('/boats/12/edit');
      expect(element().querySelector('h1')?.textContent).toBe('Edit the boat');
      expect(text()).toContain('Loading…');
      expect(element().querySelector('form')).toBeNull();

      answer.next(created);
      await harness.fixture.whenStable();

      expect(boatApi.get).toHaveBeenCalledWith(12);
      expect(field('name').value).toBe('Sea Breeze');
      expect(field('description').value).toBe('A fast sloop');
    });

    it('shows an empty description when the boat has none', async () => {
      boatApi.get.mockReturnValue(of({ ...created, description: null }));

      await open('/boats/12/edit');

      expect(field('description').value).toBe('');
    });

    it('shows that the boat does not exist when the backend answers 404', async () => {
      boatApi.get.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 404 })));

      await open('/boats/12/edit');

      expect(element().querySelector('h1')?.textContent).toBe('Boat not found');
      expect(element().querySelector('form')).toBeNull();
    });

    it('shows that the boat does not exist for an invalid id, without asking the backend', async () => {
      await open('/boats/abc/edit');

      expect(boatApi.get).not.toHaveBeenCalled();
      expect(element().querySelector('h1')?.textContent).toBe('Boat not found');
    });

    it('shows an error when the boat cannot be loaded, and loads it again on request', async () => {
      boatApi.get.mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 500 })));
      await open('/boats/12/edit');

      expect(text()).toContain('The boat could not be loaded. Please try again later.');

      boatApi.get.mockReturnValueOnce(of(created));
      (element().querySelector('.alert button') as HTMLButtonElement).click();
      await harness.fixture.whenStable();

      expect(boatApi.get).toHaveBeenCalledTimes(2);
      expect(field('name').value).toBe('Sea Breeze');
    });

    it("updates the boat, then shows its page in the form's place, with the list page and search", async () => {
      boatApi.get.mockReturnValue(of(created));
      boatApi.update.mockReturnValue(of({ ...created, name: 'Blue Whale' }));
      await open('/boats/12/edit', { listPage: 3, search: 'sea' });
      await type('name', 'Blue Whale');

      const replaceState = vi.spyOn(TestBed.inject(Location), 'replaceState');
      await save();

      expect(boatApi.update).toHaveBeenCalledWith(12, {
        name: 'Blue Whale',
        description: 'A fast sloop',
      });
      expect(boatApi.create).not.toHaveBeenCalled();
      expect(TestBed.inject(Router).url).toBe('/boats/12');
      expect(replaceState).toHaveBeenCalled();
      expect(TestBed.inject(Location).getState()).toMatchObject({ listPage: 3, search: 'sea' });
    });

    it('checks the values as when adding a boat', async () => {
      boatApi.get.mockReturnValue(of(created));
      await open('/boats/12/edit');

      await type('name', '');
      await save();

      expect(errorUnder('name')).toBe('Name is required.');
      expect(boatApi.update).not.toHaveBeenCalled();
    });

    it('says when the boat was deleted meanwhile, and keeps the values', async () => {
      boatApi.get.mockReturnValue(of(created));
      boatApi.update.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 404 })));
      await open('/boats/12/edit');
      await type('name', 'Blue Whale');

      await save();

      expect(element().querySelector('.alert')?.textContent).toContain(
        'This boat no longer exists. It may have been deleted.',
      );
      expect(field('name').value).toBe('Blue Whale');
    });

    it("cancels back to the boat's page", async () => {
      boatApi.get.mockReturnValue(of(created));
      await open('/boats/12/edit');

      const cancel = Array.from(element().querySelectorAll('a')).find(
        (link) => link.textContent?.trim() === 'Cancel',
      );

      expect(cancel?.getAttribute('href')).toBe('/boats/12');
    });

    it("cancels back to the boat's page, passing on the list page and search", async () => {
      boatApi.get.mockReturnValue(of(created));
      await open('/boats/12/edit', { listPage: 3, search: 'sea' });

      const cancel = Array.from(element().querySelectorAll('a')).find(
        (link) => link.textContent?.trim() === 'Cancel',
      ) as HTMLAnchorElement;
      cancel.click();
      await harness.fixture.whenStable();

      expect(TestBed.inject(Router).url).toBe('/boats/12');
      expect(TestBed.inject(Location).getState()).toMatchObject({ listPage: 3, search: 'sea' });
    });
  });
});
