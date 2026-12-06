import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Observable, Subject, of, throwError } from 'rxjs';
import { App } from './app';
import { Auth } from './auth/auth';

describe('App', () => {
  let auth: { logout: ReturnType<typeof vi.fn>; currentUser: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    auth = { logout: vi.fn(), currentUser: vi.fn().mockReturnValue(of({ username: 'alice' })) };
    TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), { provide: Auth, useValue: auth }],
    });
  });

  async function render(): Promise<ComponentFixture<App>> {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    return fixture;
  }

  function element(fixture: ComponentFixture<App>): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function logoutButton(fixture: ComponentFixture<App>): HTMLButtonElement {
    return element(fixture).querySelector('header button') as HTMLButtonElement;
  }

  it("shows the app's name, leading to the boat list", async () => {
    const fixture = await render();

    const name = element(fixture).querySelector('header a') as HTMLAnchorElement;
    expect(name.textContent?.trim()).toBe('Boat App');
    expect(name.getAttribute('href')).toBe('/boats');
  });

  it("shows the logged-in user's name, also for screen readers", async () => {
    const fixture = await render();

    const username = element(fixture).querySelector('header .username') as HTMLElement;
    expect(username.textContent?.trim()).toBe('Logged in as alice');
    expect(username.getAttribute('title')).toBe('Logged in as alice');
    expect(username.querySelector('.visually-hidden')?.textContent).toBe('Logged in as ');
  });

  it('shows no name until the backend answers', async () => {
    auth.currentUser.mockReturnValue(new Subject());

    const fixture = await render();

    expect(element(fixture).querySelector('header .username')).toBeNull();
  });

  it('shows no name and no error when the name cannot be loaded', async () => {
    auth.currentUser.mockReturnValue(throwError(() => new Error('down')));

    const fixture = await render();

    expect(element(fixture).querySelector('header .username')).toBeNull();
    expect(element(fixture).querySelector('.alert')).toBeNull();
    expect(logoutButton(fixture).disabled).toBe(false);
  });

  it('logs out, and keeps the button disabled while the browser leaves', async () => {
    auth.logout.mockReturnValue(new Observable<void>());
    const fixture = await render();

    logoutButton(fixture).click();
    await fixture.whenStable();

    expect(auth.logout).toHaveBeenCalledOnce();
    expect(logoutButton(fixture).disabled).toBe(true);
  });

  it('shows an error when the logout fails, and lets the user try again', async () => {
    auth.logout.mockReturnValue(throwError(() => new Error('refused')));
    const fixture = await render();

    logoutButton(fixture).click();
    await fixture.whenStable();

    expect(element(fixture).textContent).toContain('Logout failed. Please try again.');
    expect(logoutButton(fixture).disabled).toBe(false);
  });
});
