import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter, withInMemoryScrolling } from '@angular/router';
import { routes } from './app.routes';
import { unauthorizedInterceptor } from './auth/unauthorized-interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // A new page starts at the top, for example after Next at the bottom of the list on a phone.
    // The browser's Back button returns to the right page, but at the top, most likely because the
    // router restores the scroll position before the boats are loaded again.
    provideRouter(routes, withInMemoryScrolling({ scrollPositionRestoration: 'enabled' })),
    // The CSRF protection is on by default: HttpClient copies the XSRF-TOKEN cookie into the
    // X-XSRF-TOKEN header of every request that changes data, sent to a relative URL.
    provideHttpClient(withInterceptors([unauthorizedInterceptor])),
  ],
};
