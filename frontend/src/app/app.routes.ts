import { Routes } from '@angular/router';
import { BoatDetail } from './boats/boat-detail';
import { BoatForm } from './boats/boat-form';
import { BoatList } from './boats/boat-list';
import { NotFound } from './not-found/not-found';

/** The app's pages (decision record 0012). */
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'boats' },
  { path: 'boats', component: BoatList },
  // Before boats/:id, which would otherwise read "new" as a boat's id.
  { path: 'boats/new', component: BoatForm },
  { path: 'boats/:id', component: BoatDetail },
  { path: 'boats/:id/edit', component: BoatForm },
  // Any other address, for example a mistyped one. Must stay last: the router tries the routes in order.
  { path: '**', component: NotFound },
];
