# Answers of a running backend

Each file is what a running diet-app answered one call of this client: `diary-day.json` (a recipe,
two ingredients and two meals of one's own written for a day of a plan, one meal of the plan eaten),
`diary-day-empty.json`, `diary-entry-recipe.json`, `diary-entry-pieces.json`, `diary-entry-meal.json`,
`diary-entry-estimated.json` (a meal written by its calories alone), `diary-entry-changed.json`,
`diary-copy.json`, `diary-copy-nothing.json`, `diary-entry-refused.json`,
`diary-entry-amount-refused.json`, `diary-entry-macros-over-energy.json`, `diary-day-ahead.json`,
`diary-day-too-old.json`, `diary-entry-unknown.json`, `diary-unit-not-convertible.json`,
`meal-plan-with-diary.json`, `day-ways-with-diary.json` and `rebalance-day-resized.json` from API
0.150.0, captured on 2026-10-31 from a local build of diet-app's `dev` at `0dac8d9c`, whose diary the
candidate `e26e19d` holds as it is, and `config.json` from the same build;
`ingredients-search-egg.json`, `ingredients-search-milk.json`, `ingredients-by-ids.json`,
`pantry.json` (six eggs best before in five days, a litre of milk with no day, three cloves of
garlic in twenty days and 212.4 g of oats in two hundred), `pantry-row-added.json`,
`pantry-row-changed.json`, `weights-days.json` (a weight every other day at noon in UTC for
three weeks, by day in Europe/Warsaw from ten days back), `reroll-preview.json`,
`reroll-preview-replace-eaten.json` and `reroll-preview-skipped-day.json` (a plan of three days
from today, the first day's breakfast eaten and the second skipped with its breakfast eaten: the
whole plan, the same with the eaten meals replaced, and the skipped day alone),
`calorie-preview-refused.json`, `calorie-preview-split-refused.json`,
`calorie-preview-split-sum-refused.json`, `profile-refused.json`, `profile-name-too-long.json`,
`preferences-refused.json`, `plan-refused.json`, `custom-meal-refused.json`,
`day-settings-preview-refused.json`, `weight-refused.json` and `recipes-refused.json` (each form's
fields sent out of their bounds), `ai-provider-refused.json` (a model, a key and a place past their
bounds), `auth-register-weak-password.json` (a password refused for three things) and
`preferences-not-whole-and-unknown.json` (a number that is not whole beside a key the
route does not know) from the same version, captured the same day from an instance of diet-app's
`dev` at `3b70f02`; `own-recipe-preview.json` and `own-recipe-preview-refused.json` (what a
serving of oats, milk and eggs holds, and a serving asked about with thirteen servings and a
hundred kilograms of oats), `own-recipe-created.json`, `own-recipe-already-yours.json` (the same
recipe saved again), `own-recipe-updated.json` (the recipe edited into three servings and a third
step), `own-recipe-invalid.json` (a name with markup), `own-recipe-invalid-places.json` (an empty
name, an empty step before one with markup, more oats than one serving can hold and a note with
markup), `own-recipe-no-steps.json` (steps that are all empty), `own-recipe-refused.json` (fields
past their bounds) and `ingredients-of-own-recipe.json` (the recipe's ingredients asked for by
their ids) from the same version, captured the same day from the same instance;
`weights.json`, `weight-logged.json`, `weight-entry-unknown.json` and `users-me-in-pounds.json`
from API 0.19.0, captured on 2026-10-16;
`account-sessions.json`, `account-session-unknown.json`, `second-factor-off.json`,
`second-factor-setup.json`, `second-factor-code-wrong.json`, `second-factor-on.json`,
`second-factor-state-on.json`, `second-factor-new-codes.json`, `pantry-quantity-too-large.json`,
`pantry-unit-not-convertible.json` and `pantry-row-unknown.json` from API 0.19.0, captured on
2026-10-17; `ai-providers.json`, `ai-providers-none.json`,
`ai-providers-key-unreadable.json` (the stored key damaged in the instance's database first),
`ai-provider-saved.json`, `ai-provider-ollama-saved.json`, `ai-provider-replaced.json`,
`ai-provider-host-not-allowed.json`, `ai-provider-unknown.json`, `ai-test-connected.json` (an Ollama
server standing in for a model), `ai-test-not-connected.json` (an Ollama server that is not there, as the
screens' tests met it on CI on 2026-12-29),
`ai-test-anthropic-without-a-model.json`, `ai-quota-off.json`, `ai-quota-admin.json`,
`ai-quota-byok.json`, `ai-quota-instance-used-up.json` (the instance's monthly limit lowered under
what it had used, for the one call), `users-me-ai-admin.json` and
`ai-mode-byok-without-a-provider.json` from API 0.77.0, captured on 2026-10-18 from an instance of
diet-app's `dev`, whose AI routes are those of `0fb1cef`; `profile-created-as-the-web-does.json`,
`profile.json` and `profiles.json` from API 0.77.0, captured on 2026-10-25 from an instance of
diet-app's `dev` at `6a055f3`; `recipes-mine.json` (a recipe an Ollama server standing in for the
instance's model wrote, and one made by swapping an ingredient) from API 0.108.0, captured on
2026-10-26 from a local build of diet-app's `dev` at `b84affc`;
`profile-calories-preview-minor-losing.json` and
`profile-calories-preview-minor-keeping.json` (a girl of 16 losing weight, and keeping her weight)
from the same build, captured on 2026-10-27;
`notifications-unread.json`, `notification-unknown.json`, `notifications-read-all.json` and
`notifications-none.json` from API 0.108.0, captured on 2026-10-27 from a local build of
diet-app's `dev` at `a1c7df4`: the worker's first pass reminded two profiles of their weights,
one with none logged and one reminded daily whose last weight was logged three days before, and
the catalogue update asked the first to review its preferences, which favoured an ingredient no
catalogue has; `meal-plans-of-an-unknown-profile.json`, `shopping-lists-of-an-unknown-plan.json` and
`shopping-list-unknown.json` (each asked by an id the account does not have) from API 0.127.0,
captured on 2026-10-28 from a local build of diet-app's API at `a1c7df4`, whose code the candidate
`13beb18` left as it was; `water-day.json` (two glasses of a day, after water on five of the six
days before it), `water-added.json` (a third glass), `water-removed.json` (the second glass taken
away), `water-entry-unknown.json` (the same glass taken away again), `week-summary.json`,
`expenditure-proposed.json` and `expenditure-kept.json` (a profile with sixteen of the 21 days
before that day written and six weights: its week in sum, and the correction of its real expenditure
proposed and taken), `week-summary-empty.json`, `profile-target-weight-reached.json`,
`profile-keeping-the-weight-later.json` and `profile-keeping-the-weight.json` (a second profile with
nothing written, whose newest weight then came down to its target weight: the offer to keep it put
off, then taken), `meal-plan-target-moved.json` and `meal-plan-retargeted.json` (a plan of three
days from that day, made for the first profile before its correction was taken: both targets, then
the profile's taken), `profile-water-target-refused.json` (a new profile that would drink 20 l a
day), `users-me-no-time-zone.json`, `users-me-time-zone-saved.json` and
`users-me-time-zone-refused.json` (an account that names no time zone, Europe/Warsaw saved as its
own, and a zone nobody knows refused), `notifications-reminders.json` (what the worker reminded a
profile of, its account's clients in America/Sao_Paulo, half a litre drunk and a plan for cooking
ahead from the next day: to drink, to cook ahead and to log a weight), `household-list-made.json`,
`household-lists.json`, `household-list-ticked.json`, `shopping-lists-household-part.json`,
`household-list-profile-twice.json`, `household-lists-none.json` and `household-list-unknown.json`
(a household list of Adam's and Ewa's plans of three days for the first two: made, read, its first
row ticked, Adam's part among his plan's lists, two plans of Adam's refused, and none left once it
was deleted, deleted again) from API 0.218.0, captured on 2026-11-07 from an instance of diet-app's
`dev` at `e95a172`; `profiles-one-not-tracking-water.json`, `profile-not-tracking-water.json` and
`week-summary-not-tracking-water.json` (two profiles, the second made not tracking water, both with
water written on three of the days before: the account's profiles, the second of them, and its
week, which says nothing of water) from API 0.218.0, captured on 2026-11-08 from an instance of
diet-app's `dev` at `2bc205b`; `meal-plan-swap-preview-packs.json` (an offer for a meal of a plan of three
days from today that wastes nothing, which would leave more than a fifth of two packs) from API 0.508.0,
captured on 2026-12-10 from an instance built from diet-app's `dev` after `003844f`, with what its offer says of
the packs as that commit says it; the others from API 0.19.0, captured on 2026-10-13. The accounts they were captured with were test accounts, deleted afterwards. Tokens, the
sign-in challenge and the enrolment of a second step are replaced by `<removed>`. The files are
refreshed from a running backend and never edited by hand: a test that needs another answer gets it
captured.
