import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Auth } from './auth';
import { unauthorizedInterceptor } from './unauthorized-interceptor';

describe('unauthorizedInterceptor', () => {
  let httpClient: HttpClient;
  let http: HttpTestingController;
  let auth: { login: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    auth = { login: vi.fn() };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([unauthorizedInterceptor])),
        provideHttpClientTesting(),
        { provide: Auth, useValue: auth },
      ],
    });
    httpClient = TestBed.inject(HttpClient);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sends the browser to the login address on a 401, and ends the request quietly', () => {
    const next = vi.fn();
    const error = vi.fn();
    const complete = vi.fn();
    httpClient.get('/api/boats').subscribe({ next, error, complete });

    http.expectOne('/api/boats').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(auth.login).toHaveBeenCalledOnce();
    expect(next).not.toHaveBeenCalled();
    expect(error).not.toHaveBeenCalled();
    expect(complete).toHaveBeenCalledOnce();
  });

  it('passes any other error on to the caller', () => {
    const error = vi.fn();
    httpClient.get('/api/boats/99').subscribe({ error });

    http.expectOne('/api/boats/99').flush(null, { status: 404, statusText: 'Not Found' });

    expect(auth.login).not.toHaveBeenCalled();
    expect(error).toHaveBeenCalledOnce();
    expect(error.mock.calls[0][0].status).toBe(404);
  });
});
