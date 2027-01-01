# Backup

Every poem is copied to a folder the user chooses, outside the app's own storage, so that the poems
survive the app being uninstalled or its database being lost. The app can't be used until such a folder
is chosen and still usable.

## The folder

Picked with the system folder picker (Storage Access Framework), so it can be anywhere, including a synced
cloud folder. Access is kept across restarts with a persisted URI permission. The URI is in `AppSettings`.

```
Rain [0f3a9c1e].txt              the text of one poem
Sonnet 18 [41bb02d7].txt
poetrybook-backup.json           the manifest: everything else
poetrybook-backup.previous.json  the manifest before the last backup, as a second copy
Collected/
  Hope [9b1c44d2].txt            the text of one collected poem
```

- **A poem's id identifies it**, not its title. A text file is named `Title [first 8 characters of the id].txt`, the title made safe for a
  file name (unsafe characters become `_`, at most 60 characters, `Untitled` if empty); if two names would still be
  equal, the whole id is used. The name is for people reading the folder: the manifest says which file is which poem.
- **The manifest** (`BackupFormat`) holds every book (id, name, colour, updated time, shelf) and every poem (id, exact title, file name,
  SHA-256 of the text, time of the last save, `deletedAt` for a poem in the bin, the ids of its tags, its shelf and its author). History, notes
  and page order are not backed up. Poems in the bin are.
- **Both shelves share the folder and the manifest.** The files of collected poems are in the subfolder `Collected`, made when
  the first one is written, and the manifest names them `Collected/...`. No other subfolder is read or written. A manifest written before there were shelves has no `shelf`, and everything in it is restored as
  personal.

## Choosing a folder never imports (`BackupFolderCheck`)

Choosing the backup folder and putting poems back are two separate things. **Choosing never reads poems out of the folder**, and it
refuses any folder that writing a backup over could hurt. A folder is accepted only if it is

- **empty** (hidden entries such as `.nomedia` don't count), or
- holds **only a backup of this app**, and nothing in it is newer than what the app has: every file is the manifest or a poem file the manifest
  lists, and every such poem is in the app with the same text or newer text.

Anything else (other files, a manifest that can't be read, a poem the app doesn't have or has older text of) is refused with a message that says
to choose an empty folder or use *Restore from a backup*.

## When it is written (`BackupRepository`, `BackupWriter`)

About 3 seconds after the last change to a book or poem (`PoetryRepository.writes`), once when the app starts, when the app leaves the
screen (if anything changed since the last backup), when a folder is chosen and when the user taps *Back up now* in Settings.

**A poem leaves the backup only when the user deleted it forever.** The rules, all in `BackupWriter`:

- A poem the app has is written to its file if the text differs from what the last backup wrote (its hash) or the file is not the size it should be.
- A poem the app **doesn't have any more** stays in the backup, file and manifest entry, with its books. A database that was lost, wiped
  or restored from an older state can never empty or shrink the backup; what it lost is still there for *Restore from a backup*.
- Deleting a poem forever (Bin) records its id in `AppSettings.deletedForever`. That, and only that, makes the next backup drop its file and
  manifest entry; the record is then forgotten.
- A poem whose text in the backup is **newer** than the app's (the app went back to an older state) is not written over by the older text. An edit
  made afterwards has a newer time and is written as usual.
- Only a poem's own file is ever deleted: the file of a poem deleted forever, and the old file of a poem whose title changed, after its new file
  is written. A file is never deleted because of its name alone, and a file that isn't the backup's (`notes.txt`) is never touched.

**Being cut short is survivable.** Every file written is read back and compared with what was meant to be there, or the backup fails. Poem files
are written first and the manifest last. Before the manifest is replaced, the one it replaces is saved as `poetrybook-backup.previous.json`, and
both the writer and `BackupReader` use that copy if the manifest can't be read. If neither can be read and the folder holds poem files
the app doesn't have, the writer refuses to write at all, rather than leave those files without a manifest.

## The gate (`RootCoordinator`, `BackupFolderGate`)

`Root` draws the gate over the navigation until the folder is usable. It takes every touch, and the back button closes the app. It checks
when the app is opened and on every resume (coming back from another app, or from beside another window), because the folder can be deleted while the app is open:

- no folder chosen, or the chosen folder is **certainly gone** (the provider no longer knows it, access was taken away, or it can't be written to): the user must pick a folder.
- a folder that merely doesn't answer (an offline cloud folder) is **not** a reason to lock anyone out: the backup just fails and Settings says so.
- the library is empty but the backup folder holds poems: the user is offered to put them back (a button, never automatic).

The gate has two ways forward: *Choose backup folder* (an empty or safe folder, see above) and *Restore from a backup*.

## Restore (`BackupReader`, `PoemStore.restoreFromBackup`)

*Restore from a backup*, on the gate and in Settings, is the one explicit way to put poems back. The user picks the folder that holds the
backup; its poems are put back, and then it becomes the backup folder (if it also holds other things it can't, and the user is told).
Poems the app doesn't have come back with their tags and books, as the last page of each book, in the order they were last saved, binned
ones in the bin. A poem the app already has keeps everything it has, and the backup's text is added to its history as its newest version
if that is newer (a collected poem, which has no history, has its text and author overwritten instead). Nothing is deleted. After a restore the folder holds nothing the app is behind, so it passes the check above.

There is no import of plain text folders: the app has one way in, a restore of its own backup.
