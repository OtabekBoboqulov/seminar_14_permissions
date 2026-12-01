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
