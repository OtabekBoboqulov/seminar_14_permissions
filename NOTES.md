# Seminar 15 - Room: notes per question

One commit per question (`git log --oneline`). Code is in `app/`, tests in `app/src/test` (JVM)
and `app/src/androidTest` (instrumented, run on the `Medium_Phone` emulator).

---

## Section 1 - Entities, DAOs & the Database

### Q1 (theory) - Room vs `SQLiteOpenHelper`

Room's three building blocks (slide 4):

| Piece | Annotation | What it does |
|---|---|---|
| **Entity** | `@Entity` | A Kotlin class that is one table. Every property is a column, every object is a row. |
| **DAO** | `@Dao` | An interface with the queries (`@Insert`, `@Update`, `@Delete`, `@Query`). You write the signature, Room generates the body. |
| **Database** | `@Database` | Abstract class that extends `RoomDatabase`. It lists the entities, holds the schema `version` and is the entry point that hands out DAOs. |

Room is not a different database. It runs the same SQLite (slide 5). It checks or generates these things for you, which raw SQLite leaves to runtime or to your own code:

1. **SQL checking.** Every `@Query` is parsed against the real schema at compile time: table names, column names and parameter names (`:id`) are checked.
2. **Row ↔ object mapping.** The code that reads a `Cursor` column by column and fills a `ContentValues` is generated. Room also checks that the query result can be mapped to the return type.
3. **Threading.** `suspend` and `Flow` DAO functions run on Room's executors. A blocking query on the main thread throws instead of freezing the UI.
4. **Observing changes.** A `Flow`/`LiveData` query re-runs after every write to its tables. With `SQLiteOpenHelper` you have to write your own notifications.
5. **Schema changes.** Room has versions, an identity hash, `Migration`, `@AutoMigration` and exported schema JSON. With raw SQLite you only get a manual `onUpgrade`.

**"Verified at compile time"** means that a typo in a `@Query` (for example `SELECT * FROM notse`) makes the build (KSP) fail with an error that names the file and the bad token. The app is never built, so the bug cannot crash it on a user's phone.

### Q2 (hands-on) - Room with KSP, look at the generated code

`gradle/libs.versions.toml` has `room = "2.8.4"`, `ksp = "2.3.4"`, the three Room libraries and the `com.google.devtools.ksp` plugin.
`app/build.gradle.kts` has `implementation(libs.room.runtime)`, `implementation(libs.room.ktx)` and `ksp(libs.room.compiler)`, with no `kapt`.

After `./gradlew assembleDebug`, the generated files are in:

```
app/build/generated/ksp/debug/kotlin/com/example/notes/data/AppDatabase_Impl.kt
app/build/generated/ksp/debug/kotlin/com/example/notes/data/NoteDao_Impl.kt
```

The generated `insert` (from `NoteDao_Impl.kt`):

```kotlin
this.__insertAdapterOfNote = object : EntityInsertAdapter<Note>() {
  protected override fun createQuery(): String =
    "INSERT OR ABORT INTO `notes` (`id`,`title`) VALUES (nullif(?, 0),?)"
  protected override fun bind(statement: SQLiteStatement, entity: Note) {
    statement.bindLong(1, entity.id)
    statement.bindText(2, entity.title)
  }
}
...
public override suspend fun insert(note: Note): Long = performSuspending(__db, false, true) { _connection ->
  val _result: Long = __insertAdapterOfNote.insertAndReturnId(_connection, note)
  _result
}
```

The generated code shows several things. `nullif(?, 0)` makes `id = 0` become `NULL`, so SQLite generates the id. `OR ABORT` is the default conflict strategy. `performSuspending` runs the statement off the main thread.

**Why KSP over KAPT (slide 8):** KAPT first generates Java stubs for every Kotlin file and then runs a Java annotation processor. KSP reads the Kotlin symbols directly. KSP is therefore faster, it is the recommended path for new projects, and it is the only one that generates Kotlin code. KAPT is in maintenance mode.

### Q3 (hands-on) - A real `Note` entity

`data/Note.kt`: `Note(id, title, body, createdAt, pinned)`. It has `@PrimaryKey(autoGenerate = true)`, `@ColumnInfo(name = "created_at")`, `indices = [Index("created_at")]` and an `@Ignore var isSelected`.

**What I ran into:** I first put `@Ignore val isSelected: Boolean = false` into the primary constructor. KSP rejected it:

```
e: [ksp] Note.kt:13: Entities and data classes must have a usable public constructor. You can have an empty
constructor or a constructor whose parameters match the properties (by name and type).
<init> -> [..., param:pinned -> matched property:pinned, param:isSelected -> matched property:unmatched]
```

Room needs a constructor whose parameters are all columns. I moved the ignored flag into the class body, and then the build passed.

**Device check.** The device is a Xiaomi 21121119SG on Android 11. MIUI blocks `adb shell input` without the "USB debugging (Security settings)" option, so `Q03SeedOnDeviceTest` (androidTest) inserts the three notes into the real `note_database`. The schema below was read from the pulled database file with `adb exec-out run-as com.example.notes cat databases/note_database`. Database Inspector shows the same three rows and columns.

```
CREATE TABLE `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL,
                      `body` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `pinned` INTEGER NOT NULL)
CREATE INDEX `index_notes_created_at` ON `notes` (`created_at`)

(1, 'Buy milk',        'body 0', 1796116845593, 1)
(2, 'Read lecture 21', 'body 1', 1796116845682, 0)
(3, 'Call mom',        'body 2', 1796116845700, 0)
```

- The column is named `created_at`, not `createdAt`.
- The index `index_notes_created_at` exists.
- `isSelected` is **absent** from the table.
- The `Boolean` `pinned` is stored as `INTEGER` (0 or 1).

Screenshot of the app: `screenshots/q03_three_notes.png`.

### Q4 (hands-on) - What the DAO returns

`data/NoteDao.kt` has `insert(): Long`, `insertAll(): List<Long>`, `update(): Int`, `delete(): Int` and `@Query deleteById(id): Int`.
The test `Q04DaoReturnValuesTest` runs on an in-memory database. Its logcat output (tag `SEMINAR`) on the device:

```
Q04 insert -> new row id: 1
Q04 insertAll -> row ids: [2, 3]
Q04 update(existing) -> rows changed: 1
Q04 update(missing id 999) -> rows changed: 0
Q04 delete(existing) -> rows deleted: 1
Q04 delete(missing) -> rows deleted: 0
Q04 deleteById(existing) -> rows deleted: 1
Q04 deleteById(missing) -> rows deleted: 0
Q04 duplicate PK -> android.database.sqlite.SQLiteConstraintException:
    UNIQUE constraint failed: notes.id (code 1555 SQLITE_CONSTRAINT_PRIMARYKEY)
```

- **Missing row:** `@Update` and `@Delete` do **not** throw. They return `0` rows changed or deleted, so the caller has to check the number.
- **Duplicate primary key:** the default strategy is `OnConflictStrategy.ABORT` (the generated SQL is `INSERT OR ABORT`). `@Insert` throws `android.database.sqlite.SQLiteConstraintException` (`SQLITE_CONSTRAINT_PRIMARYKEY`), and the statement is rolled back.

### Q5 (hands-on) - Reading Room's compile-time errors

I introduced each mistake on its own, ran `./gradlew :app:kspDebugKotlin`, copied the error and reverted the change. The code in the repo is the fixed version.

**1. Selecting a column that does not exist** (`@Query("SELECT subtitle FROM notes") suspend fun subtitles(): List<String>`)
```
e: [ksp] .../data/NoteDao.kt:32: There is a problem with the query: [SQLITE_ERROR] SQL error or missing database (no such column: subtitle)
```
→ `no such column: subtitle` plus `NoteDao.kt:32` names the exact token and line. Fix the column name or the entity.

**2. A return type Room cannot map** (`@Query("SELECT * FROM notes WHERE id = :id") suspend fun findById(id: Long): java.time.Instant`)
```
e: [ksp] .../data/NoteDao.kt:32: Not sure how to convert the query result to this function's return type (java.time.Instant).
```
→ The part in parentheses is the type Room cannot build from the columns. Return `Note`/`Note?`, a POJO whose properties match the selected columns, or a single column type.
(When I tried `List<Thread>`, Room listed every property of `Thread` it could not read: `Cannot figure out how to read this property from a statement. - contextClassLoader in java.lang.Thread`.)

**3. An entity field Room cannot store**
`java.util.UUID` (the example in the question) **compiled without an error**. Room 2.8 has a built-in UUID adapter, and the generated schema was `` `uuid` BLOB ``. So I used `java.time.Instant`, which has no built-in support:
```
e: [ksp] .../data/Note.kt:20: Cannot figure out how to save this property into database. You can consider adding a type converter for it.
e: [ksp] .../data/Note.kt:20: Cannot figure out how to read this property from a statement.
```
→ `You can consider adding a type converter for it` is the fix. Add a `@TypeConverter` pair (`Instant` ↔ `Long`), as in Q9.

## Section 2 - Queries, Threads & Type Converters

### Q6 (hands-on) - Search queries, Latin vs Cyrillic `LIKE`

New DAO functions: `observeNewestFirst()` (`ORDER BY created_at DESC`), `getById(id): Note?`, `search(q)` (`title LIKE '%' || :q || '%'`), `count()` (`COUNT(*)`) and `createdAfter(timestamp)`.
`Q06QueriesTest` on the device (Android 11):

```
Q06 newest first: [Xayr, привет ещё раз, Привет мир, Salom dunyo]
Q06 createdAfter(2000): [привет ещё раз, Xayr]
Q06 search('Salom'):  [Salom dunyo]
Q06 search('salom'):  [Salom dunyo]
Q06 search('SALOM'):  [Salom dunyo]
Q06 search('Привет'): [привет ещё раз, Привет мир]
Q06 search('привет'): [привет ещё раз, Привет мир]
Q06 search('ПРИВЕТ'): [привет ещё раз, Привет мир]
```

The same `LIKE` in stock SQLite 3.46 (Python on the host, no ICU):

```
salom  ['Salom dunyo']
Привет ['Привет мир']          <- only the exact case
привет ['привет ещё раз']
ПРИВЕТ []
```

**Result:**
- **Latin:** `LIKE` is case-insensitive everywhere.
- **Cyrillic:** SQLite's built-in `LIKE` only folds ASCII letters, so it is **case-sensitive** for Cyrillic. Android's framework SQLite is built with ICU, which replaces `LIKE` with a Unicode-aware version, so on this phone Cyrillic matched in every case. The result therefore depends on the SQLite build: the bundled driver (`BundledSQLiteDriver`), JVM tests and some OEM builds are ASCII-only.

**What I would do:** I would not rely on it. Store a normalized search column (`title_search = title.lowercase(Locale.ROOT)`, filled in the repository or a converter) and search with `title_search LIKE '%' || :q || '%'` after lowercasing `q` in Kotlin. For bigger data, use an `@Fts4` table, whose `unicode61` tokenizer case-folds Cyrillic and is fast for full-text search.

### Q7 (theory) - Which thread runs which DAO function

| DAO function | Room runs it on | Call from main thread? | If you break the rule |
|---|---|---|---|
| `suspend fun getAll(): List<Note>` | Room's own background executor (the coroutine suspends, the query runs off the main thread) | **Yes**, from `viewModelScope.launch` or `lifecycleScope`. It is main-safe, so no `withContext(Dispatchers.IO)` is needed (slide 21). | Nothing to break. You only have to call it from a coroutine. |
| `fun observeAll(): Flow<List<Note>>` | Room's query executor, **when the flow is collected** | **Yes**, calling it only builds a cold `Flow`. Collect it in the UI (`collectAsStateWithLifecycle`). | Nothing to break. |
| `fun getAllBlocking(): List<Note>` | **The thread that calls it** | **No.** | `java.lang.IllegalStateException: Cannot access database on the main thread since it may potentially lock the UI for a long period of time.` (see Q8) |
| `fun count(): LiveData<Int>` | Room's query executor; the value is posted to the main thread | **Yes**, observe it with a lifecycle owner. | Nothing to break. |

**Why `Flow` and `LiveData` need no `suspend`:** calling the function does not touch the database. It returns an observable *description* of the query immediately. The work starts only when someone collects or observes it, and Room then runs the query on its own executor. A `suspend` function returns **one** result, while a `Flow` is a **stream** of results over time.

**Why Room can notify after every write:** Room's `InvalidationTracker` installs SQLite triggers on the tables a query reads (`arrayOf("notes")` in the generated `createFlow(...)`; see Q2). Every `INSERT`, `UPDATE` or `DELETE` through Room marks the table as invalid. After the transaction, Room re-runs every active query that reads that table and emits the new list. Writes to *other* tables do not re-run the query (Q27, test 3).

### Q8 (hands-on) - Proving the main-thread rule

`ui/debug/DebugScreen.kt` and `DebugViewModel.kt` add two buttons to the app:
- **"Blocking query on main"** calls `dao.getAllBlocking()` directly from `onClick`. The exception is caught and shown on screen, so the demo does not kill the app.
- **"Suspend query in viewModelScope"** runs `viewModelScope.launch { dao.getAll() }`.

The same check without the UI is in `Q08MainThreadTest`, which runs both calls on the main thread with `runOnMainSync`. Device output:

```
Q08 strict db on main: java.lang.IllegalStateException: Cannot access database on the main thread since it
    may potentially lock the UI for a long period of time.
Q08 allowMainThreadQueries db on main: 1 rows on main
```

**Why `allowMainThreadQueries()` exists:** it is there for **tests** and quick prototypes. In-memory test databases are tiny, and the tests call the DAO directly on the test thread. The flag switches off Room's `assertNotMainThread()` check, and that is all it does.

**Why it must never reach production:** the query still runs synchronously on the UI thread. On a real database (thousands of rows, a slow flash chip, another transaction holding the lock) the UI freezes. The result is dropped frames, then an ANR. The flag hides the bug instead of fixing it, so the database in `DatabaseProvider` is built **without** it.

**The buttons in the app** (`ui/Q08DebugButtonsUiTest`, run on the `Medium_Phone` emulator because MIUI blocks test-driven taps, logcat):

```
SEMINAR : blocking query on main thread
java.lang.IllegalStateException: Cannot access database on the main thread since it may potentially lock the UI for a long period of time.
    at androidx.room.RoomDatabase.assertNotMainThread(RoomDatabase.android.kt:592)
    at androidx.room.util.DBUtil.performBlocking(...)
    at com.example.notes.data.NoteDao_Impl.getAllBlocking(NoteDao_Impl.kt:201)
    at com.example.notes.ui.debug.DebugViewModel.blockingFromClick(DebugViewModel.kt:19)
    at com.example.notes.ui.debug.DebugScreenKt.DebugScreen$lambda$...(DebugScreen.kt:17)
    at androidx.compose.foundation.ClickableNode.onPointerEvent-H0pRuoY(Clickable.kt:935)
SEMINAR : suspend getAll() -> 0 notes, launched on 'main', resumed on 'main'
```

**The suspend version:** the text says `launched on 'main', resumed on 'main'`. `viewModelScope` uses `Dispatchers.Main.immediate`, and the coroutine starts and finishes on the main thread. Only the SQL runs on Room's executor while the coroutine is suspended, so no `withContext(Dispatchers.IO)` is needed.

### Q9 (hands-on) - Type converters

`data/Converters.kt` is registered with `@TypeConverters(Converters::class)` on `AppDatabase`:
- `Instant?` ↔ `Long?`, used by `Note.updatedAt` (column `updated_at`).
- `List<String>` ↔ JSON `String`, using `kotlinx.serialization` (`Json.encodeToString` / `decodeFromString`).
- `Priority` (`LOW`, `NORMAL`, `HIGH`) ↔ `String`, using `name` / `valueOf`.

Round trips (`ConvertersTest`, JVM, `./gradlew test`) are all green:

```
emptyTagList   stored column: []                        -> []
tagWithComma   stored column: ["work, urgent","home"]   -> [work, urgent, home]   (2 elements)
tagWithQuote   stored column: ["say \"hi\"","it's"]     -> [say "hi", it's]
nullInstant    null -> null -> null
lecture's comma-joining: 'work, urgent' read back as [work,  urgent]   <- one tag became two
```

On the device (`Q09ConvertersDbTest`), the column really holds a number, or `NULL`:
```
Q09 updated_at column: integer 1796116845593
Q09 updated_at column: null null
```

(`updated_at` was removed again in schema v4 (Q25), and `Q09ConvertersDbTest` was deleted with it. The `Instant` converter is still covered by the JVM `ConvertersTest`.)

**Why store the enum by name, not by ordinal:** the ordinal is the position in the `enum` declaration. If someone later adds `URGENT` before `HIGH`, or sorts the constants alphabetically, every stored number silently means a different priority. No crash, just wrong data. The name `"HIGH"` stays correct when constants are reordered or added. It is also readable in Database Inspector and in SQL (`WHERE priority = 'HIGH'`). If a constant is renamed or removed, `valueOf` fails loudly instead of returning the wrong value. The price is a few bytes per row.

### Q10 (hands-on) - `@Embedded` and the prefix

`data/Contact.kt`: `Contact(id, name, @Embedded homeAddress: Address, @Embedded workAddress: Address?, phones: List<String>)`.

The build error with two un-prefixed `Address` objects:

```
e: [ksp] .../data/Contact.kt:16: Multiple properties have the same columnName: street. Property names: homeAddress > street, workAddress > street.
e: [ksp] .../data/Contact.kt:11: Property has non-unique column name.
e: [ksp] .../data/Contact.kt:16: Multiple properties have the same columnName: city. Property names: homeAddress > city, workAddress > city.
e: [ksp] .../data/Contact.kt:16: [SQLITE_ERROR] SQL error or missing database (duplicate column name: street)
```

The fix is `@Embedded(prefix = "work_") val workAddress: Address?`. The columns on the device (`Q10EmbeddedTest`, `PRAGMA table_info(contacts)`; Database Inspector shows the same):

```
[id INTEGER, name TEXT, phones TEXT, street TEXT, city TEXT, work_street TEXT, work_city TEXT]
```

When all `work_*` columns are `NULL`, Room reads `workAddress` back as `null` (Laylo in the test).

**Rule: `@Embedded` or a separate table?**
- Use **`@Embedded`** for a small value object that belongs to exactly one row and always comes with it (1:1). Examples: an address, a geo point, a money amount. You get no join, and you can still query the columns (`WHERE work_city = 'Tashkent'`).
- Use a **separate table** with a foreign key or `@Relation` when the data is 1:N or N:M, is shared between rows, has its own identity or lifecycle, or the number of items varies. Examples: several addresses per contact, tags (Q20), notes of a notebook (Q16).

## Section 3 - ViewModel, Flow & Compose

### Q11 (hands-on) - ViewModel by hand vs. a factory

`ui/notes/NoteViewModel.kt` has `NoteViewModel(dao)` and `NoteViewModel.Factory`:

```kotlin
val Factory = viewModelFactory {
    initializer {
        val app = this[APPLICATION_KEY] as Application
        NoteViewModel(DatabaseProvider.getDatabase(app).noteDao())
    }
}
```

`ui/notes/NoteRoute.kt` has two versions of the screen:
- `NoteRouteByHand()` uses `remember { NoteViewModel(dao) }`. This is the wrong way.
- `NoteRoute(vm = viewModel(factory = NoteViewModel.Factory))` is the right way.

Start the app with `adb shell am start -n com.example.notes/.MainActivity --ez vm_by_hand true` to see the by-hand version.

`ui/Q11RotationUiTest` starts the activity, rotates to landscape and back to portrait, and logs `hashCode` (emulator):

```
--- by hand ---
Q11 NoteViewModel created, hashCode=4785537
Q11 [by hand] screen uses NoteViewModel hashCode=4785537
Q11 NoteViewModel created, hashCode=121172004      <- rotation 1: new object
Q11 [by hand] screen uses NoteViewModel hashCode=121172004
Q11 NoteViewModel created, hashCode=184742821      <- rotation 2: new object again
Q11 [by hand] screen uses NoteViewModel hashCode=184742821
Q11 by hand: instances after start + 2 rotations: 3

--- factory ---
Q11 NoteViewModel created, hashCode=184011692
Q11 [factory] screen uses NoteViewModel hashCode=184011692
Q11 [factory] screen uses NoteViewModel hashCode=184011692   <- after rotation 1: same object
Q11 [factory] screen uses NoteViewModel hashCode=184011692   <- after rotation 2: same object
Q11 factory: instances after start + 2 rotations: 1
```

**By hand:** `remember` lives in the composition, and the composition is destroyed with the Activity on rotation. Every rotation creates a new ViewModel, its state is lost, and the old one is never `onCleared()`, so its `viewModelScope` is never cancelled (a leak).

(The `NoteViewModel created` line came from a `Log.i` in `init`. I removed it in Q12 because `android.util.Log` is not available in JVM unit tests. The `[mode] screen uses ...` line and the instance counter are still there.)

**Factory:** `viewModel()` asks the Activity's `ViewModelStore`, which survives configuration changes. After rotation the same instance is returned, and the factory is only used the first time.

### Q12 (hands-on) - `NoteScreen` and validation in the ViewModel

- `ui/notes/NoteScreen.kt` is stateless. It has an input field, **Add**, a `LazyColumn(key = id)` with **Delete**, and an error line. It only gets `notes`, `error`, `onAdd` and `onDelete`.
- `NoteViewModel.addNote(rawTitle): Boolean` trims the title and rejects blank titles and titles longer than `MAX_TITLE_LENGTH = 100`. It sets `error: StateFlow<String?>` and returns `true` only when the note was inserted, so the screen clears the field only then.
- `app/src/test/.../FakeNoteDao.kt` implements the real `NoteDao` interface over a `MutableStateFlow<List<Note>>`, so every write re-emits, as in Room.
- `MainDispatcherRule` calls `Dispatchers.setMain(StandardTestDispatcher())`.

`NoteValidationTest` (JVM, `runTest`, no emulator):

| Test | Checks |
|---|---|
| `blankTitlesAreRejected` | `""`, `"   "` and `"\t\n"` return `false`, the error is `Title must not be blank`, the table stays empty |
| `titlesAreTrimmed` | `"   Buy milk  "` is stored as `"Buy milk"`, the error is cleared |
| `maximumLengthIs100` | 100 chars OK, `"  " + 100 chars + "  "` OK (the length is checked after trimming), 101 chars rejected |

**Two pitfalls I hit:**
1. `android.util.Log` in the ViewModel's `init` → `RuntimeException: Method i in android.util.Log not mocked`. The ViewModel has to be pure Kotlin.
2. `private val vm = NoteViewModel(dao)` as a field → `expected:<2> but was:<0>`. The field is created **before** the rule runs `setMain`, so `viewModelScope` was bound to the real (missing) Main dispatcher and the inserts never ran. Fixed with `by lazy`.

### Q13 (theory) - `stateIn(viewModelScope, WhileSubscribed(5_000), emptyList())`

`stateIn` turns the cold DAO `Flow` (one SQL subscription per collector) into one hot `StateFlow` that is shared by all collectors and always has a value.

| Argument | What it does |
|---|---|
| `viewModelScope` | The scope that runs the shared upstream collection. It is cancelled in `onCleared()`, so the Room query stops when the ViewModel dies. |
| `SharingStarted.WhileSubscribed(5_000)` | Starts collecting the DAO flow when the first subscriber appears. After the **last** subscriber leaves, it keeps it running for 5 s and then cancels it. |
| `emptyList()` | The initial `value`, which the UI sees before the first query result arrives. `StateFlow` must always have a value. |

**Why 5 000 ms:**
- **Rotation:** the old Activity stops collecting and the new one starts again after a few hundred milliseconds. 5 s is longer than any configuration change, so the upstream is **not** cancelled. The Room query is not restarted, and the screen keeps the last list with no flash of `emptyList()`.
- **Backgrounding:** with `collectAsStateWithLifecycle` the UI stops collecting at `onStop`. After 5 s the upstream is cancelled, so Room stops observing and re-querying while nobody looks. When the user returns, collection restarts and Room sends the current rows. The `StateFlow` meanwhile keeps the last value.

**`SharingStarted.Eagerly`:** the DAO flow starts right away in `init` and runs until `onCleared()`, even when no screen is visible. Every write while the app is in the background re-runs the query for nothing, which wastes battery and CPU. (`Lazily` starts at the first subscriber and never stops.)

**`collectAsState()` vs `collectAsStateWithLifecycle()`:**
- `collectAsState()` collects as long as the composable is in the composition. That includes when the app is in the background (STOPPED), so the flow stays active and `WhileSubscribed` never sees zero subscribers.
- `collectAsStateWithLifecycle()` (from `lifecycle-runtime-compose`) collects only while the lifecycle is at least `STARTED`. It stops at `onStop` and restarts at `onStart`. This is what lets the 5 s timeout actually stop the Room query in the background.

### Q14 (hands-on) - Search with `debounce`, and proof from `setQueryCallback`

`NoteViewModel`:

```kotlin
private val _query = MutableStateFlow("")
val notes = _query
    .debounce(searchDebounceMs)                     // 300 ms by default
    .flatMapLatest { q -> if (q.isBlank()) dao.observeNewestFirst() else dao.search(q.trim()) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
```

`flatMapLatest` cancels the Room flow of the previous query as soon as a new query arrives. `NoteScreen` got a **Search** field that calls `vm.onQueryChange`.

`DatabaseProvider` installs `setQueryCallback` in **debug builds only** (`BuildConfig.DEBUG`). It logs every statement with tag `RoomSQL`, so `adb logcat -s RoomSQL` shows what Room runs while you use the app.

To count the statements without hand typing, `Q14DebounceTest` (device) types `salomat` into the ViewModel one character every 80 ms, which is fast typing. A query callback on the test database records every `LIKE` statement:

```
Q14 typed 'salomat' (7 keystrokes, 80 ms apart)
Q14 WITHOUT debounce: 7 LIKE queries
  SELECT * FROM notes WHERE title LIKE '%' || ? || '%' ORDER BY created_at DESC  args=[s]
  ...                                                                            args=[sa]
  ...                                                                            args=[sal]
  ...                                                                            args=[salo]
  ...                                                                            args=[salom]
  ...                                                                            args=[saloma]
  ...                                                                            args=[salomat]
Q14 WITH debounce(300): 1 LIKE queries
  SELECT * FROM notes WHERE title LIKE '%' || ? || '%' ORDER BY created_at DESC  args=[salomat]
Q14 results (both): [Salomat bo'ling]
```

**Result:** without `debounce`, 7 keystrokes made **7 queries**, one per character, and 6 of them were thrown away. With `debounce(300)`, only **1 query** ran, for the final word. The result on screen is the same.

### Q15 (hands-on) - `SortOrder`, `combine` and a UI model

`ui/notes/NoteUi.kt`:
- `sealed interface SortOrder { NewestFirst, ByTitle, PinnedFirst }`.
- `NoteUi(id, title, preview, dateText, pinned)`.
- `Note.toUi()`: the preview is the first line of `body`, cut to 40 chars. `dateText` looks like `1 Jan 1970, 00:00`.
- `List<Note>.sortedBy(order)`.

`NoteViewModel`:

```kotlin
val notes: StateFlow<List<NoteUi>> =
    combine(matchingNotes /* dao.observeAll() or dao.search(q) */, _sortOrder) { notes, order ->
        notes.sortedBy(order).map { it.toUi(zone) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
```

The DAO keeps **one** observe query and one search query, and the ordering is UI logic. `NoteScreen` now takes `List<NoteUi>` and `onDelete(id: Long)`, and it no longer imports `data.Note`. Filter chips **Date / Title / Pinned** switch the order.

**Ties:** every order ends with "newest first, then id". Two notes with the same title therefore always come out in the same order, and the list does not jump around between emissions.

`SortOrderTest` (JVM) uses five notes, two of them titled `Apple` (ids 2 and 4):

| Order | Expected ids |
|---|---|
| `NewestFirst` | 5, 4, 3, 2, 1 |
| `ByTitle` (case-insensitive) | **4, 2** (Apple, newer first), 1 banana, 3 cherry, 5 date |
| `PinnedFirst` | 5, 3 (pinned, newest first), then 4, 2, 1 |

`mapsToUiModel` checks the mapping. Note 1 becomes `NoteUi(1, "banana", "yellow", "1 Jan 1970, 00:00", false)`: the second body line is not in the preview, and the zone is UTC in the test. A 60-character body is cut to 40, and an empty body gives an empty preview.

## Section 4 - Relations & Constraints

### Q16 (hands-on) - One notebook, many notes

- `data/Notebook.kt`: `Notebook(id, name)`, `NotebookWithNotes(@Embedded notebook, @Relation(parentColumn = "id", entityColumn = "notebookId") notes)`, and `NotebookDao` with the query below.
  ```kotlin
  @Transaction @Query("SELECT * FROM notebooks ORDER BY name")
  fun observeNotebooksWithNotes(): Flow<List<NotebookWithNotes>>
  ```
- `Note` gets `notebookId: Long?` with `ForeignKey(entity = Notebook::class, parentColumns = ["id"], childColumns = ["notebookId"], onDelete = CASCADE)` and `Index("notebookId")`. The column is nullable, so a note does not have to be in a notebook. When it is set, SQLite checks it.
- The UI is a new **Notebooks** tab (`ui/notebooks/`). It shows each notebook with its notes, has "Add note" per notebook and "Delete notebook" (cascade).

`Q16RelationTest` (device):
```
Q16 notebook: Home: [Groceries]
Q16 notebook: Work: [Report, Meeting]          ("Loose note" has no notebook and is in none)
Q16 FK: notebookId -> notebooks.id on_delete=CASCADE
Q16 index: index_notes_notebookId
Q16 index: index_notes_created_at
```

**Why `@Transaction` is needed:** Room does not use a SQL JOIN for `@Relation`. It runs **two** queries: `SELECT * FROM notebooks`, then `SELECT * FROM notes WHERE notebookId IN (...)`. Without a transaction, another write could land **between** the two. The result would then be inconsistent, for example a notebook whose notes were just moved, or notes of a notebook deleted between the queries. `@Transaction` runs both queries in one transaction, so the result is a consistent snapshot. When I removed `@Transaction`, KSP warned:
```
w: [ksp] .../data/Notebook.kt:41: The return value includes a data class with a @Relation. It is usually desired to annotate
this function with @Transaction to avoid possibility of inconsistent results between the data class and its relations.
``` For a large relation, the second query can also be split into chunks of 999 parameters, which only works safely inside a transaction.

### Q17 (theory) - What a foreign key does, and what it does not

"I defined the foreign key, so Room already prevents bad data and cleans up" is only half true. The **database** does both, and only with the right `onDelete` and with enforcement switched on.

`onDelete` decides what happens to child rows (`notes`) when the parent row (`notebooks`) is deleted:

| Action | When a parent row is deleted |
|---|---|
| `CASCADE` | The child rows are deleted too (all notes of the notebook). |
| `RESTRICT` | The delete of the parent **fails immediately** with a constraint error while children exist, even inside a transaction. |
| `SET_NULL` | The children stay, and their `notebookId` becomes `NULL`. The column must be nullable. |
| `NO_ACTION` (default) | Like `RESTRICT`, but the check happens at the **end of the statement** (or transaction if `deferred = true`). If children still point to a missing parent at that point, it fails. It does **not** silently leave orphans while enforcement is on. |

(`SET_DEFAULT` also exists and sets the column to its default value.) The same choices apply to `onUpdate` when the parent's key changes.

**SQLite needs enforcement switched on.** For backwards compatibility SQLite **ignores** foreign keys unless every connection runs `PRAGMA foreign_keys = ON`. A plain `SQLiteOpenHelper` app that forgets this has foreign keys that are only documentation. Room switches this on for its connections when an entity declares foreign keys, so the constraint really is checked. Q18 shows the exception.

**Room's build warning about a missing index.** Without `Index("notebookId")`, KSP printed:
```
w: [ksp] .../data/Note.kt:23: notebookId column references a foreign key but it is not part of an index. This may trigger
full table scans whenever parent table is modified so you are highly advised to create an index that covers this column.
```
Each time a notebook is deleted or its id changes, SQLite must find the child rows (`SELECT ... FROM notes WHERE notebookId = ?`) to cascade or check. Without an index on the child column that is a **full scan of `notes` for every parent change**, which is slow on big tables. The same index also makes the `@Relation` query fast. Room only warns, because the schema is still valid.

### Q18 (hands-on) - Testing the constraints

`Q18ConstraintsTest` runs on an in-memory database on the device. It uses `assertFailsWith` with the exact type I observed, `android.database.sqlite.SQLiteConstraintException`:

```
Q18 PRAGMA foreign_keys: 1                                   <- Room switched enforcement on
Q18 cascade: notes left after deleting the notebook: 1       <- 3 children deleted, the loose note stays
Q18 unknown notebookId -> android.database.sqlite.SQLiteConstraintException:
    FOREIGN KEY constraint failed (code 787 SQLITE_CONSTRAINT_FOREIGNKEY)
Q18 RESTRICT delete -> android.database.sqlite.SQLiteConstraintException:
    FOREIGN KEY constraint failed (code 1811 SQLITE_CONSTRAINT_TRIGGER)
```

`Note` uses `CASCADE`, so the `RESTRICT` case uses two plain tables (`r_notebook` and `r_note ... ON DELETE RESTRICT`) created with `execSQL` on the **same** Room connection. After the children are removed, the same delete succeeds.

Both failures throw the same exception class, and the SQLite code tells them apart:
- **787** (`SQLITE_CONSTRAINT_FOREIGNKEY`): a child points to a parent that does not exist.
- **1811** (`SQLITE_CONSTRAINT_TRIGGER`): SQLite implements `RESTRICT` as an immediate action that fires before the row is deleted.

### Q19 (hands-on) - `REPLACE` is not an upsert

`NotebookDao` has `insertOrReplace()` (`@Insert(onConflict = REPLACE)`) and `upsert()` (`@Upsert`).
`Q19ReplaceVsUpsertTest` (device) seeds notebook 1 with 3 notes, with `CASCADE` on, then writes the same notebook with a new name:

```
Q19 REPLACE: notes before: 3
Q19 REPLACE: returned row id 1, notes after: 0      <- all notes are gone
Q19 UPSERT:  notes before: 3
Q19 UPSERT:  returned -1, notes after: 3            <- notes kept, name updated
```

The SQL Room generated (`NotebookDao_Impl.kt`):
```
INSERT OR REPLACE INTO `notebooks` (`id`,`name`) VALUES (nullif(?, 0),?)                         -- REPLACE
INSERT INTO `notebooks` (`id`,`name`) VALUES (nullif(?, 0),?)                                    -- @Upsert, step 1
UPDATE `notebooks` SET `id` = ?,`name` = ? WHERE `id` = ?                                        -- @Upsert, step 2 on conflict
```

**Why REPLACE lost data:** SQLite's `OR REPLACE` resolves a primary-key conflict by **deleting** the existing row and then inserting a new one. With `recursive_triggers` off, that internal delete still performs foreign-key actions, so `ON DELETE CASCADE` deleted all 3 notes of the "old" notebook. The row comes back with the same id, but its children are gone, and nobody asked for a delete.

**Why `@Upsert` did not:** it first tries a plain `INSERT`. On a unique or primary-key conflict it catches the error and runs an `UPDATE` of the existing row. The row is never deleted, so no cascade fires and the notes keep their `notebookId`. It returns `-1` when it updated instead of inserting. **Rule:** use `@Upsert` to "insert or update". `REPLACE` is only safe for rows that nothing references.

### Q20 (hands-on) - Many-to-many tags

`data/Tag.kt`:
- **`Tag(tagId, name)`**, with a unique index on `name`.
- **`NoteTagCrossRef(noteId, tagId)`**, table `note_tag`:
  - Composite primary key `["noteId", "tagId"]`, so the same pair cannot be stored twice.
  - `Index("tagId")`. `noteId` is already the first column of the primary-key index, so it needs no index of its own.
  - Two foreign keys with `CASCADE`.
- **`NoteWithTags`** and **`TagWithNotes`** use `@Relation(associateBy = Junction(NoteTagCrossRef::class, ...))`.
- **`TagDao`** has `addTag` with `IGNORE` (tagging twice is not an error), `removeTag`, and `@Transaction` queries in both directions, as `Flow` and as single lookups.

Debug UI: the **Tags** tab (`ui/tags/TagsDebugScreen.kt`). Its **Seed 2 notes + 3 tags** button inserts the combinations inside one `withTransaction`, and the screen lists *tags of each note* and *notes of each tag*.

`Q20ManyToManyTest` (device):
```
Q20 note -> tags: Exam plan -> [work, urgent]
Q20 note -> tags: Shopping -> [urgent, home]
Q20 tag -> notes: home -> [Shopping]
Q20 tag -> notes: urgent -> [Exam plan, Shopping]
Q20 tag -> notes: work -> [Exam plan]
Q20 after deleting 'Shopping': [home=0, urgent=1, work=1]     <- only junction rows cascaded, tags remain
Q20 note_tag index: index_note_tag_tagId
Q20 note_tag index: sqlite_autoindex_note_tag_1               <- the composite primary key (noteId, tagId)
```

## Section 5 - Indexes & Migrations

### Q21 (hands-on) - Does the query planner use the index?

`Q21IndexPlanTest` (device, in-memory database):
- **Seed:** 50,000 notes with `created_at` = 1..50,000, inserted in batches of 1,000 inside one `withTransaction`.
- **Query:** `SELECT * FROM notes WHERE created_at > ?` with `? = 49,750`, the newest 0.5 %, which is 249 rows.
- **Before/after:** first with `index_notes_created_at` dropped, then recreated.
- **Timing:** the median of 15 runs, reading every row.

```
Q21 rows: 50000
Q21 WITHOUT index plan: SCAN TABLE notes
Q21 WITHOUT index median: 16979 µs
Q21 WITH index plan: SEARCH TABLE notes USING INDEX index_notes_created_at (created_at>?)
Q21 WITH index median: 679 µs
```

- **Without the index:** `SCAN TABLE notes` reads all 50,000 rows and tests each one, about **17 ms**.
- **With the index:** `SEARCH ... USING INDEX` jumps to the first `created_at > ?` in the B-tree and reads only the 249 matching rows, about **0.7 ms**, which is **~25× faster**.

The price is a little extra work on every insert or update and some space on disk. An index pays off for columns you filter or sort by. For a query that returns most of the table, the planner may correctly decide to scan anyway.

(The same `EXPLAIN QUERY PLAN ...` can be typed into Database Inspector's query tab on `note_database`. The plan text is identical, because it comes from SQLite itself.)

### Q22 (theory) - Why one renamed column crashes the user's app

**How Room decides it needs a migration.** At compile time Room computes an **identity hash** from the whole schema: tables, columns, types, nullability, keys, indices and foreign keys. The hash goes into the generated `AppDatabase_Impl`. When the database file is opened, Room compares two things:
1. **The version.** SQLite's `user_version` in the file is compared with `@Database(version = N)`. If the file is older, Room looks for a migration path from the old version to `N` (`Migration` objects plus auto-migrations). If there is no path, it throws `IllegalStateException: A migration from X to Y was required but not found`.
2. **The identity hash** stored in `room_master_table`. If the version is the **same** but the hash differs, the schema changed without a version bump, and Room throws: *"Room cannot verify the data integrity. Looks like you've changed schema but forgot to update the version number."* This is the crash of the teammate who renamed one column (slide 26). After a migration runs, Room also **validates** the resulting tables against the expected schema and throws `Migration didn't properly handle ...` if they differ.

**`exportSchema = true` and the schema JSON files.** With `room.schemaLocation` set, Room writes `schemas/<db class>/<version>.json` at every build. The file describes every table and index of that version, plus the identity hash. These files:
- are the **history** of the schema, kept in git;
- let `@AutoMigration` compute the difference between two versions;
- let `MigrationTestHelper` **create a database at an old version** and validate a migration against the new one.

Without them you cannot write auto-migrations or test migrations.

**The three options when the schema changes** (always together with a version bump):

| Option | What it does | Use it when |
|---|---|---|
| `Migration(from, to) { db.execSQL(...) }` | Your own SQL. It keeps user data. | Anything Room cannot infer: data transformations, splitting a column, table rebuilds (Q24, Q25). |
| `@AutoMigration(from, to, spec = ...)` | Room generates the SQL from the two exported schemas. Renames and deletes need a spec (`@RenameColumn`, `@DeleteColumn`, ...) because they are ambiguous. | Added or removed columns and tables, renames with a spec (Q25). |
| `fallbackToDestructiveMigration()` | If no migration path exists, Room **drops all tables and recreates them**. All user data is lost. | **Debug builds only.** |

**Only `fallbackToDestructiveMigration()` is acceptable in a debug build only.** During development the data on your own emulator is throwaway, so wiping it saves time. In production it silently deletes every user's notes on the first update that lacks a migration. There is no crash and no error, just lost data, which is worse than a crash because nobody notices in time. The app should therefore enable it only behind `BuildConfig.DEBUG` (Q25).

### Q23 (hands-on) - Exported schemas, version 1 → 2

`app/build.gradle.kts`:
```kotlin
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
```
`@Database(..., version = 1, exportSchema = true)` → build → `app/schemas/com.example.notes.data.AppDatabase/1.json`, committed on its own (`q23: export Room schema, schemas/1.json`).

Then I added `@ColumnInfo(defaultValue = "NORMAL") val priority: Priority = Priority.NORMAL` to `Note`, bumped to `version = 2` and built → `2.json` (this commit).

`diff -u 1.json 2.json`, every changed line:

| Where | 1.json | 2.json |
|---|---|---|
| `database.version` | `1` | `2` |
| `database.identityHash` | `c089139cf7c59aa0b4bce8123567df52` | `9cf0b83460e5c1cfc1cd9264de9ef00d` |
| `notes.createSql` | `... \`updated_at\` INTEGER, FOREIGN KEY(...)` | `... \`updated_at\` INTEGER, \`priority\` TEXT NOT NULL DEFAULT 'NORMAL', FOREIGN KEY(...)` |
| `notes.fields` | – | **new** `{ "fieldPath": "priority", "columnName": "priority", "affinity": "TEXT", "notNull": true, "defaultValue": "'NORMAL'" }` |
| `setupQueries[1]` | `INSERT OR REPLACE INTO room_master_table ... VALUES(42, 'c089...df52')` | `... VALUES(42, '9cf0...f00d')` |

Nothing else changed: the other tables, the indices and the foreign keys are identical. Note that I wrote `defaultValue = "NORMAL"` and Room quoted it as the SQL literal `'NORMAL'`. The identity hash is the value Room stores in `room_master_table` on the device and compares at startup (Q22).

At this commit there is no migration yet, so an installed v1 database would fail to open with "A migration from 1 to 2 was required but not found". Q24 adds it.

### Q24 (hands-on) - `MIGRATION_1_2` and its test

`data/Migrations.kt`:
```kotlin
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE notes ADD COLUMN priority TEXT NOT NULL DEFAULT 'NORMAL'")
    }
}
```
It is registered in `DatabaseProvider` with `.addMigrations(*ALL_MIGRATIONS)`.

**Test setup:**
- `app/build.gradle.kts` adds `androidTestImplementation(libs.room.testing)` and `sourceSets { getByName("androidTest").assets.srcDir("$projectDir/schemas") }`, so the test can read `1.json` and `2.json`.
- `MigrationTest.migrate1To2_keepsRowsAndFillsDefault` (device):
  1. `helper.createDatabase(testDb, 1)` creates a real v1 file from `1.json`.
  2. It inserts two rows with raw SQL, because the v1 entity classes do not exist any more.
  3. `helper.runMigrationsAndValidate(testDb, 2, true, MIGRATION_1_2)` runs the migration and compares **every** table with `2.json`.
  4. It asserts both rows are there with `priority = 'NORMAL'`.

```
Q24 rows after 1->2: [1 Buy milk NORMAL, 2 Read lecture NORMAL]
OK (1 test)
```

**Breaking the SQL on purpose.**

(a) I forgot `NOT NULL`: `ALTER TABLE notes ADD COLUMN priority TEXT DEFAULT 'NORMAL'`. SQLite ran it without complaint, the rows were even there, but the validation failed:
```
java.lang.IllegalStateException: Migration didn't properly handle:  notes
Expected:
TableInfo { name = 'notes', columns = { ...
        Column { name = 'priority', type = 'TEXT', affinity = '2', notNull = 'true',  primaryKeyPosition = '0', defaultValue = ''NORMAL'' },
Found:
TableInfo { name = 'notes', columns = { ...
        Column { name = 'priority', type = 'TEXT', affinity = '2', notNull = 'false', primaryKeyPosition = '0', defaultValue = ''NORMAL'' },
```

(b) A typo in the column name (`priorty`) produced the same `Migration didn't properly handle: notes`. *Expected* has `priority`, while *Found* has `priorty` and no `priority`.

Without this test, either version would ship. On a user's phone, Room runs the same validation when it opens the database after the migration, so the app would **crash on the first start after the update**. Compare *Expected* with *Found* column by column to see which part of the SQL is wrong.

### Q25 (hands-on) - A rename by `@AutoMigration`, a column removal by table rebuild

**Version 3: rename `body` → `content`** (`AppDatabase`):
```kotlin
@Database(..., version = 4, autoMigrations = [AutoMigration(from = 2, to = 3, spec = AppDatabase.RenameBodyToContent::class)])
...
@RenameColumn(tableName = "notes", fromColumnName = "body", toColumnName = "content")
class RenameBodyToContent : AutoMigrationSpec
```
The entity keeps the Kotlin name `body` and only changes `@ColumnInfo(name = "content")`.

Without the spec, Room cannot know whether `body` was renamed or dropped and a new `content` column added. Those two have very different results for the data.

The generated `AppDatabase_AutoMigration_2_3_Impl` does **not** use `ALTER TABLE ... RENAME COLUMN`. It rebuilds the table:
```
CREATE TABLE IF NOT EXISTS `_new_notes` (... `content` TEXT NOT NULL ...)
INSERT INTO `_new_notes` (`id`,`title`,`content`,...) SELECT `id`,`title`,`body`,... FROM `notes`
DROP TABLE `notes`
ALTER TABLE `_new_notes` RENAME TO `notes`
CREATE INDEX IF NOT EXISTS `index_notes_created_at` ...; CREATE INDEX IF NOT EXISTS `index_notes_notebookId` ...
foreignKeyCheck(connection, "notes")
```

**Version 4: remove `updated_at`.** `MIGRATION_3_4` in `data/Migrations.kt` follows the same recipe by hand:
1. Create `notes_new` (the `CREATE` statement is copied from `4.json`).
2. Copy the remaining columns.
3. Drop `notes`.
4. Rename `notes_new` to `notes`.
5. Recreate both indices.

`DROP COLUMN` only exists from SQLite 3.35 (Android 14+) and refuses indexed or foreign-key columns, so a rebuild is the portable way.

Is the rebuild dangerous for `note_tag`, which references `notes` with `CASCADE`? `DROP TABLE notes` would cascade-delete every tag link **if** foreign keys were enforced. I logged it inside the migration: `Q25 PRAGMA foreign_keys during MIGRATION_3_4 = 0`. Room keeps enforcement off while migrating and switches it on when the database is opened. After the rebuild, the test checks `PRAGMA foreign_key_check`, as the generated auto-migration does.

**`MigrationTest` (device, 7 tests, all green):**
```
Q24 rows after 1->2: [1 Buy milk NORMAL, 2 Read lecture NORMAL]
Q25 2->3 notes: [1 Report draft text, 2 Groceries milk, eggs]                 (validated against 3.json)
Q25 2->3 note_tag rows (must survive the rebuild): [1 1, 2 1]
Q25 3->4 columns: [id, title, content, created_at, pinned, notebookId, priority]   (validated against 4.json)
Q25 3->4 notes: [1 Report draft text 1 1 HIGH, 2 Groceries milk, eggs 0 null NORMAL]
Q25 1->4 notes: [1 From v1 old body NORMAL]                                    (oldest version all the way up)
```

**A device with version-2 data gets the version-4 app:**
```
WITHOUT migrations:
  java.lang.IllegalStateException: A migration from 2 to 4 was required but not found. Please provide the necessary
  Migration path via RoomDatabase.Builder.addMigration(...) or allow for destructive migrations via one of the
  RoomDatabase.Builder.fallbackToDestructiveMigration* functions.        -> the app crashes on every start
with fallbackToDestructiveMigration(dropAllTables = true):
  notes: 0                                                               -> opens, but every note is gone
with addMigrations(*ALL_MIGRATIONS):
  notes: [Report, Groceries]                                             -> the only acceptable result
```

The app uses `addMigrations(MIGRATION_1_2, MIGRATION_3_4)` (2→3 is the auto-migration). `DatabaseProvider` adds `fallbackToDestructiveMigration(dropAllTables = true)` **only when `BuildConfig.DEBUG`**, so a forgotten migration costs a developer their test data, never a user theirs.

## Section 6 - Testing, Offline-first & Capstone

### Q26 (hands-on) - DAO tests on an in-memory database

`app/src/androidTest/.../NoteDaoTest.kt`:
- `@Before createDb()` builds `Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()`. `allowMainThreadQueries()` is fine here: a test-only database, never the app's (Q8).
- `@After closeDb()` closes it.
- JUnit runs `@Before`/`@After` around **every** test, so each test gets its own fresh, empty database. `everyTestStartsWithAnEmptyDatabase` proves it: it always sees `count() == 0`, whatever order the runner picks (the order on the device was random, see below).

`NoteDao` got `@Upsert suspend fun upsert(note: Note): Long` (and `FakeNoteDao` implements it).

| Test | Checks |
|---|---|
| `insertAndRead` | insert, then `getById` and `observeAll().first()` |
| `update` | `update()` returns 1, and title + pinned changed |
| `delete` | `delete()` returns 1, `getById` is null, the other row stays |
| `orderingNewestFirst` | `ORDER BY created_at DESC` with rows inserted out of order |
| `searchWithParameter` | `LIKE '%' \|\| :q \|\| '%'`: 2 hits, a case-insensitive ASCII hit, no hit |
| `upsertInsertsThenUpdates` | first upsert inserts, second returns `-1` and updates, `count()` stays 1 |
| `everyTestStartsWithAnEmptyDatabase` | isolation |

Device run:
```
upsertInsertsThenUpdates, orderingNewestFirst, insertAndRead, delete, update,
everyTestStartsWithAnEmptyDatabase, searchWithParameter
OK (7 tests)
```

### Q27 (hands-on) - Flow re-emission with Turbine

`NoteFlowTest` (device, `app.cash.turbine:turbine:1.2.1`):

| Test | What happens |
|---|---|
| 1 `emitsEmptyListThenTheInsertedNote` | `awaitItem()` == `[]`, insert, `awaitItem()` == `["Buy milk"]` |
| 2 `updatingANoteEmitsANewList` | `["Draft"]`, `update(...)`, `["Final"]` |
| 3 `writingToAnotherTableDoesNotEmit` | current rows, `tagDao().insert(Tag("urgent"))`, a real 500 ms pause, then **`expectNoEvents()`** passes. Control: a write to `notes` emits right away. |
| 3b `customInvalidateFlowEmitsForUnrelatedWrites` | the same tag write against a hand-made flow **does** emit |

```
Q27 Room flow after a write to tags: no emission
Q27 custom invalidate flow after a write to tags: emitted again: [Note]
OK (4 tests)
```

The pause in test 3 has to be real time (`withContext(Dispatchers.Default) { delay(500) }`). Room's invalidation runs on its own executor, and `runTest` would skip a virtual `delay` instantly, so `expectNoEvents()` could pass for the wrong reason.

**Why test 3 behaves differently with a custom `invalidate` approach.** The classic hand-written alternative is one `MutableSharedFlow<Unit>` "something changed" signal that every write method fires, with `invalidations.onStart { emit(Unit) }.map { dao.getAll() }` as the query flow (test 3b). Such a signal does not know **which table** changed. A write to `tags` fires it, and the notes query re-runs and emits an identical list. With that approach, test 3 fails at `expectNoEvents()`. It also misses writes that bypass the repository, such as raw SQL or another DAO.

Room's `InvalidationTracker` is **per table**. Its triggers record which tables were written, and only queries that read those tables (`createFlow(db, false, arrayOf("notes"))`, Q2) re-run. So unrelated writes cost nothing, and any write to `notes`, from any DAO, is noticed.

### Q28 (hands-on) - Repository + ViewModel tests on the JVM

- `data/NoteRepository.kt` wraps `NoteDao`: `observeNotes(query)` (all notes, or `search` when the query is not blank), `add(title, body, notebookId)`, `delete(id): Boolean` and `count()`.
- `NoteViewModel(repository: NoteRepository, ...)` no longer imports anything from Room, and its factory builds `NoteRepository(db.noteDao())`.
- JVM tests use `NoteRepository(FakeNoteDao())`: the **real** repository over the fake DAO.

`app/src/test/.../ui/notes/NoteViewModelTest.kt` calls `Dispatchers.setMain(StandardTestDispatcher())` in `@Before`, before the ViewModel is created, and `resetMain()` in `@After`. A `backgroundScope` collector stands in for the screen, which `WhileSubscribed` needs:

| Test | Checks |
|---|---|
| `loading_startsEmptyThenShowsStoredNotes` | `emptyList()` first (the `stateIn` initial value), then `[New note, Old note]` |
| `adding_insertsAndTheListUpdates` | `addNote("  Third  ")` → 3 rows, `Third` in the list |
| `deleting_removesFromTheList` | `deleteNote(1)` → only `New note` left |
| `validation_rejectsBlankAndTooLong_acceptsTrimmed` | the three rules from Section 3 |
| `search_isDebounced_andFilters` | after 299 ms of virtual time the list is unchanged. After 300 ms it is filtered to `New note`. |

The whole JVM suite runs with `./gradlew test` (no emulator, no phone):
```
BUILD SUCCESSFUL
ConvertersTest 7/7 · NoteValidationTest 3/3 · SortOrderTest 2/2 · NoteViewModelTest 5/5
```
`StandardTestDispatcher` does not run coroutines until the test lets it (`advanceUntilIdle()`, `advanceTimeBy()`). That makes the debounce test deterministic, with no real waiting.

### Q29 (hands-on) - Offline-first GitHub users

`data/users/`:

| Piece | What it is |
|---|---|
| `GitHubUserDto` | the network model (`@SerializedName("avatar_url")`) |
| `GitHubService` | Retrofit 2.9.0 + Gson, `GET users?per_page=10` |
| `UserEntity(id, login, avatarUrl, position)` | the Room cache; `position` keeps the server's order |
| `User` | the UI model |
| `UserDao` | `observeAll(): Flow`, plus `@Transaction suspend fun replaceAll(users) { deleteAll(); insertAll(users) }` |
| `UsersRepository` | `users: Flow<List<User>>` is read **only from Room**. `refresh(): Result<Int>` fetches, then `replaceAll`. Any exception except cancellation becomes `Result.failure` and the cache is untouched. |

The new table makes this **schema version 5**: `AutoMigration(from = 4, to = 5)`, no spec needed for an added table, plus `schemas/.../5.json`. `MigrationTest.autoMigrate4To5_addsUsersTable` and `migrateAll_1ToLatest` (1→5) pass.

The UI is a **Users** tab. It shows the cached list immediately, refreshes in `LaunchedEffect`, and on failure shows "Offline, showing cached users (...)". The manifest got the `INTERNET` permission. A **debug-only** `network_security_config` (`app/src/debug/`) allows cleartext HTTP to `127.0.0.1`/`localhost`, which MockWebServer needs on Android 9+.

`OfflineFirstTest` (device, MockWebServer 4.12.0, a database **file**, so a "launch" means reopening the stored cache):
```
Q29 launch 1: refresh: Success(2)
Q29 launch 1: users from Room: [mojombo, defunkt]                 request: GET /users?per_page=10 HTTP/1.1
Q29 launch 2 (server down): users before refresh: [mojombo, defunkt]
Q29 launch 2 (server down): refresh: java.net.ConnectException: Failed to connect to localhost/127.0.0.1:58613
Q29 launch 2 (server down): users after refresh: [mojombo, defunkt]
Q29 launch 3 (404): refresh: retrofit2.HttpException: HTTP 404 Client Error
Q29 launch 3 (404): users after refresh: [mojombo, defunkt]
Q29 after two refreshes: [pjhyett]        <- refreshReplacesTheWholeTable: old rows replaced, not merged
```

On the phone with the real API, the Users tab shows `Updated: 10 users from GitHub`. Screenshot: `screenshots/q29_users_from_github.png`.

**A real migration failure on my own phone.** The first launch of this build crashed:
```
android.database.sqlite.SQLiteException: no such column: notebookId (code 1 SQLITE_ERROR), while compiling:
INSERT INTO `_new_notes` (`id`,`title`,`content`,`created_at`,`pinned`,`notebookId`,`updated_at`,`priority`) SELECT ... FROM `notes`
```
The phone still had the `note_database` from Q3. Its `user_version` was 1, but it was created **before** notebooks, tags and schema export existed. During Q3–Q22 I kept changing the "version 1" schema without bumping the version, the mistake from Q22. Room believed the file was the exported `1.json`, ran 1→2→3, and the 2→3 rebuild read a column that file never had.

`fallbackToDestructiveMigration` did **not** help. It only applies when **no** migration path exists, not when a migration fails.

Lessons:
1. Bump the version (or wipe dev data) on **every** schema change, even before the first release.
2. Exported schemas are the only definition of "version N" you can trust.

No user ever had this file, so I deleted the dev database (`adb shell run-as com.example.notes rm -f databases/note_database*`) and the app started cleanly.

### Q30 (hands-on) - Capstone: the Notes app

Delivered in this repository. The overview, the **ER diagram** (Mermaid), the schema history and the test table are in [README.md](README.md).

| Requirement | Where |
|---|---|
| Notebooks and notes with cascade | `Notebook`, `Note.notebookId` FK `CASCADE` + index, Notebooks tab (Q16–Q19) |
| Search with debounce | `NoteViewModel`: `debounce(300)` + `flatMapLatest` (Q14) |
| Sort order | `SortOrder` + `combine` + `NoteUi` (Q15) |
| Tags (many-to-many) | `Tag`, `NoteTagCrossRef`, `NoteWithTags` / `TagWithNotes`, Tags tab (Q20) |
| Exported schemas, ≥ 2 migrations with tests | `app/schemas/1..5.json`. 4 migrations (2 manual, 2 auto), 8 tests in `MigrationTest` (Q23–Q25, Q29) |
| In-memory DAO tests | `NoteDaoTest` (Q26) and the per-question tests |
| Turbine tests | `NoteFlowTest` (Q27) |
| JVM ViewModel tests | `NoteViewModelTest`, `NoteValidationTest`, `SortOrderTest`, `ConvertersTest` (Q12, Q15, Q28) |
| README with ER diagram, commit history | `README.md`; one commit per question |

**Final run:**
- `./gradlew test`: **17/17** green.
- `am instrument -e notPackage com.example.notes.ui` on the phone: **37/37** green.
- UI tests on the emulator: **3/3** green.

Screenshots from the phone with demo data (`SeedDemoData`): `screenshots/q30_notes.png`, `q30_notebooks.png`, `q30_tags.png` and `q29_users_from_github.png`.

**Grading self-check (100):**
- **Schema design and relations (20):** 1:N with cascade and index, N:M junction with a composite key, `@Embedded` with prefix, converters, a unique tag name.
- **Queries and Flow correctness (20):** checked return types, per-table invalidation proved with Turbine, debounce measured with the query callback, `@Transaction` on relations, `@Upsert` instead of `REPLACE`.
- **Migrations and their tests (20):** manual, auto with spec, auto without spec, table rebuild, the full chain, missing migration vs. destructive fallback.
- **UI state and architecture (25):**
  - stateless screens, `NoteUi`;
  - ViewModels through factories, `StateFlow` + `WhileSubscribed(5_000)`, `collectAsStateWithLifecycle`;
  - a repository layer, offline-first users;
  - main-thread rules respected.
- **README and commit history (15):** README with ER diagram and run instructions, `NOTES.md` per question, 31 commits, one per question.
