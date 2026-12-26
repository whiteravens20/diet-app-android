<div align="center">
  <img src="docs/img/mark.png" width="128" alt="Diet App's mark: a green leaf with a fork">
  <br><br>

# Diet App — Android Companion

The Android companion of [Diet App](https://github.com/whiteravens20/diet-app): your plans, diary, shopping list and
pantry from your own server, in the kitchen and the shop, offline when the signal is gone.

<br />

[![Tests](https://github.com/whiteravens20/diet-app-android/actions/workflows/test.yml/badge.svg?branch=dev)](https://github.com/whiteravens20/diet-app-android/actions/workflows/test.yml)
[![CodeQL](https://github.com/whiteravens20/diet-app-android/actions/workflows/codeql.yml/badge.svg?branch=dev)](https://github.com/whiteravens20/diet-app-android/actions/workflows/codeql.yml)
[![Security scan](https://github.com/whiteravens20/diet-app-android/actions/workflows/security.yml/badge.svg?branch=dev)](https://github.com/whiteravens20/diet-app-android/actions/workflows/security.yml)
[![OpenSSF Scorecard](https://api.securityscorecards.dev/projects/github.com/whiteravens20/diet-app-android/badge)](https://scorecard.dev/viewer/?uri=github.com/whiteravens20/diet-app-android)
[![License](https://img.shields.io/badge/license-AGPL--3.0-blue)](LICENSE)

<br />

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-4285F4?style=flat&logo=jetpackcompose&logoColor=white)
![Material 3](https://img.shields.io/badge/Material_3-757575?style=flat&logo=materialdesign&logoColor=white)
![Android](https://img.shields.io/badge/Android_10%2B-34A853?style=flat&logo=android&logoColor=white)
![Hilt](https://img.shields.io/badge/Hilt-FF6F00?style=flat&logoColor=white)
![Room](https://img.shields.io/badge/Room-3DDC84?style=flat&logoColor=white)
![Retrofit](https://img.shields.io/badge/Retrofit-48B983?style=flat&logo=square&logoColor=white)
![Gradle](https://img.shields.io/badge/Gradle-02303A?style=flat&logo=gradle&logoColor=white)

</div>

| ![The dashboard: what the day holds so far, the next meal and the day's others in the colours of their time of day](docs/img/dashboard.png) | ![A day of a plan, one meal eaten, each with a drawing of its dish](docs/img/plan.png) | ![A shopping list by store section](docs/img/shopping-list.png) | ![A recipe with a drawing of its dish and its nutrition per serving](docs/img/recipe.png) |
| --- | --- | --- | --- |

**Why this exists:** a meal plan is used in the kitchen and in the shop, where a laptop is not and the signal often
is not either. The app keeps the plan, the shopping list and the diary at hand, queues what you change while you are
offline, and sends your data to nothing but your own Diet App server.

> **Status: development and testing; nothing is released yet.** Every screen listed under
> Features is built and talks to the backend, and the screens' tests go through each of them
> on emulators against a diet-app instance. Testers are trying Diet App Edge; the first
> release is still to come.

> **🧪 DEVELOPMENT & TESTING — the app is usable today, but it and the Diet App platform are
> still in active development and testing. Some features are still landing, a few edges are
> rough, and the API contract, data model and module structure may change between versions.
> The project has not had an independent security review. Bug reports, feedback and
> contributions are very welcome!**

---

## Try it

On a phone with Android 10 or newer, open the project's [Pages](https://whiteravens20.github.io/diet-app-android/) and
install **Diet App Edge**, the build the testers try; then sign in to your Diet App server. Building the APK yourself,
and pointing it at a server of your own, is in [docs/INSTALL.md](docs/INSTALL.md).

## What it does

- **Your own server** — sign in or create an account on the Diet App instance you run; the address can be changed in
  the app.
- **Dashboard** — what a profile ate today against its target, the meal to eat next, marked eaten at a press, and the
  day's other meals.
- **Meal plans** — the plans of a profile and a month of them as a calendar; a new plan, a meal swapped, a day set
  apart, meals marked eaten.
- **Diary** — what a profile ate on a day, planned or not, with barcodes scanned by the camera.
- **Recipes, favourites and products** — the recipe library with its nutrition, a profile's favourites, products of
  your own.
- **Shopping list and pantry** — generated from a plan, by store section, with what is at home taken off.
- **Offline** — plans and shopping lists kept on the phone, and the changes made without a network sent once it is
  back.
- **Notifications and new versions** — reminders on the phone when you turn them on, and the build checking for a newer
  one.
- **English and Polish**, as the phone speaks or, from Android 13 on, as chosen for the app alone, the server's
  refusals included; and the six colour schemes of the web application.

Everything in detail: [docs/FEATURES.md](docs/FEATURES.md).

## How it works

The phone is a cache and a view of the backend: the backend owns all state and all
nutrition maths. The app is written in Kotlin with Jetpack Compose and Material 3, and
its code is split by what each part may know:

`ui` and `data` depend on `domain`, and `domain` on nothing; a DTO never reaches a
screen. More in [docs/architecture.md](docs/architecture.md), the
[sync strategy](docs/sync-strategy.md) and the
[API contract](docs/contracts/api-contract.md).


## Documentation

| Document | What it covers |
| --- | --- |
| [docs/INSTALL.md](docs/INSTALL.md) | The build the testers try, building the APK, and the server it talks to |
| [docs/FEATURES.md](docs/FEATURES.md) | Everything the app does |
| [docs/running-locally.md](docs/running-locally.md) | The whole local loop: the backend, a physical device, the emulator |
| [docs/architecture.md](docs/architecture.md) | How the code is split, and where a change of each kind goes |
| [docs/sync-strategy.md](docs/sync-strategy.md) | What the phone keeps, what it sends later, and how a change waits for a network |
| [docs/contracts/api-contract.md](docs/contracts/api-contract.md) | The API the app talks to |
| [contract/README.md](contract/README.md) | The copy of the API's contract the client is checked against |

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) and the [Code of Conduct](CODE_OF_CONDUCT.md).

## Security

See [SECURITY.md](SECURITY.md).

## How the code is written and checked

This app is built using AI coding tools. The maintainer decides what gets built and is
responsible for everything that is merged. The project relies on checks that anyone can
inspect, and before the first release is published, a group of human testers will try the release candidate at the
maintainer's request. The app is in development and testing: there is no release yet and no
independent security review.

**What a change goes through**

- Every push and pull request has to compile into a debug APK and into the release
  variant, whose code and resources R8 shrinks, pass Android Lint without an error or a warning and
  pass the unit tests,
  which run on the JVM without a device: every call of the client against a copy of the
  contract the API publishes ([contract/](contract/README.md)), a text for every code the
  API refuses a request with, the wire classes against answers a running backend gave, the
  network stack against a local server, and the screens' view models
  ([test.yml](.github/workflows/test.yml)). A defect the tests found that the code does
  not fix yet stays in the suite as a test that passes while the defect is there and fails
  once it is gone.
- The screens' tests run on Android 14 and Android 17 emulators on every push and pull
  request, on the release build as R8 shrinks it on an emulator set to Polish, for the app's
  own update and the choice of its language on Android 10, the oldest it installs on, and, for
  the journeys of a wide window, on the emulator of a tablet held sideways, these two also in
  Polish, each
  against a diet-app instance started in the same job from the image of the version
  `contract/` was copied from, pinned by its digest, with its catalogue loaded. A push to `dev` of a commit
  whose screens already passed in a run started by hand on that commit does not run them
  again. In Polish, a test fails when a screen it keeps a picture of shows a word of one
  letter that a line could end on.
  Their report, the app's log of every test, the screenshots they take and the instance's
  log are kept with the run ([test.yml](.github/workflows/test.yml)).
- The build for the stores is made on every push and pull request and checked to hold no
  updater of its own, no permission the app never uses and no Google library, with its
  native code aligned for phones with 16 KB pages, while the release handed out here keeps
  its updater ([check-store-build.sh](.github/scripts/check-store-build.sh)). Its APK is
  built twice every week and on every push to `main`, on two machines, and the two have to be
  the same to the last byte ([repeatable-build.yml](.github/workflows/repeatable-build.yml)).
- CodeQL and a Trivy scan of the repository run on every push and pull request, and again
  every week; Trivy fails the run on a high or critical vulnerability in a version the
  release build ships. Every action a workflow uses is pinned to a commit: a run fails
  when a pin is not the commit its version tag names, and the pinned versions are looked
  up in GitHub's advisory database ([codeql.yml](.github/workflows/codeql.yml),
  [security.yml](.github/workflows/security.yml)). zizmor reads the workflows themselves in
  the same runs, and what it finds goes to the repository's code scanning alerts beside
  CodeQL's ([security.yml](.github/workflows/security.yml)).
- The graph of every Gradle dependency, the build's own tools included, is handed to
  GitHub on every push and pull request, so that Dependabot's alerts cover them
  ([dependency-graph.yml](.github/workflows/dependency-graph.yml)). On a pull request, a
  dependency review fails when the change brings in a library the release build ships
  that has a known high-severity vulnerability, or whose licence is not on the list of
  licences that combine with AGPL-3.0 ([security.yml](.github/workflows/security.yml)).
- Every dependency and plugin the build downloads is checked against the signing keys and
  checksums in `gradle/verification-metadata.xml`, the Gradle distribution against its
  checksum, and only the versions in the lockfiles resolve. For a Dependabot update a
  workflow writes the metadata and the lockfiles again: it builds the update without write
  access and commits the result to the pull request, except a change to the signing keys,
  which it commits only when started by hand
  ([dependency-metadata.yml](.github/workflows/dependency-metadata.yml)).
- Every day the copy of the contract is compared with diet-app's `dev`, and the run fails
  when they differ ([contract.yml](.github/workflows/contract.yml)). Every night that
  diet-app's `dev` has moved, the screens' tests also run on an Android 14 emulator against
  an instance of that commit, its image built in the run from the commit's source
  ([diet-app-dev.yml](.github/workflows/diet-app-dev.yml)).
- `dev` and `main` are protected: a change comes through a pull request and has to pass
  the build, the screens' tests on Android 14 and the check of the pinned actions (on `dev`
  also the check of the Play bundle and zizmor's audit of the workflows, on `main` CodeQL
  and the Trivy scan), commits have to be signed, and nothing is
  force-pushed or deleted. Until the first release the maintainer can still push past the
  checks. The protection of `main` is checked for
  drift every day ([branch-protection-audit.yml](.github/workflows/branch-protection-audit.yml)).
- Dependabot's patch updates are merged by a workflow once the required checks pass
  ([dependabot-auto-merge.yml](.github/workflows/dependabot-auto-merge.yml)).
- An edge build is made by hand from `main`, and only of a commit whose CI and Security runs
  passed. It is signed with a key that only `main` reaches, a secret of its environment, and
  published on the project's Pages with its SHA-256, its signer and a provenance attestation
  ([edge-apk.yml](.github/workflows/edge-apk.yml)).
- Commits are signed, and the [OpenSSF
  Scorecard](https://scorecard.dev/viewer/?uri=github.com/whiteravens20/diet-app-android)
  results are public.

**What the maintainer decided and read**

- The backend is the source of truth. The app shows and caches what the API returns and
  never computes nutrition, calorie targets or meal plans itself.
- The app decides nothing the API can decide: it sends what the user does and shows what
  the API answers.
- The phone's notifications come from the app asking the server, with no push service of
  a third party.
- The offline-first MVVM structure and the split between wire DTOs and `domain` models
  were specified by the maintainer.

If something looks wrong, open an issue. For a vulnerability, follow
[SECURITY.md](SECURITY.md).

## License

[GNU Affero General Public License, version 3](LICENSE) (AGPL-3.0-only), with one
additional term in [NOTICE](NOTICE) — © 2026 White Ravens.

You are free to use, change and share the app. Anyone who distributes it, or a version
based on it, has to do so under the same licence with the source code available, and has
to keep the attribution "Diet App Android Companion by White Ravens" together with the
address of this repository.
