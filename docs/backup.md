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

## When it is written (`BackupRepository`, `BackupWriter`)

About 3 seconds after the last change to a book or poem (`PoetryRepository.writes`), once when the app starts, when a folder is chosen and
when the user taps *Back up now* in Settings. Only poems whose file name or text hash changed are written. The manifest is written last, and a
file of the format `Title [id].txt` that is no longer in the manifest is deleted after it, so a backup cut short leaves
the earlier manifest next to complete files. Nothing else in the folder is ever deleted.

**A backup with poems is never replaced by an empty library.** If the database were emptied by accident, the writer throws instead, so the
backup is what survives.

## The gate (`RootCoordinator`, `BackupFolderGate`)

`Root` draws the gate over the navigation until the folder is usable. It takes every touch, and the back button closes the app. It checks
when the app is opened and on every resume (coming back from another app, or from beside another window), because the folder can be deleted while the app is open:

- no folder chosen, or the chosen folder is **certainly gone** (access taken away, or the folder no longer exists): the user must pick a folder.
- a folder that merely doesn't answer (an offline cloud folder) is **not** a reason to lock anyone out: the backup just fails and Settings says so.
- the library is empty but the folder holds a backup: the user is offered to put the poems back.

## Restore (`BackupReader`, `PoemStore.restoreFromBackup`)

When a folder with a backup that has poems the app doesn't (by id) is picked, the poems are put back before the folder is used, because
writing over it would delete the only copy. The gate asks first; Settings does it without asking. Poems already in the app are left alone;
poems come back in the order they were last saved, as the last page of each of their books.
