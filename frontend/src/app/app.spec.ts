import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Observable, Subject, of, throwError } from 'rxjs';
import { App } from './app';
import { Auth } from './auth/auth';
import { BoatApi } from './boats/boat-api';

describe('App', () => {
  let boatApi: { count: ReturnType<typeof vi.fn>; addTestBoat: ReturnType<typeof vi.fn> };
  let auth: { logout: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    boatApi = { count: vi.fn(), addTestBoat: vi.fn() };
    auth = { logout: vi.fn() };
    TestBed.configureTestingModule({
      imports: [App],
      providers: [
        { provide: BoatApi, useValue: boatApi },
        { provide: Auth, useValue: auth },
      ],
    });
  });

  async function render(): Promise<ComponentFixture<App>> {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    return fixture;
  }

  function text(fixture: ComponentFixture<App>): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  function button(fixture: ComponentFixture<App>, label: string): HTMLButtonElement {
    const buttons = Array.from(
      (fixture.nativeElement as HTMLElement).querySelectorAll('button'),
    ) as HTMLButtonElement[];
    return buttons.find((candidate) => candidate.textContent?.trim() === label)!;
  }

  it('shows a loading state until the count arrives', async () => {
    const count = new Subject<number>();
    boatApi.count.mockReturnValue(count);

    const fixture = await render();
    expect(text(fixture)).toContain('Loading…');

    count.next(3);
    await fixture.whenStable();
    expect(text(fixture)).toContain('Boats in the fleet: 3');
    expect(text(fixture)).not.toContain('Loading…');
  });

  it('shows an error when the boats cannot be loaded', async () => {
    boatApi.count.mockReturnValue(throwError(() => new Error('down')));

    const fixture = await render();

    expect(text(fixture)).toContain('The boats could not be loaded. Please try again later.');
  });

  it('adds a test boat, then shows the new count', async () => {
    boatApi.count.mockReturnValueOnce(of(3)).mockReturnValueOnce(of(4));
    boatApi.addTestBoat.mockReturnValue(of({ id: 4, name: 'Test boat' }));
    const fixture = await render();

    button(fixture, 'Add a test boat').click();
    await fixture.whenStable();

    expect(boatApi.addTestBoat).toHaveBeenCalledOnce();
    expect(text(fixture)).toContain('Boats in the fleet: 4');
  });

  it('shows an error when the test boat cannot be added', async () => {
    boatApi.count.mockReturnValue(of(3));
    boatApi.addTestBoat.mockReturnValue(throwError(() => new Error('refused')));
    const fixture = await render();

    button(fixture, 'Add a test boat').click();
    await fixture.whenStable();

    expect(text(fixture)).toContain('The test boat could not be added. Please try again.');
    expect(button(fixture, 'Add a test boat').disabled).toBe(false);
  });

  it('logs out, and keeps the buttons disabled while the browser leaves', async () => {
    boatApi.count.mockReturnValue(of(3));
    auth.logout.mockReturnValue(new Observable<void>());
    const fixture = await render();

    button(fixture, 'Log out').click();
    await fixture.whenStable();

    expect(auth.logout).toHaveBeenCalledOnce();
    expect(button(fixture, 'Log out').disabled).toBe(true);
    expect(button(fixture, 'Add a test boat').disabled).toBe(true);
  });
});
