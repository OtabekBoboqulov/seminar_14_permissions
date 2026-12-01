# Seminar 13 - Retrofit (GitHub users)

One-screen Compose app that loads GitHub users from `https://api.github.com` with Retrofit.
Every task of the seminar is one commit (`git log --oneline`).

| File | What it is |
|---|---|
| `app/build.gradle.kts` | retrofit 2.9.0, converter-gson 2.9.0, logging-interceptor 4.10.0, `buildConfig = true` |
| `app/src/main/AndroidManifest.xml` | `INTERNET` permission |
| `data/User.kt` | model, `@SerializedName("avatar_url")` -> `avatarUrl` |
| `data/GitHubService.kt` | `@GET("/users")` with `@Query("per_page")`, `@GET("/users/{login}")` with `@Path` |
| `data/ApiInstance.kt` | the only Retrofit builder, built once `by lazy`, OkHttp client with logging |
| `data/AuthInterceptor.kt` | optional, adds `Authorization: Bearer <fake token>` |
| `data/ApiResult.kt` | sealed `ApiResult` + `safeApiCall` |
| `ui/users/UiState.kt` | sealed `Loading / Success / Error` |
| `ui/users/UsersViewModel.kt` | calls the API in `viewModelScope`, exposes `StateFlow`s, counts failed retries |
| `ui/users/UsersScreen.kt` | `LaunchedEffect` -> `vm.load()`, `LazyColumn(key = id)`, error / retry / Wi-Fi UI |

## Tasks

### 1. Dependencies and permission
Three dependencies and the INTERNET permission were added. Gradle sync passes.

### 2. Model: User
`avatar_url` is mapped to `avatarUrl` with `@SerializedName`. `html_url` and `type` are not in `User`, so Gson ignores them and nothing crashes.
To show the typo case, change the key to `@SerializedName("avatar_urll")`. Gson then finds no key with that name, so after you tap a login the screen shows `avatarUrl = null` and the app does not crash. Then fix it back.
`avatarUrl` is `String?` because Gson does not respect Kotlin null-safety.
The unit test `ParsingTest` checks both cases without using the network.

### 3. Interface: GitHubService
`users()` returns `List<User>` and `user(@Path("login") login)` returns `User`. Both are `suspend` functions.

### 4. Retrofit builder
`baseUrl("https://api.github.com/")` + `GsonConverterFactory`.
If the trailing slash is removed (`"https://api.github.com"`), the app crashes on start with
`java.lang.IllegalArgumentException: baseUrl must end in /: https://api.github.com`, which you can see in Logcat. Then the slash is put back.

### 5. Load users in ViewModel
`LaunchedEffect(Unit) { vm.load() }`. The ViewModel calls the API in `viewModelScope` and fills a `StateFlow`. The screen only collects that StateFlow with `collectAsStateWithLifecycle()` and never calls the API itself. `LazyColumn` uses `key = { it.id }`.
If the INTERNET permission line is removed, the app throws
**`java.lang.SecurityException: Permission denied (missing INTERNET permission?)`**.
It is not an `IOException`, so `safeApiCall` does not catch it and the app crashes. Then the line is put back.

### 6. @Query and @Path
`users(@Query("per_page") perPage)` is called with `PER_PAGE = 5`, so the URL is `/users?per_page=5` and the list has exactly 5 items.
When you tap a login, the app calls `user(login)`, which sends GET `/users/{login}`. The `id` and `avatarUrl` are shown under the login. Tapping it again closes the details.

### 7. UiState
While the call runs, the state is `Loading` and the screen shows `CircularProgressIndicator`. When the call is done, the state is `Success(users)` and the screen shows the list. If the call fails, the state is `Error(message)` and the screen shows the message in red.

### 8. ApiInstance
The ViewModel gets its service with `ApiInstance.createService(GitHubService::class.java)`. Retrofit is built once, inside a `by lazy` block.
Find in Files (Ctrl+Shift+F) for the builder gives exactly one result, in `ApiInstance.kt`.

### 9. Logging
`HttpLoggingInterceptor` is added to the OkHttp client. The level is `BASIC` when `BuildConfig.DEBUG` is true and `NONE` in a release build.
In a debug build, Logcat (filter `okhttp.OkHttpClient`) shows the method and URL (`--> GET https://api.github.com/users?per_page=5`), then the status and time (`<-- 200 https://api.github.com/users?per_page=5 (...ms, unknown-length body)`).
The release build is signed with the debug key only so it can be installed for the demo: *Build Variants* -> `release`. Nothing is logged in release.
Optional part: set `USE_FAKE_AUTH = true` in `ApiInstance`. The level becomes `HEADERS` and Logcat shows `Authorization: Bearer fake-token-123`. GitHub answers **401** to a fake token, so set it back to `false` after the demo.

### 10. Errors and retry
Every call goes through `safeApiCall`, which returns one of the `ApiResult` types:
- Airplane mode on -> `IOException` -> `NetworkError` -> the screen shows "No network" and a **Retry** button.
- The debug button at the top calls `user("no-such-login-xyz")` -> `HttpError(404)` -> the screen shows "Server error: 404".
- Each failed Retry increases n ("Failed retries: n / 3"). When n = 3, Retry is hidden and **Open Wi-Fi settings** is shown (`Settings.ACTION_WIRELESS_SETTINGS`). When you come back from Settings, the app tries again by itself.
- Airplane mode off + Retry -> the list loads and n resets to 0.
- Optional part: set `USE_MOSHI = true` in `ApiInstance`. Only the converter changes, and `GitHubService` stays the same. `User` has both `@SerializedName` and `@Json(name = "avatar_url")`, so it works with either converter.

Note: GitHub allows 60 requests per hour per IP, and the class shares one Wi-Fi network. This is why `per_page` is always 5 and the list is not reloaded after rotation.

## Run tests
```
./gradlew testDebugUnitTest
```
