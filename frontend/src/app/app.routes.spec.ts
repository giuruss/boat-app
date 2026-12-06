import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { NEVER } from 'rxjs';
import { routes } from './app.routes';
import { BoatApi } from './boats/boat-api';
import { BoatDetail } from './boats/boat-detail';
import { BoatForm } from './boats/boat-form';
import { BoatList } from './boats/boat-list';
import { NotFound } from './not-found/not-found';

describe('routes', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes),
        { provide: BoatApi, useValue: { list: () => NEVER, get: () => NEVER } },
      ],
    });
  });

  it('sends the home page to the boat list', async () => {
    const harness = await RouterTestingHarness.create();

    await harness.navigateByUrl('/', BoatList);

    expect(TestBed.inject(Router).url).toBe('/boats');
  });

  it("shows a boat's page at /boats/:id", async () => {
    const harness = await RouterTestingHarness.create();

    expect(await harness.navigateByUrl('/boats/12', BoatDetail)).toBeInstanceOf(BoatDetail);
  });

  it('shows the form to add a boat at /boats/new, not a boat whose id would be "new"', async () => {
    const harness = await RouterTestingHarness.create();

    expect(await harness.navigateByUrl('/boats/new', BoatForm)).toBeInstanceOf(BoatForm);
  });

  it('shows the form to edit a boat at /boats/:id/edit', async () => {
    const harness = await RouterTestingHarness.create();

    expect(await harness.navigateByUrl('/boats/12/edit', BoatForm)).toBeInstanceOf(BoatForm);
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
