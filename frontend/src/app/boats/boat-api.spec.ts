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

  it('reads the number of boats from a page of one boat', async () => {
    const count = firstValueFrom(boatApi.count());

    const request = http.expectOne('/api/boats?size=1');
    expect(request.request.method).toBe('GET');
    const page: BoatPage = {
      content: [{ id: 7, name: 'Sea Breeze', description: null, createdAt: '2026-12-05T10:00:00Z' }],
      page: { size: 1, number: 0, totalElements: 42, totalPages: 42 },
    };
    request.flush(page);

    expect(await count).toBe(42);
  });

  it('creates a test boat', async () => {
    const created = firstValueFrom(boatApi.addTestBoat());

    const request = http.expectOne('/api/boats');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ name: 'Test boat' });
    const boat = { id: 8, name: 'Test boat', description: null, createdAt: '2026-12-05T10:00:00Z' };
    request.flush(boat);

    expect(await created).toEqual(boat);
  });
});
