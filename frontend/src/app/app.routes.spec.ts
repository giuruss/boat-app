import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { NEVER } from 'rxjs';
import { routes } from './app.routes';
import { BoatApi } from './boats/boat-api';
import { BoatList } from './boats/boat-list';

describe('routes', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), { provide: BoatApi, useValue: { list: () => NEVER } }],
    });
  });

  it('sends the home page to the boat list', async () => {
    const harness = await RouterTestingHarness.create();

    await harness.navigateByUrl('/', BoatList);

    expect(TestBed.inject(Router).url).toBe('/boats');
  });
});
