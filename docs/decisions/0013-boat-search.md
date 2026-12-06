# 0013. Boat search

- Status: Accepted
- Date: 2026-12-06

## Context

Users can search or filter the boat list by name or description, an optional feature. The list API ([0007](0007-boat-api-contract.md)) is paginated by page number, in a fixed order (newest first, then by id), with errors in Problem Details. That record noted that the list cannot be sorted by the user, and that the search would cover finding a boat. This record extends 0007: the rest of its contract is unchanged.

The fleet is small: hundreds or a few thousand boats.

## Decision

### API: a `q` parameter on the list

`GET /api/boats?q=sail&page=0&size=10`. `q` is the usual short name for a search parameter.

- **Matching:** the text is trimmed. A boat matches when its name or its description contains it, ignoring case. A boat with no description can still match by its name.
- **Literal characters:** `%` and `_` are searched as typed, so "50%" finds "50%", not every boat.
- **Pagination and order:** the filter applies before paging. The fixed order is unchanged, and `totalElements` and `totalPages` count only the matching boats. `size` and its limits are unchanged, and `sort` is still ignored.
- **Empty or blank `q`:** no filter, exactly like no parameter, and no error: a cleared search field means "show everything".
- **Maximum length:** 100 characters, like a name. A longer text answers 400 in Problem Details, with `{ "field": "q", "message": "Search must be at most 100 characters." }` in the `errors` list, like the other validation errors. A search term is short, and the limit stops huge search patterns.
- Swagger UI documents `q` beside `page` and `size`.

### Database: no index

No index and no migration. A "contains" search starts with a wildcard (`LIKE '%sail%'`), which an ordinary B-tree index cannot serve, so PostgreSQL scans the table whatever the indexes. For a fleet of this size, that takes a few milliseconds.

### Angular: search on submit, kept in the address

- A search form under the list's title, with a labelled search field and a Search button. It searches on submit only: Enter, the button, or the phone keyboard's Search key. Each search sends one request and adds one history entry, so Back works, with no delay timer to write and test.
- The search is in the address with the page number, for example `/boats?q=sail&page=2`. A new search starts on page 1, the pager keeps the search, and a reload keeps both.
- A blank search removes `q`. More than 100 characters shows the message under the field and sends nothing; as in the boat form ([0012](0012-angular-frontend-structure-and-styling.md)), there is no `maxlength` attribute, which would silently stop typing.
- When a search is active, a "Clear search" link returns to the full list; when nothing matches, the list says so and offers the same link.
- Returning to the list from a boat's details, the edit form or after deleting comes back to the same search results.

## Alternatives considered

- **`search` as the parameter name.** More readable, but `q` is the usual name.
- **Cutting a text longer than 100 characters without an error.** Rejected in favour of the 400 above.
- **Full-text search** (PostgreSQL's `tsvector`). Rejected: it matches whole words with language-specific stemming, so "sai" would not find "sail", which is wrong for boat names.
- **Searching as you type.** Rejected: it needs a delay, cancels requests, and adds a history entry, or loses the state, at every pause.

## Consequences

- Accents are not ignored: "e" does not find "é".
- If the fleet grew large, a trigram index (PostgreSQL's `pg_trgm` extension, as a GIN index) would keep the "contains" behaviour, at the cost of a migration that adds an extension. Not built: the scan is fast enough for this size.
- The frontend sends `q` only when a search is active.
