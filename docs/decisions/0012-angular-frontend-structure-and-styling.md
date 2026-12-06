# 0012. Angular frontend: structure, forms and styling

- Status: Accepted
- Date: 2026-12-06

## Context

The Angular app ([0003](0003-angular.md)) must let authenticated users list boats page by page, open a boat's details, and create, update and delete boats. It must be responsive (usable on a phone), validate forms with friendly messages, and show explicit loading and error states. The API is described in [0007](0007-boat-api-contract.md): pages numbered from 0, PUT replacing the whole boat, and validation errors in Problem Details with an `errors` list giving each invalid field and its message.

## Decision

### Routes

| Route | Screen |
| --- | --- |
| `/` | Redirects to `/boats` |
| `/boats?page=2` | Paginated boat list, the landing page after login |
| `/boats/new` | Create form |
| `/boats/:id` | Boat details, with Edit and Delete |
| `/boats/:id/edit` | Edit form |
| any other path | "Page not found" view, with a link to the list |

The page number is in the URL, counted from 1 as the user sees it, and converted to the API's numbering from 0. Going back from a boat's details returns to the same page, a reload keeps it, and the user can jump to any page. An invalid value, such as `abc` or `0`, means the first page. An identifier that is not a number shows the "not found" state of the details view without calling the API.

### One form for create and edit, with typed Reactive Forms

Create and edit share one form component. Both have the same two fields and the same rules, since PUT replaces the whole boat with the same request as POST. Only the title, the loading of the boat in edit mode, the request (POST or PUT) and the save button label differ. Two components would duplicate the validators, the messages and the display of the backend's errors.

The form uses Angular's typed Reactive Forms: the rules live in TypeScript, so they can be unit tested without the HTML.

### Validation in the browser and in the backend

The browser checks the same rules as the backend, with the same English messages, for example "Name is required." and "Name must be at most 100 characters.". A blank name is refused too, as in the backend. Messages appear under their field once it has been touched, or when the user tries to submit.

The backend stays the reference: when it answers 400, each message of its `errors` list is shown under its field; any other error is shown above the form. The values typed are kept.

### Confirmation before deleting

Deleting a boat, from its details view, first asks for confirmation with the browser's own `confirm()` dialog, wrapped in a small injectable service so that tests can replace it. Deleting cannot be undone, and the cost is a few lines. This optional feature is built ahead of the others for that reason.

### Plain CSS, no UI library

The styles are plain CSS: global styles with a few CSS variables, plus each component's own styles. The layout is one column, centred and of limited width on a desktop, full width on a phone.

## Alternatives considered

- **A separate component for create and for edit.** Not chosen: the validators, messages and error display would be written twice.
- **Template-driven forms.** Not chosen: the validation rules sit in the HTML and are harder to unit test.
- **Angular Material.** Polished and accessible form fields, a ready-made dialog and paginator. Not chosen: two more dependencies (`@angular/material` and `@angular/cdk`), theming to configure, and more to learn, for one list, one form and one details view.
- **A custom confirmation dialog.** Not chosen: more code, and keyboard focus to handle, for little gain.

## Consequences

- No UI library: the styles of buttons, form fields and messages are written by hand, but there is no dependency to update or justify.
- The browser's confirmation dialog is not styled, and its look depends on the browser.
- If the session expires while a form is open, saving sends the browser to the login page, and the values typed are lost.
