<!-- Generated from readme.yml by LukeNeedham/ci-workflows (docs/readme.md). Edit readme.yml, not this file. -->
<p align="center">
  <img src="app-icon.png" width="128" alt="PoetryBook icon">
</p>

# PoetryBook

An Android book for your own poetry.

## Description

PoetryBook is an Android book for your own poetry. Every page is a poem you wrote: swipe across the page to turn it,
tap the pencil to change it. Pages peel off with a page-curl effect.

Books sit on a shelf, each a cover you can rename and recolour. A book is a tag, so it is there only while a poem has it: a poem is written on a page
of its own, outside any book, where you choose its tags, and it is in every book it has the tag of. A poem with no tag is in the book Other. The first book
on the shelf is always the new poem book, which opens that page. A contents sheet drops from the top
to jump to any poem. Saving an edit keeps a new version of the poem, so its history lists every earlier version to
read and copy, and a notepad beside the poem holds rhymes and ideas. Deleted poems wait in the bin until
you restore them or delete them for good, and a one-off import copies a folder of text files into the app.

Every poem is also copied to a backup folder you choose, outside the app, a few seconds after each change, so your poems survive the
app being deleted. The app asks for that folder when it opens and can't be used without it. If the folder holds a backup and the app has
lost its poems, they can be put back from it.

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
[TurnThePage](https://github.com/LukeNeedham/TurnThePage)). Import (`DirectoryImporter`) reads a folder through
the Storage Access Framework: every subfolder is a book and every `.txt` file in it a poem, with loose files going
into a book called Misc.

## Wishlist

What is wanted next is in the [wishlist](https://github.com/LukeNeedham/PoetryBook/tree/main/wishlist), one Markdown file per idea.

## License

All rights reserved. See [LICENSE](LICENSE).
