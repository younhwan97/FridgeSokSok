# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

FridgeSokSok is an Android application for managing fridge inventory and generating recipes. Built with Kotlin and Jetpack Compose, it follows Clean Architecture principles with MVVM presentation layer.

- `compileSdk`/`targetSdk` 36 (Android 16), `minSdk` 26. Current release: versionCode 24 / versionName 1.10 (storage places, public since 15 Dec 2026); versionCode 25 / 1.11 (frozen rule, vegetables and fruits) was uploaded to Play production at 100% and sent for review on 15 Dec 2026 18:10 KST (21 is 1.9, live on Play since 9 Dec 2026; 22 was a 1.9.1 build uploaded on 12 Dec 2026 before Lottie was pinned and replaced by 23); versionCode 26 / 1.12 (in-app update prompt, 바나나 five days and the 실온 preset) was uploaded to Play production at 100% and sent for review on 17 Dec 2026 10:44 KST; versionCode 27 / 1.13 (scan retry and sign-in fixes of 23 Dec, the login screen's line, six bare dictionary names, solid update pill) is built from bc1152f; main carries versionCode 28 / 1.14 since the scan failure screen by picture source, so the upload after that needs 29 or higher. Codes 1–26 are already used on Play, so every upload needs a versionCode above the highest one in Play Console's App bundle explorer, not just above the last one in git.
- Work history and open tasks: `docs/WORKLOG-2026-11-08.md`.

## Build Commands

### Standard Build Tasks
```bash
# Build the project
./gradlew build

# Assemble debug APK
./gradlew assembleDebug

# Assemble release APK
./gradlew assembleRelease

# Clean build artifacts
./gradlew clean
```

### Testing
```bash
# Run all unit tests
./gradlew test

# Run debug unit tests only
./gradlew testDebugUnitTest

# Run instrumented tests (requires connected device/emulator)
# NOTE: uninstalls the app afterwards (login/data on the emulator is lost)
./gradlew connectedDebugAndroidTest

# Instrumented tests while keeping app data
./gradlew assembleDebug assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r com.yh.fridgesoksok.test/androidx.test.runner.AndroidJUnitRunner

# Run all checks (lint + debug/release unit tests)
./gradlew check
```

Test layout:
- Unit tests (`app/src/test`): one test per UseCase (`domain/usecase`), ViewModels with fakes in `data/repository/Fake*Repository.kt` (failure injection: `FakeFoodRepository.shouldFail` / `receiptUploadError`, `FakeUserRepository.channelLoginError`/`reissueError`/`defaultFridgeErrors`), `remote/api` (TokenAuthenticator, RequestHeaderInterceptor), `remote/model` (response parsing from server examples).
- ViewModel tests use `MainDispatcherRule` (StandardTestDispatcher); call `mainDispatcherRule.advance()` to run pending coroutines. One-shot events (SharedFlow) are collected with `backgroundScope.launch(UnconfinedTestDispatcher(testScheduler))` before acting.
- Instrumented tests (`app/src/androidTest`): Room DAO, repository + in-memory Room, Compose components, E2E. `flowWithResource` emits `Loading` first, so await the final result (`first { it !is Resource.Loading }`, see `result()` helper) instead of `.first()`.

### Release / CI
- Release builds run R8 (`isMinifyEnabled` + `isShrinkResources`). Keep rules in `app/proguard-rules.pro`: Gson models in `remote/model` and `local/model/CachedFood` must stay unobfuscated. After changing models or adding reflection-based libraries, run `./gradlew assembleRelease` and smoke-test the release APK (sign with the debug key via apksigner for the emulator).
- Play bundles need `app/src/main/assets/initial.csv`, the offline food-name dictionary (~128k lines `name,hours,categoryId`, UTF-8 with BOM, CRLF). It is git-ignored (since Jul 2025; the copy in git history is older than the one Play ships), so `bundleRelease` stops in `checkFoodDictionary` when it is missing. Get it from the developer, or from the last Play bundle: App bundle explorer → the live version → Downloads → original file, then `unzip <n>.aab base/assets/initial.csv`.
- Dictionary corrections travel as tracked lists, because the dictionary itself is git-ignored: `tools/dictionary/*-corrections.csv` (`name,categoryId,old_hours,new_hours`) and `python3 tools/dictionary/apply_corrections.py`, which changes a row only when its name, category and hours are exactly the old ones (safe to run twice; `--check` exits 1 when something is not applied, `--self-test` checks the script and the lists). Run it on any copy of `initial.csv` before a release bundle; `checkFoodDictionary` stops `bundleRelease` when a row is still at an old value or none of the corrected rows is there. `chilled-2026-12-corrections.csv` (5,391 rows, Dec 2026): names several makers registered had the value of whichever product came first, often a frozen one (고기순대 180 days, 족발 420, 꼬리 1,545, 닭 정육 550); they now carry what a chilled product of that name has (40, 8, 10, 7 days), by the server's receipt rule (SokSokServer `tools/shelf-life/fix_app_dictionary.py` and its README, "Chilled or frozen"). Every correction shortens; names that say 냉동, names only registered frozen or long-life, and names the registry lacks are untouched. 26 rows the rule would have set below one day (도시락, 닭강정: deli products registered in hours) were left as they were.
- Added names (1.13): names the dictionary lacks travel as whole rows in `tools/dictionary/*-names.csv` (`name,hours,categoryId`); `apply_corrections.py` appends a row when no row has that name (a name already there with another value is left alone and reported, exit 1), `--check` counts the ones not added yet, and `checkFoodDictionary` stops `bundleRelease` when one is missing. `added-2026-12-names.csv`: the bare names 만두, 볶음밥, 소시지, 슬라이스치즈, 라면 and 식빵 with the receipt rule's value (40, 180, 365 and 5 days; 만두 1 day and 볶음밥 8 hours chilled, both with 6,480 freezer hours and the preset mark added by hand to `assets/frozen_hours.tsv`, so they arrive as 냉동 with nine months like 김치만두; keep those two lines when `build_frozen_rule.py` rewrites the file). Six lines are under the 30-line re-seed threshold, so `FOOD_DICTIONARY_REVISION` went to 4. `AddedDictionaryNamesTest` reads the list with the app's own line parser (`parseFoodCsvLine`).
- Frozen rule (1.11, product lead's rule of 15 Dec 2026): `frozen-rule-2026-12-corrections.csv` (5,818 rows) is applied after the chilled list (`apply_corrections.py` runs the lists in file-name order, each starting from what the earlier ones leave). It gives every dictionary name the registry also has the receipt rule's value, not only names beyond the chilled limit (순대 30 days → 6; 5,811 rows, only ever shorter and never below a day), and gives 7 Snacks (category 16) rows the first chilled list had shortened the receipt rule's value where that is longer, never above what they had before (all 양갱: 홍삼양갱 60 days → 360, 밤양갱 3 → 180, 흑임자양갱 15 → 360). Which names get longer is the server's call alone (`fix_app_dictionary.pick`, `pick_snack`: since review round 2 of SokSokServer #149 only names mostly registered as 캔디류 or 추잉껌); the builder never goes by the app's category or by a food type, because category 16 also holds 떡, bakery and dried fish and 과자 holds macarons, and going by either gave fresh food a frozen product's date, a food-safety error (콩떡 1 day → 180, 모찌 1 → 362, 황치즈마카롱 30 → 150). So 콩떡 and 모찌 stay at 1 day, 피자바게트 at 2, 초코파이 (first registered as 빵류) at 15 and 약과 and 강정 (과자) at the chilled value. The 7 rows are kept, as the chilled list wrote them, in `chilled-2026-12-snacks.csv` and are not in the chilled list, so no list undoes another; `--self-test` checks that only those rows get longer and pins the fresh ones, as does `DictionaryCorrectionsTest`, and `python3 tools/dictionary/test_build_frozen_rule.py` tests the builder's choice. One odd product does not decide a name (product lead's lone-value rule of 15 Dec 2026, in the server's rule: `fix_app_dictionary.lone_values`; the builder hands `rule.pick` the food types that keep for months, `rule.long_keeping_types`): 고추가루, whose first registration says 2 days among 83 of 180 days and more, gets 360 days (2 by the rule before), 피자소스 180, 구운 노가리 360, 보성녹차 keeps 720, 쌀가루 goes from 365 to 90; deli foods stay short (김치전 5 days, 표고전 7). Held back, in `frozen-rule-2026-12-held.csv` (36 rows): rows of the shelf-stable categories (Beverages, Canned, Sauces, Health, Instant, Noodle, Ingredients) that the rule would still make ten times shorter or more, where the lone-value guard does not apply (스파게티 면 180 days → 10, 돈까스양념 360 → 7, 녹차식용유 730 → 30 with two products only); they keep the live value until the product lead checks them. 4,504 rows where the rule's value is longer than the dictionary's and 46 where it is below a day were left. The list, the held list and `app/src/main/assets/frozen_hours.tsv` are written by `python3 tools/dictionary/build_frozen_rule.py --registry <export> --server <SokSokServer with the frozen rule> --snacks-from chilled-2026-12-snacks.csv`, which imports the server's `tools/shelf-life/fix_app_dictionary.py` (built on 15 Dec 2026 from SokSokServer 12050ce, the lone-value rule on top of PR #149, and the registry export of 14 Dec); run it on a dictionary that carries the chilled list only (a fresh copy from the last Play bundle after `apply_corrections.py` of the chilled list alone), never on one that already has this list. Check both ways agree with `python3 ~/Projects/company/tools/soksok/date-check.py`.
- GitHub Actions (`.github/workflows/ci.yml`) runs `testDebugUnitTest assembleDebug` on pushes to main and PRs with dummy `local.properties`/`google-services.json` and `USE_MOCK_API=true`.
- CI keeps the two Android jars the Robolectric tests need (14 for `@Config(sdk = [34])`, and 15, which Robolectric 4.14.1 loads as well) in its own cache, retries Maven Central and Google's mirror when the cache is empty, and runs Robolectric offline from them. The list is `.github/robolectric-jars.sha512`: update it when the Robolectric version or a test's `@Config(sdk)` changes, or CI fails with `Path is not a file: ...jar`. Local runs still use `~/.m2`.
- OkHttp timeouts: connect 15s, read/write 90s (AI recipe generation and receipt OCR can be slow).

### Linting
```bash
# Run lint on default variant
./gradlew lint

# Run lint and auto-fix safe issues
./gradlew lintFix

# Update lint baseline
./gradlew updateLintBaseline
```

### Development Setup
Requires `local.properties` with API keys:
```properties
KAKAO_API_KEY="key_value"
KAKAO_API_KEY_NO_QUOTES=actual_key
NAVER_CLIENT_ID="client_id"
NAVER_CLIENT_SECRET="secret"
NAVER_CLIENT_APP_NAME="app_name"
# Optional (debug builds only): use the in-memory MockApiService instead of the real server
USE_MOCK_API=true
```

Base URL is defined as `BuildConfig.BASE_URL` in `app/build.gradle.kts`.
`MockApiService` lives in `app/src/debug` (provided via `mockFridgeApiService()`; `app/src/release` has a stub) and `USE_MOCK_API` is forced to `false` for release builds. Guest login works offline with the mock; Kakao/Naver still go through the real SDKs.
Vegetables (18) and fruits (19) are ordinary categories since 1.11: selectable in the filter and edit screens, with their own icons (`vegetables*.png`, `fruits*.png`; drawn in `tools/category-icons/*.svg` and rendered into `drawable-*dpi` by `tools/category-icons/render.sh`, which needs a headless Chrome). `BuildConfig.EXTENDED_CATEGORIES` (default `false`) exposes the remaining newer categories 20–22 (`Type.isExtended`: eggs, alcohol, baby food); turn it on together with the server's `app.categories.extended`. `Type.fromId` always recognizes all of 18–22. `receipts/upload` is called with `categories=18,19` (`common/NewerCategories`, kept in step with `Type.selectable` by `TypeTest`), which makes the server keep those ids on receipt items; a server without that parameter ignores it and sends Others as before.

### App Startup Flow
- `MainActivity.onCreate` drops saved state when restored after process death (`hasBeenCreatedInProcess`), so the app always re-enters through Onboarding before Home APIs run.
- `OnboardingScreen` calls `OnboardingViewModel.start()` / `AppInitializerViewModel.start()` once (not from `init`) and skips when the Activity is finishing (the system can create two MainActivity instances briefly).
- Onboarding: server status → token reissue (no separate validation; reissue failure = invalid session) → default fridge only if not stored → save user → API usage → FCM sync (optional; failure does not block). Login treats FCM sync as optional too.
- Starting window: `Theme.FridgeSokSok` is not translucent (a translucent launcher activity gets no starting window, so nothing showed between the icon tap and the first Compose frame) and its `windowBackground` is `@color/splash_background` (= `CustomPrimaryColor`, the onboarding background). `MainActivity.onCreate` sets the real window's background back to white, because screen transitions (fade/slide) let the window show through. Only `NaverLoginActivity` (invisible trampoline) uses `Theme.FridgeSokSok.Translucent`.
- Login (`LoginViewModel`): Kakao/Naver = SDK → `auth/{provider}` → default fridge → save user → API usage → FCM sync. Guest = `users/create` → **save the tokens at once without `defaultFridgeId`** (`savePendingGuest`) → default fridge → save user → API usage → FCM sync. A stored guest (`accountType` `temp`) with tokens but no `defaultFridgeId` is an unfinished sign-up: tapping the guest button again resumes it at default fridge (`pendingGuest`) and never calls `users/create` a second time, and on the next app start Onboarding finishes it (it fetches the default fridge when none is stored; offline entry needs a `defaultFridgeId`). `isLoginInProgress` (StateFlow) drives `BlockingLoadingOverlay` on `LoginScreen` (66% black scrim and a white 48dp spinner, the same wait as reading a receipt or making a recipe) and drops further taps; it clears on success, failure and Kakao/Naver cancel.
- Logging out of a guest account cannot be undone (nothing signs in to it again), so the logout dialog says the fridge will be lost and its button is red (`AccountViewModel.isGuest`, from `UserModel.isGuest`); Kakao/Naver accounts keep the plain question.
- Login failures are recorded as Crashlytics non-fatals through `common/LoginFailureReporter` (`service/CrashlyticsLoginFailureReporter`, bound in `di/FailureReporterModule`): custom keys `login_step` (`guest_create`, `kakao_sdk`, `naver_sdk`, `server_login`, `default_fridge`, `save_user`, `api_usage`) and `login_status` (HTTP code or `Resource.STATUS_*`, -1 if unknown) only, never tokens, ids, names or server messages; user cancellation is not recorded. Unit tests use `LoginFailureReporter.None` (the constructor default) or a fake.
- Kakao login takes the resumed Activity from `common/ResumedActivityTracker` (registered in `FridgeApplication`): `loginWithKakaoTalk` cannot start from an Application context. It still falls back to `loginWithKakaoAccount` (and to the Application context when no Activity is resumed).
- Login before the food list: `FoodDictionaryLoader` (`@Singleton`, on the `@ApplicationScope`) loads the food dictionary, so it goes on after the splash is gone and runs once however many splashes ask. `onboardingDestination` sends a phone that is not signed in to Login as soon as the server has answered; a signed-in one stays on the splash until the list has finished. After a sign-in `LoginViewModel.success()` sends `login_result` at once, then keeps the spinner until `isFinished` before Home opens. A failed load counts as finished (the user gets in) and is tried again on the next start. Anything new that opens Home must wait for `isFinished` too. `FirstStartScreensTest` (instrumented, no server) runs the real splash and login screens through this.
- `CsvFoodDictionarySeeder` seeds the Room food dictionary from `assets/initial.csv` and deletes existing rows before re-inserting. It checks once per versionCode and reloads when the row count differs by more than 30 or the install's recorded dictionary revision is below `FOOD_DICTIONARY_REVISION` (4 since 1.13; `needsReseed`, `FoodDictionaryReseedTest`). Raise that number whenever values in `initial.csv` change or fewer than 31 rows are added: such a change keeps the row count within the threshold, so without it an updated install keeps the old list.

### In-app update prompt (1.12)
- Google Play In-App Updates (`com.google.android.play:app-update-ktx`), flexible flow only, never immediate. `presentation/update/AppUpdateViewModel`: whenever the home screen is on top (`HomeScreen`, `repeatOnLifecycle(RESUMED)`) it asks Play for a newer version; when there is one and Play's dialog was not shown today (`AppUpdatePromptRepository`, SharedPreferences `app_update`, per install), `updatePrompt` hands the screen the update and the screen opens Play's own dialog with `startUpdate`. The day is used up only when the dialog really opened, so nothing is shown over the recipe wait, the receipt notice or a picked receipt photo being opened, and the camera, upload and edit screens never see it (the home screen is not resumed there). When the download is finished (`updateDownloaded`, from the install listener or found on the next visit) the home screen's Scaffold shows the snackbar `새 버전이 준비됐어요` with the action `다시 시작` (`completeUpdate`), until tapped and hidden during the recipe wait. The shared `Snackbar` (`presentation/common/comp/SnackBar.kt`) draws an action label inside its pill, which is solid `0xFF333333` since 1.13 (it stays until tapped, and the card under it showed through at 80%); it keeps 16dp from the screen's sides everywhere, and 8dp from the button under it on the home and upload screens. Without the Play Store, offline, or installed from elsewhere (debug builds, the emulator) every call fails quietly and nothing is shown. Google's data-safety note for the library: the Play Store itself handles device metadata and the app's version to see whether an update exists; the app sends nothing.
- `AppUpdateViewModelTest` runs Play's `FakeAppUpdateManager` on Robolectric (test-only dependency; `AndroidStepEventDeviceTest` is the only other test using it: the fake decides which update types are allowed by the PendingIntents it builds, which the stub android.jar cannot make).

### Notifications
- Home 🔔 (`presentation/expiry`): `ExpiryAlerts.from(foods)` groups expired / today / within `SOON_DAYS` (3) foods computed from the fridge list (no server notification history exists). `FridgeScreen` reports `foods` to `HomeViewModel.updateFridgeFoods`; `ExpiryAlertSheet` (ModalBottomSheet) opens EditFood on tap. Bell art is `res/drawable/bell.xml` (same 40dp circle style as the AI recipe button `recipe_button.xml`, fork + spoon like the Recipe tab icon).
- FCM: foreground messages are shown by `AppFirebaseMessagingService.onMessageReceived` on channel `"default"` (created in `FridgeApplication`, also set as `default_notification_channel_id` for background messages).

### Server Behavior Notes
- Invalid access token → 401 (handled by `TokenAuthenticator`); invalid/expired refresh token on `auth/refresh` → 400.
- Guest account creation (`users/create`) is rate-limited per IP (429 for 24h). Use Kakao/Naver login or `USE_MOCK_API=true` (debug) when blocked.
- Recipes (`recipes`): besides `recipeContent` (plain text) the server sends the same recipe as structured fields: `description`, `servings`, `cookingTime`, `difficulty`, `cookingMethod`, `ingredients` (`{name, amount, group}`) and `steps` (no numbering). `RecipeResponse.toEntity()` drops blank entries and, when no usable `steps` arrive (older server, malformed response), reads them from `recipeContent` with `common/RecipeContentParser` (sections `[소개]` / `[재료]` / `[조리 순서]` / `[조리 정보]`, or a bare numbered list). `RecipeDetailScreen` shows header + info chips, fridge ingredients, the ingredient list with amounts and numbered steps; with empty `steps` it falls back to the raw text (`RecipeContent`). `ingredientNames`/`ingredientTypes` are only the user's own fridge items the recipe uses.
- Recipe pictures: the server sends `recipeImageUrl` for every recipe, its own photo when it has one and otherwise its dish type's illustration (`https://soksok.io/recipe-images/<type>.webp`, picked by the server from the recipe name). `RecipeListItemImage` and `RecipeImage` load it with Coil; with no address, offline or on a failed load they show the bundled `drawable-nodpi/recipe_image_fallback.webp` (a copy of the server's `etc.webp`, our own drawing). `recipeImageSource` (optional) is the credit for a photo from an outside source; when present the detail screen shows `사진 출처: <source>` under the picture.
- Recipe detail layout (`presentation/recipe_detail`, designer's spec of 9 Dec 2026): sections (header, 냉장고에서 쓴 재료, 재료, 조리 순서) are separated by `RecipeSectionBand` (8dp `surfaceVariant`) and carry their own padding (`RecipeSectionVerticalPadding` 24dp), so the LazyColumn adds no spacing. Headings use `RecipeSectionTitle`; recipe text uses `TextStyle.recipeText(size, lineHeight)` (`comp/RecipeSectionStyle.kt`), which keeps the full line height on every line and wraps Korean between words through the shared `TextStyle.koreanWordWrap()` (`presentation/common/extension/TextStyleExt.kt`: `LineBreak.WordBreak.Phrase`, honoured on API 33+, plus `localeList` ko-KR because Android applies phrase wrapping only to Korean-locale text, so phones set to another language would otherwise split words). `ConfirmDialog`'s message uses it too, so every dialog wraps between words. `TextStyle.koreanBalancedWrap()` (same file) adds `LineBreak.Strategy.Balanced` for a short centred message (the scan-failure line in `UploadScanFailure`), so its lines come out even and no word is left alone on the last one; the shared `Snackbar` uses it as well. On the upload screen the failure line and the messages start their second sentence on a new line (`withSentenceBreak`, applied when shown; strings.xml keeps the plain text). Once the picture's bottom edge has scrolled past the bar's bottom (`isRecipeTopBarShown`: picture gone, or what is left of it shorter than status bar + 60dp; `RecipeTopBarTest`) a 60dp top bar under the status bar fades to the background colour with a 1dp `surfaceVariant` line at its bottom, drawn above the list and below the back button, so no text runs under the clock or the button even while a strip of the picture is left (`RecipeDetailTopBarTest`). A recipe with `hasAddedIngredients` (server field, or an `[추가 재료]` section in the text) shows `RecipeAddedIngredientsNotice` inside the fridge section, and names in `addedIngredients` get a 추가 tag in the 재료 list (`isAddedIngredient`, spaces ignored).
- `receipts/upload` items are either matched (`id` may be negative for fresh food, `shelfLifeHours`, `dateBasis`) or unmatched `{"name","count"}`; see `ReceiptResponse` and `presentation/upload/ReceiptMapper.kt`.
- Receipt scan failures (`presentation/upload`): `UploadViewModel.scanReceipt` keeps the JPEG bytes and the previews of all the scan's pictures until the scan succeeds or the screen is left, so `retryScan()` sends the same pictures again (ignored while `Loading`). `scanFailure` (`ScanFailure` in `UploadState.kt`) is `EMPTY` (200 with no items), `NETWORK` (`Resource.STATUS_NETWORK_ERROR`, `error_network`) or `SERVER` (any other status, `error_server`); `UploadScanFailure` shows a line and buttons in the list area instead of a snackbar. Which ones is decided by `ScanFailure.guide(source)` (`ScanFailureGuide.kt`, `ScanFailureGuideTest`) from where the picture came from: `ReceiptSource` (`CAMERA`, `GALLERY`, `SHARE`) travels with the bitmaps in `SharedViewModel.setReceipt(ReceiptPictures)` (without a bitmap no picture could be opened: `EMPTY`'s line without a scan, a report or a retry; `UploadViewModel.canRetryScan` is true only while the pictures are kept, and `guide` leaves out 다시 시도 without it) and stays in `UploadViewModel.scanSource`, also through a retry. `EMPTY` from the camera: `error_receipt_recognition_failed`, big 다시 찍기 (back to the camera), small 다시 시도. `EMPTY` from anywhere else: `error_picture_recognition_failed`, 다른 사진 올리기 only, which opens the photo picker on the upload screen itself. `NETWORK` / `SERVER`: 다시 시도 whatever the source. `UploadScanFailureScreenTest` (instrumented, no server) taps through them on the real screen. 429 keeps its snackbar (`error_receipt_quota_exceeded`) and offers no retry. Every failed scan is recorded as a Crashlytics non-fatal through `ScanFailureReporter` (custom keys `scan_outcome` = empty / network / http and `scan_http_status` only; never the picture, item names, tokens or user ids). Unit tests start a scan with `scanReceipt(listOf(bytes))` (no `Bitmap` on the JVM) and pass a fake reporter.
- Up to three pictures as one scan (1.14): the photo picker and a share give up to `MAX_SCAN_PICTURES` (3) pictures, sent as that many `file` parts of one `receipts/upload` (`UploadReceiptRequestTest`) and answered as one list; the server must take several parts, because an older one reads the first only. `openPictures` opens them one after another, each of several already at the size it is sent (2000px), and `readyForScan` makes the JPEG and the preview of one before the next and lets the opened bitmap go. More than three (a share, or the document picker of phones without the photo picker): the first three are read. No picture is left out in silence: `ReceiptPictures.isCut` / `notOpened` end in `UploadViewModel.skippedPictures`, which the waiting screen says while the scan runs (`info_pictures_cut`, `info_pictures_not_opened`; a snackbar would lie under its scrim); when none opens, the failure line is the only word. The card above the list says how many originals there are, and `UploadReceiptPreviewDialog` shows them side by side (swipe, `1 / 3`; while a picture is enlarged a finger moves the picture). The add menu says `한 번에 3장까지` under the upload row while scans are left. Tests: `OpenPicturesTest`, `ScanSeveralPicturesTest`, `SharedPictureScreensTest`, `UploadScanFailureScreenTest`.
- Scan notice (`dialog_receipt_notice`, `HomeViewModel.requestReceiptScan`): before the first scan, by camera or gallery, a dialog says what the picture is sent to and what to keep out of it (receipts and online order screens). Confirming stores it and goes on; cancelling opens nothing and it is shown next time. `LocalUserDataSourceImpl` keeps one key per text (`receiptOrOrderNoticeSeen`; the first text's was `receiptNoticeSeen`), not removed on sign-out: when the text changes in what it tells people, give it a new key so everyone sees it once more. Every way of starting a scan asks `GetReceiptNoticeSeenUseCase`, never the key itself. `ReceiptNoticeStoredTest` runs it against real SharedPreferences, `ScanWordsTest` pins the words. `ConfirmDialog`'s message scrolls when it does not fit, with the title and buttons in place. The add menu (`FloatingActionMenus`) is as wide as its longest label needs on one line, at least 186dp, and as high as its rows need, each at least 48dp (`FloatingActionMenusTest`, 360dp at font 100%, 130% and 200%).
- Dates from the arrival day (1.14): an order screen's items carry `receivedOn` (yyyy-MM-dd; none on a paper receipt, whose list reads as before), and `toUploadFoods` counts their shelf life from that day instead of today (a day after today is ignored). `FoodModel` keeps `arrivalDate`, `startDate` (the day counted from, null = `createdAt`), `isDateCounted` / `isOriginalDateCounted` and `seenDate`, all screen only and never sent; `createdAt` stays today, because it is saved as the day added. When any food on the list has an arrival day, `UploadCountStart` shows one choice above the list, 도착일(12/20)부터 (도착일부터 with several days) or 오늘부터: `UploadViewModel.countsFromArrival` covers the whole list and later scans, and `FoodModel.countedFrom` (`presentation/model/FoodStartDay.kt`) moves every counted date, and the one kept for the first storage, by the days between the two starts. It leaves alone a date the user set (`changeExpiryDate`) and the placeholder of an item without a shelf life; a new name or count protects nothing, and a picked suggestion counts from the same start day. `withStorage` counts from `startDate` too. A counted date already past is shown as it is with `· 날짜 확인` and holds the 추가 button (`needsPastDateLook`, `holdsSaving`) until the food went through the edit screen, where the user may keep it (`seenDate`). The hold is worked out from the date, not stored, so a storage change and back cannot drop it. For these foods `withStorage` shows a recomputed date even when it is past. On the edit screen a storage change that gives an order's food a past date shows `storage_date_past_notice` (`isPastAfterStorageChange`; `storage_date_check_notice` says the date stayed, so it is only for a kept date). A tap on a card's picture, name or date opens the edit screen, and the date line's last two words never break apart (`keepLastWordsTogether`; `UploadItemTest`). One message per scan: `error_expiry_input_required` before `error_expiry_date_check_required`; changing the choice shows none. Tests: `FoodStartDayTest`, `ReceiptMapperTest`, `UploadViewModelTest`, `UploadCountStartScreenTest` (instrumented, no server).
- Dates from a similar product (1.14): `dateStandIn` (missing counts as false) travels from `ReceiptResponse` to `FoodModel` for a food with a shelf life, and the list then shows `upload_expiry_stand_in` (비슷한 식품 기준 … · 포장 확인) in place of the plain and the 소비기한 최대 line. '소비기한 입력 필요' and '날짜 확인' come before it. 포장 확인 must never be cut off, so this line has no line limit (`UploadItemTest`, up to font 200%). It goes once the food went through the edit screen, like the label check.
- Chilled time of a food the server puts in the freezer (1.14): `chilledShelfLifeHours` is kept apart from `shelfLifeHours`, because it is for 냉장 only: `withStorage` uses it for a move to 냉장 (also by way of 실온), counted from the same start day, and 냉동 → 실온 keeps the date and asks for the check. A chilled date already past follows the usual rule: not used on a paper receipt, shown with the hold on an order. A new name or a picked suggestion drops it. Tests: `FoodStartDayTest`, `ReceiptMapperTest`, `EditFoodViewModelTest`.
- The date on a fridge card (`FoodExpiryDate`) stands beside its label, or whole on the second line when both do not fit; when that line is too narrow as well (from about font 180%) it wraps rather than lose its end. The count's box grows with its text (at least 34dp high). `FoodListItemTest` draws the card at 135dp, its width on a 360dp phone, up to font 200%.
- Share into the app (1.14, `presentation/share`): other apps can share pictures (`ACTION_SEND` and `ACTION_SEND_MULTIPLE`, `image/*`). `ShareActivity` (invisible, exported, empty task affinity, out of the recent apps list) takes them, `SharedPictureInbox` opens them at once and holds them in memory only, and the app's existing task is brought to the front as it is (`AppTask.moveToFront`), or started like its icon does. `MainActivity` never holds the share, so a rotation, a restore after process death or the recent apps list cannot send it again, and its launch mode stays as the Kakao and Naver sign-in need it (`ShareManifestTest`). `ShareActivity` stays behind the app until all pictures are open, because the right to read the addresses ends with it. Only `content://` addresses of other apps' providers are read (`sharedPictureAddresses`, `isOwnProvider`; `SharedPictureAddressTest`), and nothing else in the intent; one that must not be read counts as a picture that did not open. `SharedPictureEffect` on the home and upload screens takes the picture: scans left (asked from the server for up to 3 s, else the stored count; none left shows `quota_used_up`), then the scan notice through `GetReceiptNoticeSeenUseCase`, then the gallery's path with `ReceiptSource.SHARE`. On the upload screen it is a further scan added to the list. It waits during the splash, login, a running scan, save or recipe, and while the edit screen is open; the recipe detail and camera screens close for it. It is let go when the notice is cancelled, when the user goes back from login or the app is closed, when a later share arrives, or after ten minutes; only the inbox holds it (`SharedPictureViewModel` refers to it weakly). `ShareActivityTest` checks that a re-created or reopened `ShareActivity` takes nothing. `UploadScreen` and `HomeScreen` take the activity-scoped `SharedPictureViewModel` as a parameter; tests build one with `sharedPictures()` (androidTest). Activities get the inbox through `SharedPictureEntryPoint`: field injection there fails with this Hilt version (Kotlin metadata).
- Opening a picture (`uriToBitmap`): any failure, `OutOfMemoryError` included, is null, and so is a picture with too many pixels, known before decoding (`hasTooManyPixels`: over 210 million for JPEG and HEIF, over 50 million for other kinds; `PicturePixelLimitTest`); before Android 9 the size is read first and only as many pixels as needed (`sampledBitmap`, `OpenPictureTest`), from one reading of the address of at most 64 MB (`readOnce`), because another app may answer differently the second time.
- Camera permission: when the request is denied, `rememberCameraLauncher` shows `ConfirmDialog` (`dialog_camera_permission`) with a button to the app's settings page (`launchAppSettings`), like the notification permission dialog in `AccountScreen`.
- Storage places (1.10): every food has a `storage`, 냉장 / 냉동 / 실온 (`domain/model/Storage`, the server's own words). `foods` answers carry it (a server before 14 Dec 2026 or a food saved without one → 냉장), `FoodAddRequest` and `updateFood` (query `storage`) send it, and the offline cache keeps it (old cache files read as 냉장). Receipt items are preset from the receipt's `storage` (or 냉동 in the name) and keep `shelfLifeHours` / `frozenShelfLifeHours` in `FoodModel`; picked suggestions keep the fresh-food table's freezer time (`LocalFood.frozenHours`), and a saved food opened in the edit screen looks its hours up by exact name (spaces ignored). `FoodModel.withStorage` recomputes the date from the day the food was added only when it crosses the freezer and the time for the new storage is known; otherwise (packaged products, unknown names, 냉장 ↔ 실온) the date stays for the user to set. A date kept that way sets `needsDateCheck` (screen only, never saved), because a frozen product moved to the fridge would otherwise keep its months-long freezer date unnoticed: the receipt card then reads `소비기한 <date> · 날짜 확인` in the error colour and the edit screen shows `storage_date_check_notice` under the date; a recomputed date, a picked suggestion or a date the user sets (`changeExpiryDate`) clears it. A food that starts in the freezer with one known time (a receipt item frozen only by its name, a saved packaged product whose dictionary entry has no freezer time, a packaged product picked from the suggestions while 냉동 is chosen) keeps that time as its freezer time only: it is never used as a fridge time, so moving it out keeps the date and asks for the check. A recomputed date that is already past (a fresh food thawed weeks after it was added) is not used either: the date stays and the check is asked, because a past date would show the food as expired and the server deletes expired foods for users with auto-delete on. A receipt item that comes back from the edit screen drops the check with the other two notices. Typing a new name drops the old hours. `StorageSelector` (`presentation/common/comp`) is the 냉장/냉동/실온 switch on receipt cards and in the edit screen (drawn by `ChoiceSelector`, which the choice of the start day uses too); fridge cards show a 냉동 or 실온 badge top-right, in the slot the recipe-select tick box uses (so it is hidden in that mode; beside the D-day badge it does not fit a 360dp phone), and the 냉동 filter shows foods kept in the freezer plus foods of the older 냉동 category 7 (`matchesType`). The 17:00 alerts still come from the server's dates.
- Suggested storage (1.11): `suggestedStorage` is the storage the app set for a food before the user chose: a receipt item's preset (not for an item with no shelf-life entry, where 냉장 is only the default) or 냉동 for a picked suggestion whose name says so. It is sent with `FoodAddRequest`, stored by the server (`suggested_storage`, never changed afterwards, null from older servers) and kept in the offline cache. The edit screen always shows it under the selector (`SuggestedStorageText`, `추천 보관: 냉장`); a receipt card shows it once another storage is picked. A food not saved yet drops it when a new name is typed; a saved food keeps the one it was saved with. The date check (`needsDateCheck`) shows only while the storage differs from the first one on that screen: `FoodModel.originalStorage` / `originalExpiryDate` (screen only) remember the storage and date before the first change, and `withStorage` back to that storage restores the date and drops the check, also when the user set a date in between. For a scanned item the first storage is the suggested one; for a saved food it is the storage it was saved with (its date belongs to that one), so a food saved in the freezer and moved to its suggested 냉장 still asks for the check when its date cannot be recomputed.

### Troubleshooting
- Shared debug signing key: put the team's `keystore/debug.keystore` (git-ignored because the repo is public; pass it privately) at the repo root and debug builds sign with it, so the Kakao key hash is the same on every PC. Without it the PC's `~/.android/debug.keystore` is used.
- Kakao login: `KOE008` = wrong key type (use the **Native app key**, 32 hex chars), `KOE101` = key does not exist (e.g. a key hash pasted as the app key), `Android keyHash validation failed` = register the debug/release key hash in the Kakao console (each PC's `~/.android/debug.keystore` differs; get it with `Utility.getKeyHash(context)` or `./gradlew signingReport` + Base64).
- Kakao friend picker: the app uses Kakao for sign-in only, but `v2-all` brings the picker's `FullPickerActivity` and `PopupPickerActivity`, which crash with `IllegalStateException: Picker is not set` when started without `PickerClient`'s settings (Crashlytics, 1.8 (20), 15 Nov 2026; reproduced by starting one directly with `adb shell su 0 am start -n`). `AndroidManifest.xml` removes both (`tools:node="remove"`), pinned by `KakaoPickerManifestTest` and the instrumented `KakaoPickerActivitiesTest`. Remove those two lines before ever using `PickerClient`.
- Other unused parts of the Kakao bundle: the manifest also removes `CertServiceHandlerActivity` and keeps plain http off (`usesCleartextTraffic="false"` with `tools:replace`, because a library's manifest turns it on), pinned by `KakaoBundleManifestTest` and the instrumented `KakaoBundleInstalledTest`. Every address the app loads must be https.
- Android Studio "Missing Android platform(s)": Studio's global SDK location must point to the same SDK as `local.properties` `sdk.dir`; do not click "Install missing platform" into a different SDK path.
- Avoid drag-and-drop moves in the Project view: moving a package folder outside `src/main/java` breaks KSP/Hilt with `error.NonExistentClass`.

## Architecture Overview

### Layered Clean Architecture

The codebase follows **Clean Architecture with MVVM** pattern across 4 main layers:

```
presentation/ → domain/ → data/ → (remote/ + local/)
```

#### **Presentation Layer** (`presentation/`)
- **Pattern**: MVVM with Jetpack Compose
- **Structure**: Each feature has dedicated folder with Screen, ViewModel, State, and Components
- **State Management**: StateFlow for observable state, SharedFlow for one-time events/triggers
- **Key Files**:
  - `Screen.kt` - Sealed class navigation routes
  - `SharedViewModel.kt` - Activity-scoped ViewModel (pictures to scan: Camera→Upload, selected recipe: Recipe→RecipeDetail)
  - `HomeViewModel.kt` - Event coordinator for tab operations using SharedFlows

#### **Domain Layer** (`domain/`)
- Pure Kotlin domain models: `Food`, `Recipe`, `User`, `Fridge`, `Token`, `UserSetting`
- Repository interfaces defining data contracts
- Use cases follow operator pattern with `invoke()` method
- Example: `CreateRecipeUseCase`, `GetFoodsUseCase`, `UpdateFoodUseCase`

#### **Data Layer** (`data/`)
- Repository implementations bridge domain and data sources
- Entity models (e.g., `FoodEntity`) with bidirectional mapping: `toDomain()` and `toEntity()`
- Repository methods return `Flow<Resource<T>>` for reactive async handling (exception: synchronous local reads such as `UserRepository.loadUser()`, `getLocalUserFcmToken()`, `getLocalApiUsage()`)
- Helper: `flowWithResource { }` wraps operations with Loading/Success/Error states. `Resource.Error.status` is the HTTP code, `Resource.STATUS_NETWORK_ERROR` (IOException), `Resource.STATUS_CANCELLED` (`UserCancelledException`, e.g. social login cancelled), or null; `CancellationException` is rethrown

#### **Remote Layer** (`remote/`)
- Retrofit API services: `FridgeApiService`, `KakaoApiService`, `NaverApiService`
- RemoteDataSource implementations transform API responses to entities
- RemoteDataSource implementations wrap calls with `apiCall(TAG, name, input) { ... }` and `CommonResponse.requireData(name)` (`remote/impl/ApiCall.kt`). Never pass tokens as `input`.
- Networking (`remote/di/NetworkModule.kt`):
  - `RequestHeaderInterceptor` - Adds `Bearer` header from `LocalUserDataSource` (refresh token for `auth/` URLs, access token otherwise)
  - `TokenAuthenticator` - On 401, reissues tokens via `AuthApiService` (separate OkHttpClient to avoid DI cycle), saves them, and retries once. If the refresh token is rejected (400/401/403), clears tokens and emits `SessionEvents.expired`; `MainActivity` then navigates to Login
  - `AuthTokenLock` - Serializes `auth/` API calls and token refresh; rotated tokens from `auth/refresh` are saved inside the lock by `RequestHeaderInterceptor`
  - `HttpLoggingInterceptor` - BODY level in debug only, `Authorization` header redacted

#### **Local Layer** (`local/`)
- Room database with `FoodDao` (local food dictionary for search suggestions, seeded from `initial.csv`)
- User info, tokens and API usage are stored in SharedPreferences (`user_info`) via `LocalUserDataSourceImpl`. Access/refresh tokens are encrypted with an Android Keystore AES/GCM key (`local/security/TokenCipher.kt`, stored as `enc1:...`); legacy plaintext tokens are re-encrypted on the next `loadUser()`
- Item-name suggestions (`LocalFoodDataSourceImpl.searchFoods`) follow the server's receipt lookup (`ShelfLifeMatcher`) so a picked suggestion gets the same shelf life as a scanned item: the fresh-food table `assets/fresh_foods.tsv` (`local/freshfood/FreshFoodCatalog`) comes first and its value replaces the Room dictionary's for the same name (spaces and quantities ignored; a name with 냉동 gets the freezer time), then Room rows; vegetables (18) and fruits (19) keep their category and 20–22 are sent as their older category unless `EXTENDED_CATEGORIES`. The asset is a copy of SokSokServer's `src/main/resources/shelf-life/fresh_foods.tsv`; regenerate it when that file changes: `awk -F'\t' 'BEGIN{OFS="\t"}{print $2,$5,$7,$10,$6}' <SokSokServer>/src/main/resources/shelf-life/fresh_foods.tsv > app/src/main/assets/fresh_foods.tsv` (the fifth column is the server's `storage`, since 1.12; copied from SokSokServer dev 838020e, where 바나나 is 실온 for 120 hours). The ten foods the server keeps at 실온 (감자, 고구마, 양파, 적양파, 마늘, 통마늘, 단호박, 늙은호박, 토란, 바나나) are marked `roomTemperature` on the suggestion, and picking one presets 실온 with `추천 보관: 실온` (`EditFoodViewModel.selectSuggestion`), as 냉동 is preset for the usually-frozen names; a name that says 냉동 goes to the freezer instead, and the user can change it. The table is read from assets at the first search, so a change to it needs no `FOOD_DICTIONARY_REVISION` bump. Receipt items and picked suggestions both compute the date with `shelfLifeExpiryDate` (hours counted from today 00:00).
- Freezer times of dictionary names (1.11, `local/freshfood/FrozenFoodTimes`): `assets/frozen_hours.tsv` (name without spaces, TAB, hours, TAB, `1` when preset; 8,368 names) holds the registry's frozen value of each dictionary name that has one (the server's `ShelfLifeMatcher.frozenValue`: lower quartile of the products labelled frozen, else of those beyond the chilled limit whose text names no storage) where it is longer than the dictionary value, so `searchFoods` gives such a row a `frozenHours` and the storage switch moves the date for picked suggestions and saved foods (김치만두 5 days ↔ 270 days, 치즈떡 1 day ↔ 360). `assets/usually_frozen.tsv` is a copy of the server's `src/main/resources/shelf-life/usually_frozen.tsv`, the hand-kept list of name endings nearly always sold frozen (만두 but not 찐만두/손만두, 교자, 볶음밥, 돈까스, 돈가스, 너겟, 핫도그, 감자튀김, 피자, 치즈스틱, 탕수육; adding one is the product lead's call, in both repositories; copy the file again when the server's changes). A dictionary name is `usuallyFrozen` when it ends that way (quantities, spaces and bracketed notes ignored, as the server's `UsuallyFrozen.matches`), does not say 냉장 and is marked preset in `frozen_hours.tsv` (1,139 names: the freezer value comes from products labelled frozen or is three months or more, the server's evidence for a preset); a picked suggestion then arrives as 냉동 with the freezer time and `추천 보관: 냉동`, also when a saved food is being edited, and one tap to 냉장 gives the dictionary's chilled date. A food in the freezer whose freezer time equals the dictionary value (비비고 왕교자, only registered frozen) has a freezer time only, so moving it out keeps the date and asks for the check. Fresh-table names and names that say 냉동 are not touched by it.
- Last fetched fridge food list is cached as JSON in `filesDir/food_cache` (`LocalFoodCacheDataSource`). `FoodRepository.getFoods` returns it as `Resource.Error.data` on `STATUS_NETWORK_ERROR`; cleared on logout/withdraw. Onboarding enters Home offline on network errors when a session with `defaultFridgeId` is stored, otherwise shows the retry screen (never the login screen for network errors)
- LocalDataSource implementations for database queries
- Room entities (e.g., `FoodLocal`)

### Data Flow Pattern

All data flows follow this structure:

```kotlin
Screen (Compose UI)
  ↓ collects StateFlow
ViewModel
  ↓ launches in viewModelScope
UseCase.invoke()
  ↓ delegates to
Repository (Flow<Resource<T>>)
  ↓ calls
RemoteDataSource / LocalDataSource
  ↓ transforms
ApiResponse → Entity → Domain Model → Presentation Model
```

### Entity Mapping (3-tier model system)

```
Remote/Local Models (FoodResponse/FoodLocal)
  ↓ toEntity()
Entity Models (FoodEntity)
  ↓ toDomain()
Domain Models (Food)
  ↓ toPresentation()
Presentation Models (FoodModel)
```

### Resource Pattern

All async operations are wrapped in a sealed `Resource<T>` class:

```kotlin
sealed class Resource<T> {
    class Success<T>(data: T)
    class Error<T>(message: String, data: T?, status: Int?)
    class Loading<T>(data: T?)
}
```

Found in: `common/Resource.kt`

## Key Architectural Patterns

### State Management
- **Screen State**: Each ViewModel manages its own StateFlows (e.g., `_foods`, `_recipes`)
- **Cross-Screen Communication**: Use SharedFlow triggers instead of shared mutable state
  - Example in `HomeViewModel`: `_selectAllTrigger`, `_generateRecipeTrigger`
  - Subscribing Screens collect triggers (`LaunchedEffect`) and report results back via callbacks
- **Navigation Data**: Objects that cannot be route args (Bitmap, RecipeModel) are passed via `SharedViewModel`
- **Activity-Scoped State**: `SharedViewModel` holds the pictures to scan, selected recipe, and exposes the session-expired event

### Cross-Screen Trigger Pattern
Shared ViewModels were intentionally removed in favor of trigger-based communication:
- Recipe creation no longer relies on `SharedViewModel`
- Select/deselect operations use SharedFlow triggers
- Pattern: Pub-Sub via SharedFlow instead of shared ViewModel reference

**Example Pattern**:
```kotlin
// In coordinator ViewModel
private val _actionTrigger = MutableSharedFlow<Unit>()
val actionTrigger = _actionTrigger.asSharedFlow()

fun triggerAction() {
    viewModelScope.launch { _actionTrigger.emit(Unit) }
}

// In subscriber Screen (ViewModels stay independent; the Screen wires them)
LaunchedEffect(Unit) {
    homeViewModel.actionTrigger.collect {
        viewModel.performAction { state -> homeViewModel.updateState(state) }
    }
}
```

Found in: `presentation/fridge/FridgeScreen.kt` (subscribes to `HomeViewModel` triggers)

### Duplicate Request Prevention
Use synchronized set to prevent duplicate in-flight operations:

```kotlin
private val _pendingActions = Collections.synchronizedSet(mutableSetOf<String>())

private fun executeSingleAction(id: String, block: () -> Flow<Resource<*>>) {
    if (!_pendingActions.add(id)) return  // Skip if already pending
    block().onEach {
        if (it !is Resource.Loading) _pendingActions.remove(id)
    }.launchIn(viewModelScope)
}
```

Found in: `presentation/fridge/FridgeViewModel.kt`

### Dependency Injection (Hilt)
- **Modules**: Separate modules for repositories, remote sources, local sources
- **Binding Pattern**: Abstract modules with `@Binds` and `@Singleton`
- **Scopes**: Singleton (data layer), ViewModelScoped (ViewModels), ActivityRetainedScoped (SharedViewModel)

Example:
```kotlin
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindFoodRepository(repo: FoodRepositoryImpl): FoodRepository
}
```

## Navigation Structure

Defined in `presentation/Screen.kt` as sealed class:

```
OnboardingScreen → LoginScreen → HomeScreen
                                     ├─ FridgeTab
                                     ├─ RecipeTab
                                     └─ AccountTab

Cross-app navigation:
- CameraScreen → UploadScreen → EditFoodScreen
- EditFoodScreen's form (`edit_food/comp/EditFoodContent`) scrolls (`verticalScroll`), so the 수량 stepper stays reachable above the bottom button on short phones or with a larger display size (`EditFoodContentScrollTest`). A configuration change (dark mode, rotation, font size) re-runs the screen's `LaunchedEffect` with nothing left in the previous entry's `savedStateHandle`; `EditFoodViewModel.initializeFood` therefore keeps a food it already holds, so an open 변경하기 screen is not reset to a blank 식품 추가하기 form.
- EditFoodScreen shows `삭제` at the top right for a saved food only (`onDeleteClick` is null while adding one). It asks with the fridge list's dialog, and a delete that succeeds goes back to Home through `foodSaved`, as saving does; Home reloads the list.
- RecipeTab → RecipeDetailScreen
```

**Navigation Hierarchy**:
1. Main NavHost (MainActivity) - Top-level routes
2. Home Nested NavHost (HomeNavGraph) - 3 bottom tabs
3. Main NavHost - Cross-feature navigation

## File Location Conventions

When working with features, follow these patterns:

### Adding a New Screen/Feature
1. Create folder in `presentation/` (e.g., `presentation/my_feature/`)
2. Add files:
   - `MyFeatureScreen.kt` - Composable UI
   - `MyFeatureViewModel.kt` - State management
   - `MyFeatureState.kt` - State sealed classes (if needed)
   - `components/` - Reusable composables (if needed)

### Adding Business Logic
1. Create domain model in `domain/model/MyModel.kt`
2. Create repository interface in `domain/repository/MyRepository.kt`
3. Create use case in `domain/usecase/MyUseCase.kt`
4. Implement repository in `data/impl/MyRepositoryImpl.kt`
5. Create entity in `data/model/MyEntity.kt` with mapping functions

### Adding API Integration
1. Add API service in `remote/api/MyApiService.kt` (Retrofit interface)
2. Create response models in `remote/model/MyResponse.kt`
3. Implement data source in `remote/impl/RemoteMyDataSourceImpl.kt`
4. Create data source interface in `data/remote/RemoteMyDataSource.kt`
5. Add DI binding in `remote/di/RemoteDataSourceModule.kt`

### Adding Local Storage
1. Create Room entity in `local/model/MyLocal.kt`
2. Add DAO in `local/room/MyDao.kt`
3. Update `local/room/AppDatabase.kt` to include new DAO
4. Implement data source in `local/impl/LocalMyDataSourceImpl.kt`
5. Create data source interface in `data/local/LocalMyDataSource.kt`
6. Add DI binding in `local/di/LocalDataSourceModule.kt`

## Code Modification Guidelines

### When Modifying ViewModels
- All on-screen text lives in `res/values/strings.xml` (`stringResource` in composables; `Type.label` / `Screen.label` are `@StringRes` ids). Lint exceptions are in `app/lint.xml`.
- Show user-facing messages from `StringResources` (IDs of `res/values/strings.xml`; ViewModels emit `@StringRes Int`, screens call `context.getString` / `stringResource`), never raw `Resource.Error.message` (e.g. `loginErrorMessage(status)` in `LoginViewModel`). Do not log tokens (including FCM tokens) or whole user models.
- Background work that must outlive a screen/service uses the Hilt `@ApplicationScope` CoroutineScope (`di/CoroutineModule.kt`).
- Use private mutable backing properties: `private val _state = MutableStateFlow(...)`
- Expose immutable public properties: `val state = _state.asStateFlow()`
- For cross-component events, prefer SharedFlow triggers over shared ViewModels
- Always launch coroutines in `viewModelScope`
- Wrap repository calls with Resource handling

### When Modifying Repositories
- Methods return `Flow<Resource<T>>` (only synchronous local reads are exempt, see Data Layer)
- Use `flowWithResource { }` helper to wrap data source calls
- Implement both interface (in domain) and implementation (in data)
- Add DI binding in `data/di/RepositoryModule.kt`

### When Modifying Data Models
- Add mapping extensions: `fun FooResponse.toEntity()`, `fun FooEntity.toDomain()`
- For Parcelize models (navigation args), use `@Parcelize` annotation
- Keep domain models pure Kotlin (no Android dependencies, e.g. receipt images are passed as JPEG `ByteArray`, converted in presentation via `Bitmap.toResizedJpegBytes()`)
- Entity models can have Android/Gson dependencies

### When Modifying Navigation
- Update `Screen.kt` sealed class with new routes
- Add navigation arguments to `Screen` constructor if needed
- Use `savedStateHandle` in ViewModel to retrieve simple navigation arguments; use `SharedViewModel` only for objects that cannot be serialized into routes
- Update `MainActivity.kt` or `HomeNavGraph.kt` based on hierarchy level

## Step events (pre-sign-up measurement)

The app sends five fixed events to our own server, `POST {BASE_URL}events` (`https://soksok.io/api/events`), so we can count what happens before sign-up (legal's verdict of 23 Dec 2026, `company/notes/legal-soksok-presignup-measurement-2026-12-23.md`, sections 3 and 7). Firebase Analytics stays off: the two manifest flags and the three removed ad-ID permissions must stay (`StepEventManifestTest`).

| Event | Sent from | Own keys |
|-------|-----------|----------|
| `app_open` | `OnboardingViewModel.start()` (once per first screen, before the server check) | `has_user` |
| `start_check` | `OnboardingViewModel.checkServerStatus()` when `GET /api/status` ends, also on retry | `result` (ok, fail, offline), `status` |
| `login_shown` | `LoginScreen`'s `LaunchedEffect(Unit)` → `LoginViewModel.onLoginShown()` | none |
| `login_tap` | `LoginViewModel.createUserOnChannel()` once an attempt starts (a tap ignored while one is running sends nothing) | `channel` (kakao, naver, guest) |
| `login_result` | `LoginViewModel.success()` / `fail()`, once per attempt | `channel`, `outcome` (ok, fail, cancel, limit = 429), `step` (the `STEP_*` names, `""` on ok), `status` |

Every event also carries `event`, `session`, `first_launch`, `from_play`, `app_version_code`, `os_api` and `elapsed_ms` (capped at 600000). `status` is the HTTP code or `Resource.STATUS_*`, 0 when there is none. The server refuses a body with any other key or value (400), so the JSON is built from `StepEvent`'s explicit map (`common/StepEvent.kt`), never from a data class, and no value is nullable.

Rules (each pinned by a test in `StepEventTest`, `StepEventHttpTest`, `RequestHeaderInterceptorTest`, `LoginViewModelTest`, `OnboardingViewModelTest`):

- **No token, ever.** The call goes through its own bare client (`remote/events/StepEventHttp.kt`: no interceptor, no `TokenAuthenticator`, 5 s timeouts, no retry), and `RequestHeaderInterceptor` strips `Authorization` from any path ending in `/events` as a second guard. Never send events through the shared `OkHttpClient`/`FridgeApiService`.
- **Debug builds send nothing** (`enabled = !BuildConfig.DEBUG` in `di/StepEventModule.kt`): the debug build talks to the live server.
- **`session` lives in memory only.** `StepEventSession` makes 128 random bits per process and takes no constructor argument; never write it to DataStore, Room, SharedPreferences or a file. The only thing kept on the phone is one boolean (`step_events` preferences, key `launched`) behind `first_launch`.
- **`first_launch` counts new installs only.** It is true when that flag is absent and the package's `firstInstallTime` equals its `lastUpdateTime` (`FirstLaunch`, `AndroidStepEventDevice`): the flag is new in 1.13, so an app updated from 1.12 or older has none although it was opened before. The flag is set either way; times that cannot be read count as not first. The times are compared on the phone only, never stored or sent (`AndroidStepEventDeviceTest`).
- **Fire and forget.** `DefaultStepEventReporter` sends on the application scope (`@ApplicationScope`, `Dispatchers.IO`), ignores every answer and swallows every exception; nothing in start-up or sign-in may wait for it or depend on it.
- **Nothing else is sent**: no account id, token, device or install ID (ANDROID_ID, Firebase installation ID, ad ID), model, language or anything typed.
- **Adding an event, a field or a value needs legal's yes and a `/privacy` change first**, then the server (it is strict), then the app.

ViewModels take `StepEventReporter` (`common/`, default `StepEventReporter.None`); tests use `FakeStepEventReporter`.

## Technology Stack

- **UI**: Jetpack Compose, Material3
- **Architecture**: Clean Architecture + MVVM
- **DI**: Hilt
- **Reactive**: Kotlin Flow, Coroutines
- **Networking**: Retrofit, OkHttp, Gson
- **Local Storage**: Room
- **Navigation**: Jetpack Navigation Compose
- **State Management**: StateFlow/SharedFlow
- **Authentication**: Firebase, Kakao SDK, Naver SDK
- **Image Loading**: Coil, Landscapist
- **Camera**: CameraX
- **Push Notifications**: Firebase Cloud Messaging
- **Analytics**: Firebase Analytics, Crashlytics
- **Animations**: Compose animation APIs. The AI recipe wait screen (`HomeGeneratingRecipe`) is drawn in Compose: the app icon's fridge (`res/drawable/recipe_loading_fridge.xml`) hops on a light-blue disc while the category food icons pop out of it; timing is in `RecipeLoadingMotion` (unit tested). No screen uses Lottie; `lottie-compose` was removed in 1.9.1, and the Lottie view library stays pinned at 6.6.2 only because the Naver login SDK plays its sign-in progress dialog with it (it would otherwise fall to 3.1.0).

## Common Utilities

### Logger
```kotlin
Logger.d("TAG", "Debug message")
Logger.e("TAG", "Error message", throwable)
```
Found in: `common/Logger.kt`

### Authentication Channels
```kotlin
enum class Channel { KAKAO, NAVER, GUEST }
```
Found in: `common/Channel.kt`

## Package Structure Reference

```
com.yh.fridgesoksok/
├── presentation/       # UI layer (Compose screens, ViewModels)
├── domain/            # Business logic (models, repositories, use cases)
├── data/              # Data layer (repository implementations, entities)
├── remote/            # Remote API (Retrofit services, implementations)
├── local/             # Local storage (Room database, DAOs)
├── common/            # Shared utilities (Resource, Logger, Constants, SessionEvents, UserCancelledException, StepEventReporter)
├── service/           # Background services (FCM)
└── di/                # Global Hilt modules
```
