import { Routes } from '@angular/router';
import { BoatList } from './boats/boat-list';
import { NotFound } from './not-found/not-found';

/** The app's pages (decision record 0012). */
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'boats' },
  { path: 'boats', component: BoatList },
  // Any other address, for example a mistyped one. Must stay last: the router tries the routes in order.
  { path: '**', component: NotFound },
];
