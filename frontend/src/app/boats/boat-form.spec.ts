import { Location } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Subject, throwError } from 'rxjs';
import { Boat, BoatApi } from './boat-api';
import { BoatForm } from './boat-form';

/** Stands for the boat's page, which these tests do not need. */
@Component({ template: '' })
class BoatPageStub {}

describe('BoatForm', () => {
  let boatApi: { create: ReturnType<typeof vi.fn> };
  let harness: RouterTestingHarness;

  const created: Boat = {
    id: 12,
    name: 'Sea Breeze',
    description: 'A fast sloop',
    createdAt: '2026-12-05T10:00:00Z',
  };

  beforeEach(async () => {
    boatApi = { create: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'boats/new', component: BoatForm },
          { path: 'boats/:id', component: BoatPageStub },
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
});
