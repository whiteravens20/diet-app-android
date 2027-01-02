# Android Architecture

## Goal

An offline-first companion to the Diet App platform. The app **renders** data the backend
produces — it never computes nutrition itself. The backend is the single source of truth.

## Layers

- `ui/` holds the Jetpack Compose screens, the Material 3 theme and the shared components.
  Each screen has a Hilt ViewModel that exposes its state as a `StateFlow`, written on the main
  thread: a state of the app's data reaches the screen through its view model
  (`ui/common/ScreenState.kt`), the colour scheme through the activity in the same way, and a
  screen's work that outlives it runs in the application's scope on the main thread as well, since
  a composition woken on another thread lays out there, which Compose does not allow. The tabs stand in
  a bar at the bottom of the window, or in a rail at its start where the window is wide: 840 dp
  across and 480 dp high at least, as a tablet held sideways (`ui/navigation/WideWindow.kt`); a
  phone held sideways keeps the bar. The tabs fade out as another screen opens over one of theirs
  and in as it closes, under the back gesture as far as the finger has gone, and each of the two
  screens keeps, all the while, the room it has at rest (`ui/navigation/Rooms.kt`): given the tabs'
  room as they go, a list would move under the card that grows out of it. A notice over the screens
  stands beside as much of the tabs as is seen. A keyboard goes through the window as it is read:
  the rail, the screen, the notice, the bar. In a wide window the
  account's settings, shopping, recipes and a plan stand in two panes (`ui/components/Panes.kt`):
  the sections beside the one open, the list beside the pantry, the recipes beside the one open
  and a plan's days beside the day open; what is open stays open when the window narrows. Every
  other screen stands in a column of 840 dp at most, in the middle of its room. Each screen has
  its title, its way back and its actions in one bar at the top (`ui/components/AppScreen.kt`);
  what a screen is for stands behind the bar's "Jak to działa" and opens under the title. The bar
  stays while the screen scrolls, except a recipe's and a plan's, whose long names would stand
  over them: theirs goes as the screen is read on and comes back when it is scrolled back.
  Where the web's empty page has a
  photograph (the welcome without profiles, no plans yet, an empty pantry), the app's empty screen
  has the same one in place of an icon; the photographs are the web's, from Wikimedia Commons, and
  About links to the list of their authors and licences, which stands among them in the web's
  repository (`ui/common/ProjectLinks.kt`). A dish is drawn by its kind, which the server says
  (`ui/components/DishDrawing.kt`): under a recipe's name and in the list of recipes, on a plan's day
  and on the dashboard. It is drawn in the colours of its time of day (`ui/theme/DayColors.kt`), a
  recipe's in those of the first meal of the day it is for: the same in every palette but the grey
  one, which keeps the day grey. A recipe's card in the list and in the favourites, and a plan's
  card in the list and on the dashboard, grow into the screen they open, which goes back into the
  card, under the back gesture as far as the finger has gone, which Android tells from 14 on
  (`ui/components/Growing.kt`). The card's ground grows whole into the screen's, and what each of
  the two holds is laid out once and drawn to the ground's width. The name and the words under a
  plan's go from their places on the card to their places on the screen, in the screen's lines
  except beside the card, and a recipe's drawing goes with the field it lies on, down the ground
  before it widens, so that it does not pass through the name. The rest of the screen comes as the
  ground opens and stays until little of it is left, for a card holds little of its own and the
  ground would go empty. The app draws this itself, over the
  screens and from what they have drawn. Compose's own layout for shared elements measures all it
  holds twice, which here is every screen, and a component that acts while it is measured then
  acts on two sizes in turn; a test keeps such layouts out. All of it begins in the frame after
  the one that lays the screen out, so a phone slow at that one frame still shows the whole of the
  way. Nothing is laid out on the way itself: what each of the two has drawn is kept as a
  picture and moved, and what the server answers meanwhile is shown once the screen is in its
  place (`onceInPlace`). While a card grows, nothing else in sight answers a finger. While a screen
  goes back into its card, the list and the tabs beside it do at once. A screen turned back before
  it is open goes back the way it came. A
  card is known by the screen it stands on, so a plan's cards on two tabs are two cards. The
  screen has the card's name from its first moment, and a recipe's shows what its list was
  read with until the recipe is read by itself, or where there is no network to read it. What
  the profiles say of the recipe (their marks, whose ingredients are marked, the marks at each)
  is laid out by the names the list has, unseen under a placeholder, until it is read: what is
  around it stays where it is when it comes.
  Folds, the rows of a list, a deeper screen
  and the day's bar move in short motions (`ui/theme/Motion.kt`), which the phone's own setting
  for animations turns off; a tick, an eaten mark, water and an undo answer with a short
  touch (`ui/components/Touch.kt`), as the phone's setting for touch allows. What opens, closes
  or goes inside a list says that its height is changing, and the cards under it go along with it
  rather than move on their own and trail behind (`ui/components/ListMotion.kt`). A press that
  opens a fold has the screen go along with it, as far as what the fold holds needs to be seen
  and no further than its line at the top (`ui/components/GoingAlong.kt`). A button that moves
  away under a finger is not pressed, so what was read is handed over once no press is under way,
  a second after the finger went down at the most (`ui/common/Press.kt`,
  `data/remote/AnswersAfterPress.kt`), and so is that nothing could be read. The application's
  window and every window and menu over it hear of the finger, each of its own touches
  (`ui/components/Windows.kt`), and one that scrolls holds nothing back. Every text goes
  through the app's `Text` (`ui/components/Text.kt`): it holds a Polish word of one letter to the
  next, and a run of words that the app's texts hold together but that is longer than a whole
  line breaks at its places rather than inside a word or a number (`ui/common/LooseRuns.kt`):
  between its words first, then, in a group of figures longer than eight characters, between a
  word and its figure, after an arrow or before a word of one letter, and then between a figure
  and its unit; and last, before a long word that would be cut all the same, after the word of
  one letter it is held to. The web breaks its texts the same way, but for that last step. The day's figures read as a
  kitchen scale (`ui/components/DayScale.kt`): what was eaten large and in its colour, the words
  of its line a step down, and a bar that reaches a fifth past the target, with a mark at the
  target and a field for the tenth either side, the bounds the week's summary counts a day
  within. Each macro has a thin bar marked at the figure its words name, a diet's band of
  carbohydrate as a field, filled in the warning's colour exactly where its words are. A plan's
  day reads its figure the same way, without a bar, since the plan holds the day at its target.
  A screen has one filled button, the one its work starts with (a window's, the one that
  confirms); the buttons beside it or repeated down a list are tonal, outlined or text, and
  the water's quick amounts are one joined group of tonal buttons, each on its own at a large
  font. What cannot be undone stands in a menu or behind a window that asks first. At a large
  font a button that names an entry in brackets says it in one run of words, which wraps as a
  line of text (`ui/components/TakeBackLast.kt`), a ring with words inside grows until they stand
  clear of its band, its legend beside it while the legend's words have the room there and under
  it where they do not (`ui/components/MacroRing.kt`), a menu opens at its first item each time,
  however far it was scrolled before (`ui/components/MenuScroll.kt`), and a row of short fields
  stands one under another where they do not fit beside each other (`ui/components/SideBySide.kt`),
  which the journeys hold it to at any size of text. A row of the pantry has no icons to press: a
  press anywhere on it opens what can be done with it in a sheet from the bottom of the screen,
  whose buttons stay in sight over the keyboard, and a swipe towards its start takes it out, by how
  far the row was drawn and not how fast, so that a gesture back that missed the screen's edge
  takes nothing; a screen reader has it as an action of the row (`ui/components/OpeningRow.kt`,
  `ui/components/RowSheet.kt`). A press of a row of a shopping list opens its amounts in a sheet of
  the same kind, and its box, pressed apart, ticks it. What is open
  belongs to the screen and is known by the row's id: it stays, with what is typed in it, while the
  list is read anew and when the phone is turned, and closes once the row is gone. That a row was
  swiped away is not kept with the screen: a row taken back would be taken away again. A card over
  a screen takes two thirds of it at most, its words scrolling under its buttons
  (`ui/screens/plans/RebalanceCard.kt`); the check of Cloudflare draws its widget at the size the
  widget is made for, its window as high as the widget is drawn (`ui/components/AntiAbuseCheck.kt`);
  a text held together and let go where a line broke it stays let go on a narrower line, and is
  held again on a wider one alone (`ui/components/Text.kt`).
  What a screen reader is told comes from a few shared parts. A title is a heading, a screen's
  name is said as it opens, a figure is said with its name and a short form in full words
  (`ui/components/Text.kt`, `ui/components/AppScreen.kt`). What comes after a press, an error, a
  removal or a result, is said by itself (`ui/components/SaidByItself.kt`), a row that the
  screen's edge cuts is called by its name (`ui/components/CalledWhereCut.kt`), and a row's button
  says which row it is of (`ui/components/NamedButton.kt`). A test reads the sources for a title,
  a press or a region marked in another way (`ScreenReaderTest`). The bar that goes as a recipe or
  a plan is read on takes of a scroll what it moves by and no more, so that a screen reader's step
  to the next page reaches the list. The forms that take a password take no press while another
  application's window lies over them, and say why (`ui/components/GuardedCard.kt`): Android 12
  and later refuse such a press themselves.
- `domain/` holds the app's own models, which do not depend on the wire format.
- `data/remote/` holds the Retrofit services: `DietApiService` for the signed-in calls,
  `ModelApiService` for the routes on which the server waits for an AI provider, given two
  minutes, and `AuthApiService` for the calls without a token. Its DTOs are held by the
  unit tests to a copy of the contract the API publishes, in `contract/`, and
  `ApiException` types the API's envelope of a refusal. `ChangeKeys` puts a key on every
  change, by which the API makes it once though its answer was lost and it comes again
  (`docs/sync-strategy.md`).
- `data/config/` keeps the server's address, and the address of its web application, where
  the app opens in the browser what it leaves to it, the colour scheme the app is drawn in:
  one chosen on the phone, else the account's, which every answer about the account says, the
  profile water was added for last, which the icon's shortcuts add to (`WateredStore`), and
  whether the water card's note on turning it off was closed on the phone (`WaterNoteStore`).
  The app's language it only reads (`AppLanguage.kt`): the phone keeps the one chosen for the app
  alone, from Android 13 on, on a page of its settings that the account's settings open and that
  offers the languages of `languages` in `app/build.gradle.kts`. Chosen, it makes the activity
  anew, and each screen reads its dishes and foods again, for the API names them in the language
  asked for (`docs/sync-strategy.md`). The region stays the phone's: it says the unit of weight
  where the account names none (`WeightUnits`).
- `data/auth/` keeps the tokens in `TokenStore` (DataStore, sealed under a key of the
  Android Keystore), and an OkHttp interceptor and authenticator attach the access token and
  refresh it on a 401 that says it is no good.
- `data/local/` is the Room `CacheDatabase`: copies of meal plans, shopping lists, household lists
  and days of the diary, what screens need of the profiles to open without a network, and the
  changes made on the phone that wait to be sent. The plans read last are in memory as well
  (`PlansAtHand`), so that a plan's screen has its plan in its first frame.
- `data/sync/` is `ChangeQueue`: a change goes to the server at once, or is kept and sent in
  its turn by `ChangesWorker` once there is a network.
- `data/repository/` joins them: a repository asks the API, and for meal plans and shopping
  lists keeps a copy in the cache that is shown first.
- `data/notify/` keeps whether the phone's notifications are on and which were shown, and
  `notify/` holds the background work that reads them, what the phone shows, what a press of a
  reminder of water's amount does without opening the app (`WaterReminderReceiver`), and the
  icon's shortcuts that add water (`WaterShortcuts`, started through `WaterShortcutActivity`, an
  activity with nothing to show).
- `data/update/` asks the build's channel for the version file beside its APK (`Updates`).
  Every build but the one for the stores downloads, checks and hands a newer build to
  Android's installer (`UpdateInstaller`, with the receiver of its answers, in
  `src/selfUpdate`); the stores' build (`-Pstore`) has `NoInstaller` (`src/store`) behind the
  same `Installer`, for Google Play and F-Droid update it, and its manifest drops the
  permission to install packages. Android calls aborted the user's no, a session the app dropped itself and one the
  phone's protection stopped alike, so the installer's answer is read by its words as well
  (`installAnswer`). A build's channel is a `BuildConfig` field set per build type in
  `app/build.gradle.kts`.
- `di/` holds the Hilt modules that wire the network, JSON, the tokens and the cache's
  database together.

## Offline-first flow

1. A screen's ViewModel asks a repository for data when the screen opens, when it is pulled
   down, and when it is shown again (from another screen at once, on coming back to the front
   at most every thirty seconds).
2. For plans, shopping lists and household lists the repository returns the **Room cache**
   first (instant render, works offline), then calls the API and, on success, updates the cache.
3. On network failure what the screen read last stands, and the UI says it is offline and
   since what time; a "not found" answer drops the copy of what was deleted elsewhere.

See [sync-strategy.md](sync-strategy.md) for the whole of reading, the phone's notifications,
and the changes made without a network.

## Tech choices

- **Kotlin + Jetpack Compose + Material 3** — modern, declarative, themable. The Compose
  theme takes the web design system's palettes and its typeface, Geist, shipped in the app;
  its cards stand off the ground by their tone where the web's have an edge, and its icons are
  Material Symbols Rounded.
- **Hilt** — compile-time DI.
- **Retrofit + OkHttp + kotlinx.serialization** — typed networking; the DTOs are held to
  the copy of the API's contract.
- **Room** — the offline cache: each copy of a plan or a list is the app's own wire class
  as JSON under its id, and each change waiting to be sent is JSON as well.
- **DataStore** — auth tokens, sealed under a key of the Android Keystore.
- **CameraX + ZXing** — a product's barcode read on the phone, so the picture goes nowhere.

## Module boundaries

`ui` depends on `domain`; `data` depends on `domain`; `domain` depends on nothing. DTOs
never leak into `ui` — repositories map `data.remote.*Dto` to `domain` models.

## Where a change starts

| Change | Start here |
|---|---|
| New screen | `ui/screens/`, with a Hilt ViewModel and a repository behind it |
| New API call | `data/remote/DietApiService.kt`, or `ModelApiService.kt` where the server waits for an AI provider, and `Dtos.kt` |
| Caching or offline behaviour | `data/local/` and `data/repository/` |
| The phone's notifications | `data/notify/` (on or off, what was shown, the schedule) and `notify/` (the background work, what the phone shows, a water reminder's amounts, the icon's shortcuts) |
| Dependency wiring | `di/AppModule.kt` |
| A library or plugin, or its version | `gradle/libs.versions.toml`, then the verification metadata and the lockfiles ([CONTRIBUTING.md](../CONTRIBUTING.md#dependencies)) |
| Contract change | `contract/`, then `Dtos.kt` until `ContractTest` passes ([contracts/api-contract.md](contracts/api-contract.md)) |

Check a change before sending it:

```bash
./gradlew assembleDebug      # needs the Android SDK and JDK 17+
./gradlew testDebugUnitTest  # the unit tests, on the JVM
./gradlew lintDebug
./gradlew connectedDebugAndroidTest  # the screens, on an emulator or a phone
./gradlew -PtestBuildType=minified connectedMinifiedAndroidTest  # the same, on the release build as R8 shrinks it
```

CI builds the debug APK and the release variant, its code and resources shrunk by R8 with
the rules in `app/proguard-rules.pro`, runs the unit tests and Android Lint on every push
and pull request to `main` and `dev`, and the screens' tests on Android 14 and 17 emulators
and on the release build as R8 shrinks it, against a diet-app instance it starts for them,
with the app's update and the choice of its language on Android 10, the oldest it installs on,
and the journeys of a wide window on a tablet's emulator.
Running the app against a backend is described in [running-locally.md](running-locally.md).

## Roadmap

The API binding, the DTO mirror, the auth plumbing and the offline-first repositories are
in place, and the screens for signing in, the dashboard with the account's notifications,
its water, its week in sum and its real expenditure, meal plans, the diary with its scanner,
the products of one's own, recipes, the favourites, the shopping list and the household
lists, the pantry, the profiles with their preferences, the account and the About screen
are built on them, with tests on the JVM and journeys on emulators. What the app
leaves to the web application (the calculator, a plan or a list as a table or printed,
favourite sets made and changed, and the account's password, address, name, language of
its mails and data in a file) it opens there, in the browser, signed in with a
one-time code that the page uses once its reader says the account is theirs. The changes
that make sense without a network (a shopping list's and a household list's rows, meals
eaten, a day's own meals and meals taken off it, a diary's entries, weights, water, the
pantry, recipes' marks and notifications read) wait for one in a queue, described in
[sync-strategy.md](sync-strategy.md).

Still to come is the first release: a signing key, a release workflow and the round with
testers before it.
