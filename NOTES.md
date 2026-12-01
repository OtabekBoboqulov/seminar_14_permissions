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
