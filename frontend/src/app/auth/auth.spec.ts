import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { Auth, LOGIN_URL } from './auth';
import { BrowserNavigation } from './browser-navigation';

describe('Auth', () => {
  let auth: Auth;
  let http: HttpTestingController;
  let navigation: { goTo: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    navigation = { goTo: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: BrowserNavigation, useValue: navigation },
      ],
    });
    auth = TestBed.inject(Auth);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sends the browser to the backend login address', () => {
    auth.login();

    expect(navigation.goTo).toHaveBeenCalledWith(LOGIN_URL);
  });

  it('logs out in the backend, then sends the browser to Keycloak logout address', async () => {
    const done = firstValueFrom(auth.logout());

    const request = http.expectOne('/logout');
    expect(request.request.method).toBe('POST');
    expect(navigation.goTo).not.toHaveBeenCalled();
    request.flush({ logoutUrl: 'http://localhost:8180/realms/boat-app/protocol/openid-connect/logout?x=1' });
    await done;

    expect(navigation.goTo).toHaveBeenCalledWith(
      'http://localhost:8180/realms/boat-app/protocol/openid-connect/logout?x=1',
    );
  });
});
