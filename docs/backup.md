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
```

- **A poem's id identifies it**, not its title. A text file is named `Title [first 8 characters of the id].txt`, the title made safe for a
  file name (unsafe characters become `_`, at most 60 characters, `Untitled` if empty); if two names would still be
  equal, the whole id is used. The name is for people reading the folder: the manifest says which file is which poem.
- **The manifest** (`BackupFormat`) holds every book (id, name, colour, updated time) and every poem (id, exact title, file name,
  SHA-256 of the text, time of the last save, `deletedAt` for a poem in the bin, and the ids of its tags). History, notes
  and page order are not backed up. Poems in the bin are.

## Choosing a folder never imports (`BackupFolderCheck`)

Choosing the backup folder and putting poems back are two separate things. **Choosing never reads poems out of the folder**, and it
refuses any folder that writing a backup over could hurt. A folder is accepted only if it is

- **empty** (hidden entries such as `.nomedia` don't count), or
- holds **only a backup of this app**, and nothing in it is newer than what the app has: every file is the manifest or a poem file the manifest
  lists, and every such poem is in the app with the same text or newer text.

Anything else (other files, a manifest that can't be read, a poem the app doesn't have or has older text of) is refused with a message that says
to choose an empty folder or use *Restore from a backup*.

## When it is written (`BackupRepository`, `BackupWriter`)

About 3 seconds after the last change to a book or poem (`PoetryRepository.writes`), once when the app starts, when a folder is chosen and
when the user taps *Back up now* in Settings. Only poems whose file name or text hash changed are written. The manifest is written last, and a
file of the format `Title [id].txt` that is no longer in the manifest is deleted after it, so a backup cut short leaves
the earlier manifest next to complete files. Because the folder is checked when it is chosen, that only ever touches files of this backup.

**A backup with poems is never replaced by an empty library.** If the database were emptied by accident, the writer throws instead, so the
backup is what survives.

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
if that is newer. Nothing is deleted. After a restore the folder holds nothing the app is behind, so it passes the check above.

There is no import of plain text folders: the app has one way in, a restore of its own backup.
