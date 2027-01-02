# Offline & Sync Strategy

## Principle

The phone is a **cache + view** of the backend. The backend owns all state and all
nutrition computation. The app must be useful with no connection, and reconcile cleanly
when one returns.

## Read sync (implemented)

- A screen reads what it shows anew when it opens, when it is pulled down, and when it is
  shown again: at once after another screen of the app, which may have changed what it
  shows, and at most every thirty seconds when the app comes back to the front, so that
  switching between apps does not spend the API's limit of requests; at once as well where the
  app went over to another language since the last read, for the API names dishes and foods in the
  language asked for. There are no change cursors: one account's data is a few small pages.
- Of two reads of a screen on their way at once the one asked for later says what is shown,
  whichever is answered first: it ends the one before it. An answer that comes after a change made
  on the screen meanwhile is left aside, since the change was answered after it was asked for.
- What was read before the app went over to another language stays on the screen, its dishes and
  foods named in the earlier one, until the answer in the new one comes: without a network, until
  the next read that has one. A copy on the phone keeps the names it was read with in the same way.
- The account's profiles are read again with it: one made or changed elsewhere is there on
  coming back. The profile shown stays while the account has it, and gives way to the first
  once it is deleted.
- The first page of each profile's plans, every plan opened, the shopping lists and the
  household lists are mirrored into the Room cache (`CachedPlanList`, `CachedMealPlan`,
  `CachedShoppingList`, `CachedHouseholdList`) as JSON of the app's own wire class, which holds
  what the app read of the answer, with the time they were read. Those screens show the copy first and the answer of the network when
  it comes.
- A plan is made ready before it is opened, for its card grows into its screen, which is to hold
  the plan from its first frame. Once the card is in sight, in the list or on the dashboard, the
  plan's copy is read into memory (`data/local/PlansAtHand.kt`); where the phone has no copy, or
  one read before the app went over to another language, the plan is asked for, one plan at a time,
  and only while the card is in sight. The plan's screen
  opens with what is at hand and the changes that wait to be sent, and reads the plan anew. Where a
  change of the plan is answered in the meantime, the older answer does not take its place.
- A screen whose reading anew fails for want of a network keeps what it read and says
  when: "Offline — as of 14:32", and how many changes made on the phone wait to be sent.
  Offline, the changes listed below are made as well; everything else waits for a network.
- Each day of a diary read is mirrored as well (`CachedDiaryDay`), for fourteen days after it was
  read, and shown first when the day opens. A day neither read nor kept says so, and still takes
  what is written for it.
- The recipes are not mirrored. One opened from its card, in the list or in the favourites, shows
  what the list was read with until it is read by itself: also when the network is gone by then,
  under a word that the server is out of reach.
- So that the application opens without a network, what a screen needs of the account's profiles
  is kept beside them (`CachedProfile`: name, diet, number of meals, weights, whether it tracks
  water, none of the rest) each time they are read. Started without a network, the dashboard
  shows those profiles with what was kept of their day, and nothing else of them; the plans and
  the shopping lists open from their copies. A read that the server refuses never falls back on
  them.
- A read answered "not found" (the plan, the list or the profile was deleted elsewhere, or
  is not the account's) drops the copy of it; a list read anew replaces the copies of its
  lists whole; signing out drops every copy.
- An answer read from before a change made on the same screen is left aside, so that a
  row ticked or a mark set while the screen was being read stays as it is.

## Notifications on the phone (implemented)

- Off until the user turns them on in the account's settings. Turned on, a periodic job of
  WorkManager reads `GET /notifications/unread` every fifteen minutes, the shortest period
  Android runs, when there is a network; on a phone at rest Android may put it off for hours.
  The same read runs at once whenever the application comes to the front, at most every
  thirty seconds, as the screens read anew. The app reads the route also whenever the
  dashboard is shown again, for its bell.
- Each notification is shown on the phone once, known by its id and the time it was made;
  the phone keeps the keys of the unread ones alone. A tap opens the application's list. A
  reminder of water is the exception: a tap opens the dashboard at its profile's water card,
  and its three amounts add water to that profile's day without opening the application, through
  the queue below; either reads the reminder, the same way.
- The server makes the reminders at the hours of the account's time zone, which the app saves as
  the phone's whenever it comes to the front and the account names another.
- No device registers anywhere and no service of a third party takes part: the server keeps
  the notifications for the app to read. Signing out turns them off and forgets what was
  shown.

## Changes made without a network

Some changes are made without a network as well, as they are in a shop or a kitchen without
a signal: a shopping list's or a household list's row, its tick and its amounts, a meal of a
plan marked eaten or not, a meal of one's own added to a day and a meal taken off its day, a
diary's entry written, changed or taken out, a weight logged or removed, water added (from its
card, a reminder or the icon's shortcuts) or taken back, a pantry's row put in, changed or taken
out, a recipe's mark put on or taken off, and a notification read. Everything else that changes
something asks the server first, and is off while there is no network: reading every
notification at once among it, as the server would read those that came after them too, and
copying a day of the diary or resizing its meals, whose outcome is the server's to say.
Finding a recipe, an ingredient or a product for an entry takes a network too, so that what can
always be written without one is a meal of one's own by its figures; one found before the network
went is written as well. Writing a product of one's own takes a network: its code is asked about as
it is written, so the window says so and leads to a meal of one's own.

1. A change goes to the server at once when nothing waits before it. When the server cannot
   be reached, or another change waits, it is kept in the cache's database
   (`pending_change`: the change as JSON, in the order it was made) and shown at once over
   what the screen read, marked "Waiting to be sent", and so it is on every screen opened
   again until it is sent. A screen whose change met no network says it is offline, and how
   many changes wait.
2. The changes waiting are sent in the order they were made, one at a time, by a
   `WorkManager` job as soon as there is a network, and whenever the app comes to the
   front. Sent, the copy the server answers is kept, and the screen reads it and is no
   longer offline.
3. A value set, such as a tick or an amount, is sent again as it is. An addition, such as a
   weight, water, a pantry's row, a meal of one's own or a diary's entry, is sent every time with the key
   it was given when it was made
   (`Idempotency-Key`), and with the moment it was made, so that the server writes it once
   however often it comes. A removal of something the server no longer has (404) was made.
   A change another write overlapped on the server (`PLAN_CHANGED`, `WRITE_CONFLICT`) is
   sent again. A server that cannot be reached, asks to wait (429), fails (5xx) or has no
   session for it keeps the changes for later.
4. A change the server refuses otherwise is not sent again: it stays, with the server's
   words for why, in a notice over every screen until it is seen.
5. An addition that still waits is removed by taking it out of the queue; a pantry's row or a
   diary's entry is changed, and a meal of one's own marked eaten or put in the place of, once
   the server has it. One sent meanwhile stays, and is removed as any other is. A day of the
   diary keeps the sum the server gave it until then, and says how many changes it leaves out:
   the application works out no figure of its own, so an entry waiting says its calories only
   where they are known, those of a meal typed or a recipe picked, by the servings.
6. Signing out, or going to another server, while changes wait asks first: send them and
   sign out, or drop them. A session the server ends takes them with it, as it takes every
   copy.
7. The cache's tables are migrated from one version to the next, the schema of each kept in
   `app/schemas/`, so that an update keeps the changes waiting.

## Changes whose answer was lost

An answer can be lost after the server made the change. OkHttp then sends the request again by
itself, a `POST` as well, when a connection it had used before breaks; and whoever is told that
the server could not be reached presses again. So every change goes out with a key
(`Idempotency-Key`), the queue's own or one made for it (`data/remote/ChangeKeys.kt`), and the
server makes it once however many times it comes. A change that nothing answered keeps its key
for the same one asked for again within two minutes, and until another change was answered: by
then the screen shows how things stand, and the same asked for again is another change.

## Auth

Access + refresh tokens live in `DataStore`, sealed with AES-GCM under a key the Android
Keystore holds. An OkHttp interceptor attaches the access token, and an authenticator
refreshes it on a 401 that says it is no good. A session that ends, signed out or refused a
refresh, takes the tokens and every copy with it; signing out while changes wait asks first.

A refresh token is used once, and the answer with the next pair can be lost: shown again, the
token would pass for a stolen one, and the session would end. So each refresh token is used
with one key, kept beside it until the next pair is there (`TokenStore.refreshKey`). Shown with
it again within a day, the token is given the same next pair.

## What is never synced

Nutrition math. The app never computes calories or macros: it shows the values the backend
returns, so the app and the web application show the same figures. What a form says of what is
being typed, one serving times the servings, is the one exception, and goes no further than the
form and the row of what waits to be sent.
