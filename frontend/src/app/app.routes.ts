import { Routes } from '@angular/router';
import { BoatList } from './boats/boat-list';

/** The app's pages (decision record 0012). */
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'boats' },
  { path: 'boats', component: BoatList },
];
