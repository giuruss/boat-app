import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { NEVER } from 'rxjs';
import { routes } from './app.routes';
import { BoatApi } from './boats/boat-api';
import { BoatList } from './boats/boat-list';
import { NotFound } from './not-found/not-found';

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

  it.each(['/unknown', '/boats/12/unknown/page'])(
    'shows the page not found view for %s, with a link to the boat list',
    async (url) => {
      const harness = await RouterTestingHarness.create();

      await harness.navigateByUrl(url, NotFound);

      const page = harness.routeNativeElement as HTMLElement;
      expect(page.querySelector('h1')?.textContent).toBe('Page not found');
      expect(page.querySelector('a')?.getAttribute('href')).toBe('/boats');
      expect(TestBed.inject(Router).url).toBe(url);
    },
  );
});
