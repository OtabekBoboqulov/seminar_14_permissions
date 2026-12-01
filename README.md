# Seminar 15 - Room (Notes app)

A Jetpack Compose notes app with a Room persistence layer. It follows Lecture 17/21 (Room) from the first `@Entity` to a tested, migrating, offline-first database.
Every question of the seminar is its own commit (`git log --oneline`), and the answers, logs and measurements for each question are in **[NOTES.md](NOTES.md)**.

| | |
|---|---|
| Room | 2.8.4 with **KSP** 2.3.4 (no kapt) |
| Kotlin / AGP | 2.2.10 / 9.4.1, compileSdk 37, minSdk 24 |
| Network | Retrofit 2.9.0 + Gson, OkHttp 4.12.0 |
| Tests | JUnit 4, kotlinx-coroutines-test, Turbine 1.2.1, room-testing, MockWebServer, Compose UI test |

## What the app does

Tabs: **Notes · Notebooks · Tags · Users · Debug**

- **Notes**
  - Add a note (validated: trimmed, not blank, max 100 chars) and delete it.
  - **Search** with `debounce(300)` + `flatMapLatest`.
  - **Sort** by date, title or pinned first. Sorting happens in the ViewModel with `combine`, and the screen gets a `NoteUi` model, never the entity.
- **Notebooks:** one notebook has many notes (`@Relation`, `@Transaction`). Deleting a notebook **cascades** to its notes.
- **Tags:** many-to-many through the `note_tag` junction table, shown in both directions.
- **Users:** the GitHub users from Lecture 20 (Retrofit), **cached in Room**. The list is read from Room only. Refresh replaces the cache in one transaction, and an offline refresh or a 404 leaves the cache as it was.
- **Debug:** a blocking query on the main thread (crashes, the exception is shown) vs. a `suspend` query from `viewModelScope`.

| Notes | Notebooks | Tags | Users (real GitHub API) |
|---|---|---|---|
| ![](screenshots/q30_notes.png) | ![](screenshots/q30_notebooks.png) | ![](screenshots/q30_tags.png) | ![](screenshots/q29_users_from_github.png) |

## Architecture

```
Compose screen  ──reads StateFlow / calls──▶  ViewModel  ──▶  Repository  ──▶  DAO (interface)  ──▶  Room (generated)  ──▶  SQLite file
  NoteScreen (stateless, NoteUi)              NoteViewModel     NoteRepository    NoteDao              NoteDao_Impl
                                              UsersViewModel    UsersRepository   UserDao  ◀── refresh ── GitHubService (Retrofit)
```

- One database instance, `DatabaseProvider` (`@Volatile` + `synchronized`, `applicationContext`).
- In debug builds only: `setQueryCallback` logs every SQL statement (`adb logcat -s RoomSQL`), and `fallbackToDestructiveMigration`.
- ViewModels are created with `viewModelFactory { initializer { ... } }`, so they survive rotation (tested).
- `NoteViewModel` only knows `NoteRepository`, so it runs on the JVM with a `FakeNoteDao`.

```
app/src/main/java/com/example/notes/
├── data/            Note, Notebook, Tag (+ junction), Contact (@Embedded), Converters, Priority,
│                    NoteDao, NoteRepository, AppDatabase, Migrations, DatabaseProvider
│   └── users/       GitHubService, UserEntity + UserDao, UsersRepository
└── ui/              notes/ (NoteViewModel, NoteScreen, NoteUi, SortOrder), notebooks/, tags/, users/, debug/
app/schemas/         exported schema JSON, versions 1..5
```

## ER diagram

```mermaid
erDiagram
    notebooks ||--o{ notes : "notebookId (FK, ON DELETE CASCADE)"
    notes     ||--o{ note_tag : "noteId (FK, CASCADE)"
    tags      ||--o{ note_tag : "tagId (FK, CASCADE)"

    notebooks {
        INTEGER id PK
        TEXT name
    }
    notes {
        INTEGER id PK "autoincrement"
        TEXT title
        TEXT content "was body until v3"
        INTEGER created_at "indexed"
        INTEGER pinned "Boolean 0/1"
        INTEGER notebookId FK "nullable, indexed"
        TEXT priority "LOW/NORMAL/HIGH, default NORMAL (v2)"
    }
    tags {
        INTEGER tagId PK
        TEXT name "unique"
    }
    note_tag {
        INTEGER noteId PK,FK
        INTEGER tagId PK,FK "indexed"
    }
    contacts {
        INTEGER id PK
        TEXT name
        TEXT street "@Embedded homeAddress"
        TEXT city
        TEXT work_street "@Embedded(prefix = work_)"
        TEXT work_city
        TEXT phones "List<String> as JSON"
    }
    users {
        INTEGER id PK "GitHub id"
        TEXT login
        TEXT avatarUrl
        INTEGER position "server order"
    }
```

## Schema history and migrations

| Version | Change | Migration | Test (`MigrationTest`) |
|---|---|---|---|
| 1 | first exported schema | – | – |
| 2 | `notes.priority TEXT NOT NULL DEFAULT 'NORMAL'` | `MIGRATION_1_2` (manual `ALTER TABLE`) | `migrate1To2_keepsRowsAndFillsDefault` |
| 3 | `notes.body` → `notes.content` | `@AutoMigration(2, 3)` + `@RenameColumn` spec | `autoMigrate2To3_renamesBodyToContent` |
| 4 | `notes.updated_at` removed | `MIGRATION_3_4` (manual table rebuild) | `migrate3To4_removesUpdatedAt_keepsEverythingElse` |
| 5 | new table `users` (GitHub cache) | `@AutoMigration(4, 5)` | `autoMigrate4To5_addsUsersTable` |

There are also tests for the whole chain from the oldest version (`migrateAll_1ToLatest`), for v2 data with the new app **without** migrations (crash), **with** the destructive fallback (all data lost) and **with** migrations (data kept). Every migration is validated against the exported JSON in `app/schemas/`.

## Tests

| Where | Command | What |
|---|---|---|
| JVM (`app/src/test`) | `./gradlew test` | `ConvertersTest` (7), `NoteValidationTest` (3), `SortOrderTest` (2), `NoteViewModelTest` (5). They use `FakeNoteDao` + `Dispatchers.setMain(StandardTestDispatcher())`, no device. |
| Device (`app/src/androidTest`) | `./gradlew connectedDebugAndroidTest` | `NoteDaoTest` (in-memory DAO tests, fresh database per test), `NoteFlowTest` (Turbine), `MigrationTest` (8), `OfflineFirstTest` (MockWebServer), plus the per-question tests `Q04…Q21` |
| UI (`androidTest/.../ui`) | same | `Q08DebugButtonsUiTest`, `Q11RotationUiTest` (launch `MainActivity`) |

Results of the final run:
- **JVM:** 17/17 green.
- **Device** (Xiaomi 21121119SG, Android 11): 37/37 non-UI instrumented tests green.
- **UI tests:** 3/3 green on the `Medium_Phone` emulator. MIUI blocks instrumentation from starting activities or injecting input unless *USB debugging (Security settings)* is on, so on that phone run the UI tests on an emulator, or switch the option on.

`SeedDemoData` is not a behaviour test. It fills the real database with the demo data used for the screenshots.

## Run it

1. Open the folder in Android Studio and run `app`. In **App Inspection → Database Inspector**, open `note_database`.
2. If an old development build is installed and the app crashes at start with a migration error, uninstall it once (or delete the app's data). That build's "version 1" schema predates the exported `1.json` (see NOTES.md, Q29).
