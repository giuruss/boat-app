import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

/**
 * Shown for any address the app does not know. nginx answers every such address with the app's
 * index.html, so the app itself must say that the page does not exist.
 */
@Component({
  selector: 'app-not-found',
  imports: [RouterLink],
  templateUrl: './not-found.html',
})
export class NotFound {}
