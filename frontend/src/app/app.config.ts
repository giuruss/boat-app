import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';
import { routes } from './app.routes';
import { unauthorizedInterceptor } from './auth/unauthorized-interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    // The CSRF protection is on by default: HttpClient copies the XSRF-TOKEN cookie into the
    // X-XSRF-TOKEN header of every request that changes data, sent to a relative URL.
    provideHttpClient(withInterceptors([unauthorizedInterceptor])),
  ],
};
