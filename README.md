# BirrMeter

BirrMeter is an Android app for taxi drivers in Ethiopia. While a session is running, it reads telebirr payment messages on the phone and shows how much the driver has received and paid out.

The app works offline. It has no internet permission, no account and no analytics. It reads only SMS from the sender `127` and keeps everything on the phone. It is an independent project, not made by or connected to Ethio telecom. telebirr is a service of Ethio telecom.

Status: early testing. There is no public release yet.

## What it does

- A session starts when the driver presses Start and ends when they hold Finish. Each payment appears as its message arrives.
- Received money and paid-out money are totalled separately. Paid out includes the service fee and VAT.
- Each message includes the wallet balance after the payment. The app checks that the balance matches the previous balance plus or minus the payment, and marks a payment "Check balance" when it does not.
- Finished sessions are kept in History. Payments can be moved between sessions, split, merged, excluded from totals or removed.
- A full-screen confirmation can be shown to the passenger.
- The interface is available in English, Amharic and Afaan Oromo, in dark and light themes.

## How messages are read

When a message arrives, the app accepts it only if the sender is `127` and the text contains a transaction number, an amount and a balance. A message that matches none of the known templates is not counted and is not stored. Templates are in [`app/src/main/assets/templates/telebirr.json`](app/src/main/assets/templates/telebirr.json) and are tested against the sample messages in [`app/src/test/resources/sms_samples.json`](app/src/test/resources/sms_samples.json).

If the app was closed or stopped by the phone, it reads the SMS inbox when it is opened again, so no payment is lost. The chime may come late in that case.

## Building

Builds run on GitHub Actions (`.github/workflows/build.yml`). Each push produces a debug APK as a workflow artifact, with its SHA-256 checksum, and runs the unit tests.

To build locally you need JDK 17, the Android SDK and Gradle 8.9:

    gradle assembleDebug
    gradle testDebugUnitTest

The tests run every sample message in `sms_samples.json` through the parser and check that each template matches its own example.

## Repository layout

| Path | Contents |
| --- | --- |
| `app/` | The Android app. See the next section. |
| `.github/workflows/` | `build.yml` (debug build and tests) and `release.yml` (signed release). |
| `.github/ISSUE_TEMPLATE/` | The forms for problem reports and SMS samples. |
| `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` | Gradle project files. |

The website is in a separate repository, [ibexwaves/birrmeter](https://github.com/ibexwaves/birrmeter).

## App folder layout

| Path | Contents |
| --- | --- |
| `app/build.gradle.kts` | Module build file: SDK levels, version, signing and shrinking. |
| `app/proguard-rules.pro` | Rules for code shrinking in release builds. |
| `app/debug.keystore` | The fixed signing key for debug builds, so that each one can be installed over the last. |
| `app/src/main/java/io/github/ibexwaves/birrmeter/` | All Kotlin code, in the packages below. |
| `app/src/main/assets/templates/` | `telebirr.json`: the SMS templates for all languages. |
| `app/src/main/res/` | Strings (`values/` for English, `values-am/` for Amharic, `values-om/` for Afaan Oromo), icons, and the payment sounds in `raw/`. |
| `app/src/test/java/` | Unit tests for the parser and the session rules. |
| `app/src/test/resources/` | `sms_samples.json`: anonymised sample messages used by the tests. |

Packages under `io/github/ibexwaves/birrmeter/`:

| Package | Role |
| --- | --- |
| `parser` | Turns SMS text into a payment. Plain Kotlin with no Android classes, so it runs in JVM tests. |
| `data` | The Room database: entities, the DAO and the database class. |
| `sms` | The receiver for new messages and the reader for the SMS inbox. |
| `session` | `SessionManager`: the rules for sessions and for correcting them. |
| `alert` | The payment sounds and the vibration. |
| `settings` | `Prefs`: settings kept on the phone. |
| `ui` | The screens, theme colours and shared components. |

## Strings and translations

The app is in English, Amharic and Afaan Oromo. English is the source, and the other two files are reviewed by native speakers before they are merged.

- Strings are in `app/src/main/res/values/`, `values-am/` and `values-om/`, grouped by screen under a comment heading, in the same order in all three files.
- A key starts with its screen: `home_`, `session_`, `passenger_`, `history_`, `settings_`, `sound_`, `firstrun_` or `setup_`. Text used by more than one screen starts with `common_`. A key for a screen reader description has `cd_` after the prefix.
- Add a new string to all three files, in the section of its screen. Keep placeholders such as `%1$s` exactly, and write an apostrophe as `\'`.
- Use one word for each idea: payment (money in or out), fare (a payment received for a ride), session, balance, reference number, transaction.
- Keep `BirrMeter`, `ETB` and `SMS` as they are. In Amharic, write telebirr as ቴሌብር, the way Ethio telecom does.

## Reporting problems and sending SMS samples

Use the issue forms on GitHub. The app can open the problem form with the version and phone model already filled in (Settings, Report a problem). Do not post real names, phone numbers or transaction numbers. The SMS sample form links to the anonymizer on the website, which changes names, numbers and amounts for you.

## Writing comments

A comment is for someone who reads the code with only this repository in front of them.

- Say what the code cannot say by itself: the reason when it is not obvious, the meaning and unit of a value (`// cents, not birr`), what a function guarantees or returns on failure, the shape of outside data, and what a workaround works around.
- Leave out history ("now", "previously", "fixed", "older"), anything that lives outside the repository, plans and promises, commented-out code, personal data, and text that repeats the code. Git records what changed, and an issue tracks what is planned.
- Put an inline comment on the line above the code. Use an end-of-line comment only for a short note such as a unit.
- Give public classes and functions a short `/** ... */` comment when the name and signature do not make the purpose clear. Do not list parameters that only repeat their names.
- For a regular expression or a message template, say which message it is for, with a made-up example.
- Give every `@Suppress` or lint ignore a reason. A `TODO` states what is missing and the condition for removing it, or an issue number.
- Write English in full sentences, in the present tense, up to about 100 characters per line. The same applies to documentation, commit messages and issues.

Before merging, read each new comment as a stranger would, search for words that usually mean history (`now`, `previously`, `legacy`, `as discussed`, `mockup`), and check tests, fixtures, documentation and workflows for real names, phone numbers and transaction numbers.

## License

BirrMeter is free software, licensed under the GNU General Public License, version 3 or (at your option) any later version. See the `LICENSE` file. Anyone may use, study, change and share it, and anyone who distributes a modified version must share its source under the same license.
