<!-- Generated from readme.yml by LukeNeedham/ci-workflows (docs/readme.md). Edit readme.yml, not this file. -->
<p align="center">
  <img src="app-icon.png" width="128" alt="PoetryBook icon">
</p>

# PoetryBook

An Android book for your own poetry, and the poems you collect.

## Description

PoetryBook is an Android book for your own poetry, and for poems by other people that you want to keep. Every page is a
poem: swipe across the page to turn it, tap the pencil to change it. Pages peel off with a page-curl effect.

There are two bookshelves, kept apart, with tabs at the bottom to switch between them: **Personal** for the poems you wrote and
**Collected** for other people's. Each has its own books, its own new poem book and its own search. A collected poem has an
author, which can be left unknown, and no version history: an edit just corrects it.

Books sit on a shelf, each a cover you can rename and recolour. A book is a tag, so it is there only while a poem has it: a poem is written on a page
of its own, outside any book, where you choose its tags, and it is in every book it has the tag of. A poem with no tag is in the book Other. The first book
on the shelf is always the new poem book, which opens that page. A contents sheet drops from the top
to jump to any poem. A book opens again on the page you left it on, until the app restarts. Search lists poems
by title, each with its tags. Saving an edit of your own poem keeps a new version of it, so its history lists every earlier version to
read and copy, and a notepad beside the poem holds rhymes and ideas. Deleted poems wait in the bin until
you restore them or delete them for good.

Every poem is also copied to a backup folder you choose, outside the app, a few seconds after each change, so your poems survive the
app being deleted. Collected poems
go in a `Collected` folder inside it. The app asks for that folder when it opens and can't be used without it. The folder must be empty (or hold only this
app's own backup), so a backup never writes over anything else. Poems are put back from a backup with *Restore from a backup*, a separate
action: choosing a folder never reads poems out of it.

## Screenshots

<img src="docs/screenshots/01-ShelfPage.png" width="240" alt="Shelf Page">
<img src="docs/screenshots/02-EditPoemPage.png" width="240" alt="Edit Poem Page">
<img src="docs/screenshots/03-BookPage.png" width="240" alt="Book Page">
<img src="docs/screenshots/04-SearchPage.png" width="240" alt="Search Page">
<img src="docs/screenshots/05-SettingsPage.png" width="240" alt="Settings Page">
<img src="docs/screenshots/06-BinPage.png" width="240" alt="Bin Page">

## Getting started as a user

1. Install the latest build from the [AppHub](https://www.lukeneedham.com/apphub) app, or download the APK from the [Releases](https://github.com/LukeNeedham/PoetryBook/releases) page.

Requires Android 8.0 (API 26) or newer.

## Getting started as a developer

Requirements: JDK 17 and the Android SDK (platform 37), for example through Android Studio.

```
git clone https://github.com/LukeNeedham/PoetryBook.git
cd PoetryBook
./gradlew assembleDebug    # the APK is in app/build/outputs/apk/debug/
./gradlew test             # unit tests
```

Every pull request is built by CI, which comments on it with a link to install the APK.

Like all my apps, it follows the shared architecture and conventions (single activity, Jetpack Compose, Navigation 3, MVVM with every page split into a `Page` and a `PageContent`, Koin): see [ci-workflows](https://github.com/LukeNeedham/ci-workflows/blob/main/docs/new-app.md).

Everything is stored in a Room database, not in files. The schema and the rule that migrations must never be
destructive are in [docs/database.md](docs/database.md). The backup folder and its format are in [docs/backup.md](docs/backup.md).

Every page has a view model of its own, and the pages are `XPage` plus a stateless `XPageContent`, each in its own
file. The page turn is in `pageturn/` (`PageTurnBook` shows composable pages one
at a time and curls between them; `geometry/` and `turn/` are the framework-free curl maths from
[TurnThePage](https://github.com/LukeNeedham/TurnThePage)). The backup folder is reached through the Storage Access
Framework (`data/backup/`).

## Wishlist

What is wanted next is in the [wishlist](https://github.com/LukeNeedham/PoetryBook/tree/main/wishlist), one Markdown file per idea.

## License

All rights reserved. See [LICENSE](LICENSE).
