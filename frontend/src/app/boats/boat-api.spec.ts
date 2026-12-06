import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { BoatApi, BoatPage } from './boat-api';

describe('BoatApi', () => {
  let boatApi: BoatApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    boatApi = TestBed.inject(BoatApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('reads one page of boats, with the page number counted from 0', async () => {
    const list = firstValueFrom(boatApi.list(1));

    const request = http.expectOne('/api/boats?page=1');
    expect(request.request.method).toBe('GET');
    const page: BoatPage = {
      content: [{ id: 7, name: 'Sea Breeze', description: null, createdAt: '2026-12-05T10:00:00Z' }],
      page: { size: 10, number: 1, totalElements: 11, totalPages: 2 },
    };
    request.flush(page);

    expect(await list).toEqual(page);
  });

  it('sends the search text as q, with the page number', async () => {
    const list = firstValueFrom(boatApi.list(0, 'sea breeze'));

    const request = http.expectOne((candidate) => candidate.url === '/api/boats');
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('q')).toBe('sea breeze');
    const page: BoatPage = {
      content: [],
      page: { size: 10, number: 0, totalElements: 0, totalPages: 0 },
    };
    request.flush(page);

    expect(await list).toEqual(page);
  });

  it('reads one boat', async () => {
    const read = firstValueFrom(boatApi.get(12));

    const request = http.expectOne('/api/boats/12');
    expect(request.request.method).toBe('GET');
    const boat = { id: 12, name: 'Sea Breeze', description: null, createdAt: '2026-12-05T10:00:00Z' };
    request.flush(boat);

    expect(await read).toEqual(boat);
  });

  it('creates a boat', async () => {
    const created = firstValueFrom(boatApi.create({ name: 'Sea Breeze', description: 'A fast sloop' }));

    const request = http.expectOne('/api/boats');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ name: 'Sea Breeze', description: 'A fast sloop' });
    const boat = {
      id: 12,
      name: 'Sea Breeze',
      description: 'A fast sloop',
      createdAt: '2026-12-05T10:00:00Z',
    };
    request.flush(boat);

    expect(await created).toEqual(boat);
  });

  it('updates a boat', async () => {
    const updated = firstValueFrom(boatApi.update(12, { name: 'Blue Whale', description: '' }));

    const request = http.expectOne('/api/boats/12');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({ name: 'Blue Whale', description: '' });
    const boat = { id: 12, name: 'Blue Whale', description: null, createdAt: '2026-12-05T10:00:00Z' };
    request.flush(boat);

    expect(await updated).toEqual(boat);
  });

  it('deletes a boat', async () => {
    const deleted = firstValueFrom(boatApi.delete(12), { defaultValue: 'done' });

    const request = http.expectOne('/api/boats/12');
    expect(request.request.method).toBe('DELETE');
    request.flush(null, { status: 204, statusText: 'No Content' });

    expect(await deleted).toBeNull();
  });
});
