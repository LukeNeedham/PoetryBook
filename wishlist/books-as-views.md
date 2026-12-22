# Books as views: combined tags and search as a book

**Not decided.** It is not clear yet how useful this would be, so this item is for thinking about, not for building. Before building anything, decide whether it is wanted.

## The idea

A book today is a tag: a `books` row, plus the `poem_books(poemId, bookId, position)` rows that give each poem its page. The wish is to make the reader work on any ordered list of poems, so that a book can also be:

- the **combination of tags** (all of 2 or more tags, or any of them);
- the **view of a search query**: search just makes a book of the results, and you page through the matches.

These books are not on the bookshelf by default. They live in a new search mode.

## Why it might be useful

- Reading and searching become the same act: tap a result and turn the pages through every match.
- "Poems tagged `love` and `2019`" needs no new reader code.
- The shelf, search and combinations would share one reader.

## A good use case: dates

Date looks like a natural first use for these views. In search mode you pick a year, and the book for that year is made, showing only the poems from that year. A date range (a month, a season) works the same way, and it can be combined with a tag ("`love` poems from 2019"). Every poem already has a date: its versions carry `createdAt`, so nothing new has to be stored.

Which date counts is an open question: when the poem was first written (its oldest version) or when it was last changed (its newest). The first is the more natural "poems from 2019", because an edit today would not move a poem into this year.

## What stays different

Derived books have no stored page order, so they are not tag-books and must not become rows of `books`:

- No reordering pages: the order is computed (relevance, title, date, or the order of the first tag).
- No "add a poem to this book": it works for a tag, is ambiguous for a combination and meaningless for a search.
- No name, colour or deletion of their own.
- A search is not saved as a row: every search would leave junk. Searches are ephemeral.

## How it could be built

1. A query type in place of a bare book id, for example `BookSource` with `Tag(id)`, `AllOf(tagIds)`, `AnyOf(tagIds)`, `Search(text)` and `Year(year)` (or a date range). `Route.Book(bookId, poemId)` carries a serialisable source instead of a `bookId`.
2. One resolver in `PoetryRepository`, `poems(source)`: a `Flow` of poem ids. `Tag` uses the existing page-order query, `AllOf`/`AnyOf` a join with `GROUP BY ... HAVING COUNT = n`, and `Search` reuses `searchPoems`. It also says whether the source can be reordered or added to.
3. `BookViewModel` takes the source. Contents, page turning and the notepad already work from poem ids; the book page hides reorder and add for a derived book and shows a header such as "love + 2019" or "Search: moon".
4. A search mode on the shelf page to pick tags or type a query. The current search results list stays (scanning matches is quicker than paging); "Read these as a book" is an extra action on it.
5. Later, optional: saved smart books in a separate `saved_views` table (name, serialised source, colour), never in `books`, so the page-order invariants are untouched.

A first slice with `Tag` and `Search` only changes no schema, so there is no migration risk.

## Open questions

- Is a combination AND, OR, or both? AND narrows and is the useful one.
- Should search keep its results list next to the book view? (Leaning yes.)
- Excluding a tag (NOT): leave out until wanted.
