# Database

PoetryBook stores everything in one Room (SQLite) database, `poetrybook.db`, version 3.
Entities are in `data/db/Entities.kt`, queries in `data/db/Daos.kt`, and every multi-step operation
in `data/PoemStore.kt` (each of those is one transaction).

## Entity-relationship diagram

```mermaid
erDiagram
    books ||--o{ poem_books : "tags (bookId, ON DELETE CASCADE)"
    poems ||--o{ poem_books : "is in (poemId, ON DELETE CASCADE)"
    poems ||--|{ poem_versions : "has history (poemId, ON DELETE CASCADE)"

    books {
        TEXT id PK "random UUID"
        TEXT name
        INTEGER color "ARGB, NULL = not chosen"
        INTEGER updatedAt "epoch ms"
        TEXT shelf "Personal or Collected"
    }
    poems {
        TEXT id PK "random UUID"
        TEXT notes "the notepad, shared by all versions"
        INTEGER deletedAt "NULL = live, else in the bin since"
        TEXT shelf "Personal or Collected"
        TEXT author "empty = unknown, or a personal poem"
    }
    poem_books {
        TEXT poemId PK, FK
        TEXT bookId PK, FK
        INTEGER position "page number, UNIQUE per book, NULL in the bin"
    }
    poem_versions {
        TEXT poemId PK, FK
        INTEGER createdAt PK "epoch ms, when the edit was saved"
        TEXT title
        TEXT body
    }
```

## Two shelves

Every book and every poem is on one shelf, `Personal` (poems the user wrote) or `Collected` (other people's), in its `shelf`
column. It is set when the row is made and never changed. Which shelf a poem is on is **not** derived from `author`, so a
collected poem with an unknown author is never taken for the user's. A poem only has tags of its own shelf (`PoemStore` keeps
this), so two books called "Love", one on each shelf, are unrelated rows. A stored name the build doesn't know counts as `Personal`.

A collected poem has **no history**: it has exactly one `poem_versions` row, which an edit overwrites, giving it the time of
the edit (also when only the author changed).

## Tables

### `books`
A book on the shelf.

| Column | Type | Why |
| --- | --- | --- |
| `id` | TEXT, PK | Random UUID, generated in the app. Not an auto-increment number because ids must be creatable without a round trip, and must never be reused or guessable from order. |
| `name` | TEXT, NOT NULL | Not unique: two books may share a name. |
| `color` | INTEGER, NULL | Cover colour as ARGB. NULL means the user never picked one; the UI derives a default from the name, so the default isn't frozen into the data. |
| `shelf` | TEXT, NOT NULL, default `'Personal'` | The shelf, see [Two shelves](#two-shelves). |
| `updatedAt` | INTEGER, NOT NULL | When a poem in the book last changed (or the book was made). **Stored on purpose**, a denormalised value: the shelf sorts by it, a restore sets it from the backup, and it must not jump when a poem is binned or restored. Deriving it from `MAX(poem_versions.createdAt)` would be a three-table aggregate per book per shelf refresh and could not represent those cases. |

### When a book exists
A book is a tag, and **it exists only while a poem has its tag**. Nothing deletes a book by hand and there is no book bin:
- **On the shelf:** only while a *live* poem has the tag (`observeShelf` requires a `poem_books` row with a page). When the
  last live poem leaves the book, by being binned or untagged, the book is off the shelf. If that poem is binned it keeps its
  tag, so the book is still in the table, with its name and colour, and **comes back when the poem is restored**.
- **In the table:** the row is deleted (`BookDao.deleteIfUnused`) when *no poem at all*, live or binned, has the tag any more:
  after the last poem is untagged, or deleted for good.
- **New tags** are made together with the poem that gets them (`savePoem` / `setBooks` with `newTags`), in one transaction,
  so no book is ever made empty.

### The book Other
One book of each shelf is special: name `Other`, id `other` on the personal shelf and `other-collected` on the collected one. **A poem is never without a tag**: a poem with no other tag is in Other,
and it leaves Other as soon as it gets another tag (`PoemStore.keepOtherTagRight`, run after every change of a poem's
tags). The row is made by the first poem that needs it and is never deleted, even when it has no poem. The shelf shows it on the
same rule as every book. Nothing chooses it: the tag chooser doesn't offer it.

### `poems`
The identity of a poem, plus what belongs to the poem as a whole rather than to one version. A poem
belongs to no book of its own: its books are its tags, in `poem_books`, and it always has at least one (see [The book Other](#the-book-other)).

| Column | Type | Why |
| --- | --- | --- |
| `id` | TEXT, PK | Random UUID. |
| `notes` | TEXT, NOT NULL, default `''` | The notepad. One per poem, shared by all its versions (so ideas can be carried between versions), hence a plain one-to-one column here, and not part of `poem_versions`. |
| `deletedAt` | INTEGER, NULL | Soft delete, as in `books`. |
| `shelf` | TEXT, NOT NULL, default `'Personal'` | The shelf, see [Two shelves](#two-shelves). |
| `author` | TEXT, NOT NULL, default `''` | Who wrote a collected poem; empty if unknown, and always empty for a personal poem. Not versioned. |

### `poem_books`
A poem being in a book: the tag. **Many poems to many books**; a book is a tag, so a poem has as many
books as it has tags, and a book holds the poems that have its tag.

| Column | Type | Why |
| --- | --- | --- |
| `poemId` | TEXT, FK → `poems.id` ON DELETE CASCADE | Wiping a poem for good removes it from every book. Part of the primary key, which covers this foreign key. |
| `bookId` | TEXT, FK → `books.id` ON DELETE CASCADE | Wiping a book for good removes the tag only; **its poems stay**, now without it. Part of the primary key. |
| `position` | INTEGER, NULL | The poem's page in this book, from 0 among the book's live poems: **dense** (0, 1, 2… with no gaps) and **unique per book**, enforced by the unique index. A poem has its own page in each of its books. **NULL exactly when the poem is in the bin**: a binned poem has no page in any book, and restoring puts it at the end of each of its books. Because SQLite treats NULLs as distinct, any number of binned poems fit under the unique index. |

Primary key `(poemId, bookId)`: a poem is in a book once. Index: **unique** `(bookId, position)`. It
makes the page order a database guarantee (two live poems can never share a page of a book), answers
"the live poems of this book in page order" without a sort, and its first column also covers the foreign
key to `books`.

**Invariant the app keeps** (SQLite can't declare it through Room): a poem's `position` is NULL in every
book if and only if the poem's `deletedAt` is not NULL.

**Changing pages without clashing.** SQLite checks a unique index after every row an `UPDATE` changes,
not at the end of the statement, so `SET position = position - 1` over a range can briefly put two
poems on one page and fail. Instead, `PoemDao` works in two steps inside one transaction: first the
affected rows are *parked* on negative pages (which can't clash with real pages or with each other), then
moved to their final page. Closing the gap left by a binned poem, or by a poem that loses a tag, uses
`parkAfter` then `settleParkedDown`; reordering uses `parkPositions` then `setPosition` for each poem.

### `poem_versions`
Append-only history for personal poems (a collected poem has one row, overwritten). A poem's current title and text are those of its newest row.

| Column | Type | Why |
| --- | --- | --- |
| `poemId` | TEXT, FK → `poems.id` ON DELETE CASCADE | Deleting a poem for good wipes its history. |
| `createdAt` | INTEGER | When the edit was saved. Together with `poemId` it is the **primary key**. A timestamp alone would not be unique across poems (a restore writes hundreds in the same millisecond), so the key is the pair; the app also keeps one poem's timestamps strictly increasing. |
| `title`, `body` | TEXT, NOT NULL | The poem at that moment. Whole-text snapshots, not diffs: poems are short, snapshots make "show me version X" a single-row read, and a corrupted row can't break later versions. |

The primary key index serves the foreign key, "newest version of a poem" (`MAX(createdAt)`) and
the history list (`ORDER BY createdAt DESC`).

**Why the current text isn't also stored on `poems`:** that would store each fact twice and
let the two drift apart. The cost is a lookup of the newest version, which is an index probe.

**Notes are not versioned**, by design: they live on `poems`.

## Rules the code keeps

- Every poem has at least one version: a poem row and its first version are inserted in the same transaction.
- A new version of a personal poem is written only if the title or body differs from the newest one (`isNewVersion`). Its versions are never updated or deleted individually. A collected poem's one version is updated in place.
- Binning is a soft delete (`deletedAt`), reversible; "delete forever" is a real `DELETE` and cascades.
- A book is a tag, and exists only while a poem has its tag (see [When a book exists](#when-a-book-exists)). A poem left with no tag goes to the book Other.
- Binning a poem sets its `position` to NULL in every book it is in and closes the gap in each (park, then settle). Restoring appends: the poem gets the next page of each of its books (the live count). **A restored poem does not get its old pages back**; that was a deliberate simplification, so a binned poem stores no stale page.
- A poem that gains a tag gets the next page of that book; one that loses a tag closes the gap it leaves.
- Live pages are always exactly 0..n-1 per book. `reorder` rebuilds them from the order it is given and appends any live poem missing from that list, so the pages stay complete.
- Foreign keys are enforced (Room enables them), so all cascades are real.
- **Migrations never destroy data** (see [Migrations: never destructive](#migrations-never-destructive)).

## Migrations: never destructive

> **Rule: a schema change must never delete, reset or recreate user data. Destructive migrations are forbidden.**

This database holds the only copy of someone's poems and every earlier version of them. The version
history exists so that nobody is afraid of losing work; a migration that wipes it would defeat the
whole point of the app. So:

- **Never** call `fallbackToDestructiveMigration()`, `fallbackToDestructiveMigrationOnDowngrade()`,
  `fallbackToDestructiveMigrationFrom(...)` or any variant, in any build (debug included, so the
  habit never reaches release).
- **Never** write a migration that drops a table or column holding user data without first copying
  that data somewhere it is kept, and never one that deletes rows.
- **Never** bump `version` without adding a `Migration` (or an `@AutoMigration` that Room has
  verified) from the previous version, written and tested in the same change.
- **Never** lower the version or ship a build that opens a newer database than it understands
  without a plan; Room will refuse to open it, and that refusal must not be "fixed" by wiping.
- **Never** "fix" a failed or crashing migration by clearing app data or deleting the database
  file. Fix the migration.
- Destructive-looking SQL such as `DROP TABLE`, `DELETE FROM` and `ALTER TABLE ... DROP COLUMN` is
  allowed in a migration only as part of the usual SQLite table rebuild (create new table, copy
  every row across, drop old, rename), and the test must prove the rows survived.

What to do instead:

1. Change the entities and raise `version` by one.
2. Write the `Migration(from, to)` (or an auto-migration for simple additions) and register it in
   `PoetryDatabase` with `addMigrations(...)`.
3. Keep the exported schema JSON for **every** version in `app/schemas/` and never edit or delete an
   old one. Room writes the new one on build; commit it.
4. Test the migration with `MigrationTestHelper` against the old schema JSON: create the old
   database, insert rows, migrate, and assert that every row and relation is still there.

`NoDestructiveMigrationTest` (a unit test, run on every pull request by the `unit-tests` job in `.github/workflows/trigger_on_pull_request.yml`, so it fails the PR) enforces the first rule mechanically: it
scans the app's source code, ignoring comments, and fails on any `fallbackToDestructiveMigration…`
call, `clearAllTables` or `deleteDatabase`. It cannot prove that a migration keeps every row; that is
what the per-migration `MigrationTestHelper` test is for. If the guard ever fails, fix the code; do not
edit the guard.

Version 1 is the first schema, and its exported JSON is committed at `app/schemas/com.lukeneedham.poetrybook.data.db.PoetryDatabase/1.json`. Version 2 turns the one book of a poem into tags
(`poem_books`); `Migration1To2` (`data/db/Migrations.kt`) moves every poem's book and page into it. Because `poems` has to be rebuilt to lose its
`bookId` and `position` columns, and dropping it could cascade to `poem_versions` with foreign keys on, the migration first copies both tables into
plain backup tables, rebuilds them and copies every row back; `Migration1To2Test` fills a version 1 database, migrates it and checks that every poem, version, note and page is still there.

If a change truly cannot be migrated without losing data (it should be very rare), stop and ask
the owner. The answer is never to wipe silently; at minimum the user must be shown what will be lost and
export their poems first.

Version 3 adds the two shelves (`Migration2To3`): `shelf` on `books` and `poems`, and `author` on `poems`. Only columns are
added, so everything stays, on the personal shelf. `Migration2To3Test` checks that.

## Downgrading (debug builds only)

Debug builds of several branches are installed over each other, so a build can meet a database newer than its code. In a debug
build, `PoetryDowngrade` first copies the database files aside (`poetrybook.db-v<N>.bak`), then rebuilds every table as the current
entities describe it, keeping all rows and dropping the columns it doesn't know. A release build registers none of this and
refuses to open a newer database, which loses nothing. **Change `PoetryDowngrade.tables` with every change of an entity**;
`Migration2To3Test` compares them with the exported schema.

## Choices considered and rejected
- **Keeping a binned poem's old page** (in `position`, or in a second column) so restore could put it back: more state and an extra shift on restore, and the stale value broke uniqueness. Restore-to-the-end is simpler and lets the unique index hold.
- **Gapped or fractional page keys** (10, 20, 30… or 1.5): they avoid renumbering, but a book holds tens of poems, so renumbering a few rows costs nothing, and the extra complexity only pays off with sync or huge lists.
- **No uniqueness on `position`** (the first version of this schema): a bug in the shifting could then silently leave two poems on one page. The unique index turns that into a loud failure.
- **Separate "deleted" tables** that rows are copied into: duplicates the schema, makes restore a copy-back that must remap relations, and would need the same for versions. A nullable `deletedAt` keeps one copy of each row and makes restore an UPDATE.
- **A `currentVersion` pointer on `poems`**: a second source of truth that must be kept in step with the versions table.
- **Auto-increment integer ids**: fine for a single device, but UUIDs make rows creatable anywhere and leave room for sync or backup merging later.
- **Diff-based history**: smaller on disk but needs replaying to read a version, and one bad diff breaks everything after it.
