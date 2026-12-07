# CertMaster

Practice exams for 31 trade certifications, from Electrician and HVAC to CDL Class A, Crane Operator and Certified Welder. Nearly 3,000 multiple-choice questions, each with an explanation, bundled in the app so studying works offline.

Android app, Kotlin + Jetpack Compose (Material 3). Package `com.MatthewBaerg.certmaster`.

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/02_home.png" width="240" alt="Home screen: mastery ring, daily goal and study modes"><br><sub>Home: mastery, streak and daily goal</sub></td>
    <td align="center"><img src="docs/screenshots/03_question.png" width="240" alt="Practice question answered correctly with its explanation"><br><sub>Practice with explanations</sub></td>
    <td align="center"><img src="docs/screenshots/05_results.png" width="240" alt="Results screen: 90 percent, 9 of 10 correct"><br><sub>Results and answer review</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/04_exam.png" width="240" alt="Timed exam question with timer and flag"><br><sub>Timed exam (Pro)</sub></td>
    <td align="center"><img src="docs/screenshots/06_flashcards.png" width="240" alt="Flashcard showing the answer and explanation"><br><sub>Flashcards</sub></td>
    <td align="center"><img src="docs/screenshots/07_progress.png" width="240" alt="Progress screen: streak, accuracy, last 7 days and mastery per trade"><br><sub>Progress</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/01_trades.png" width="240" alt="Trade picker with search"><br><sub>31 trades</sub></td>
    <td align="center"><img src="docs/screenshots/08_pro.png" width="240" alt="CertMaster Pro plans: yearly, monthly and lifetime"><br><sub>CertMaster Pro</sub></td>
    <td align="center"><img src="docs/screenshots/09_home_dark.png" width="240" alt="Home screen in dark theme"><br><sub>Dark theme</sub></td>
  </tr>
</table>

<sub>Taken on the Android emulator with sample study progress. Store prices come from Google Play and may differ.</sub>

## Features

- **Smart practice**: 10-question sessions that ask the questions you missed first, then ones you haven't seen, then the ones due for review.
- **Spaced repetition**: each correct answer moves a question up a box (due again after 1, 3, 7, 14, 30 days). A question counts as *mastered* after three correct answers on separate occasions. A miss sends it back to the start.
- **Review mistakes**: a session made only of the questions you last got wrong.
- **Flashcards**: flip cards with "Got it" / "Still learning". These move the spaced-repetition box but don't change your accuracy.
- **Timed exam** (Pro): 25 questions, 30 minutes, pass mark 70%. Answers stay hidden until you submit. You can flag questions and jump between them.
- **Progress**: day streak, daily goal, 7-day activity chart, accuracy. With Pro: mastery per trade, toughest questions and session history.
- Answer options are shuffled every time. In the bundled questions the correct answer is option B 49% of the time and option D only 2%, so a fixed order would reward guessing.
- Light and dark themes, edge-to-edge layout, TalkBack labels on answers, timers and stats.

Free users see an interstitial ad after a quiz (at most one every 90 seconds) and every 20 flashcards. Pro (monthly or yearly subscription, or a lifetime one-time purchase) removes ads and unlocks timed exams and detailed progress.

## How it's built

```
app/src/main/
  assets/*.json                 one file per trade: questions, options, correct answer, explanation
  java/com/MatthewBaerg/certmaster/
    CertMasterApplication.kt    creates the long-lived objects (AppContainer)
    MainActivity.kt             edge-to-edge window, ad consent, hosts the Compose UI
    data/
      Models.kt                 Course, Question, StudyMode, StudyRules (all the tunable numbers)
      QuestionBank.kt           loads and validates the bundled JSON
      Progress.kt               progress model + ProgressLogic (streaks, spaced repetition, summaries)
      StudyPlanner.kt           picks questions for each mode, shuffles options, scores
      Repositories.kt           DataStore: settings (preferences) and progress (JSON file)
    billing/BillingManager.kt   Google Play Billing 8: products, purchases, restore, Pro status
    ads/AdManager.kt            AdMob interstitials + Google UMP consent
    ui/                         AppViewModel (state + navigation), theme, components, screens/
  res/                          launcher icon (adaptive + legacy PNGs), window colours
app/src/test/                   unit tests (question files, study logic, saving)
store/play-store-icon-512.png   512px icon for the Play Console listing
```

**Data flow:** questions come from `assets/` (read once at startup). Every answer updates `ProgressData` through the pure functions in `ProgressLogic`, and DataStore saves it to `files/datastore/progress.json` on the device. Android's auto-backup includes that file. Nothing about the user's studying leaves the device.

**Pro status:** Google Play is the source of truth. At startup and whenever the app comes back to the foreground, `BillingManager` asks Play for active purchases. Pro turns on for an active subscription or the lifetime purchase, and off when Play reports none (for example, a lapsed or refunded subscription). The last answer is cached so Pro keeps working offline.

Version 1.x read its questions from Firestore and wrote them there from each device on first launch. Version 2 doesn't use Firestore at all: the bundled files are the same 2,997 questions.

## Building

Requirements: Android Studio (or JDK 21) and the Android SDK with API 36.

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew testDebugUnitTest assembleDebug
```

### Files that stay out of git

| File | What it's for | Without it |
|---|---|---|
| `app/google-services.json` | Firebase Analytics | The app builds and runs, without Analytics |
| `app/keystore.properties` | Release signing from the command line (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) | Sign from Android Studio: *Build > Generate Signed App Bundle* |
| `~/.gradle/gradle.properties` | Real AdMob IDs: `certmaster.admobAppId`, `certmaster.admobInterstitialId` | Release builds use Google's **test** ad IDs (no revenue) |

`.gitignore` also excludes keystores, `.env` files, `local.properties`, build output and release bundles/APKs.

To try a minified release build on an emulator without your release key:

```powershell
.\gradlew assembleRelease "-Pcertmaster.debugSignRelease=true"
```

### Release checklist

1. Bump `versionCode` / `versionName` in `app/build.gradle.kts`.
2. Put your real AdMob IDs in `~/.gradle/gradle.properties`, and set up a consent message in AdMob under *Privacy & messaging* (needed for users in the EEA and UK).
3. Build a signed bundle: `.\gradlew bundleRelease` with `keystore.properties`, or use Android Studio.
4. Product IDs in the Play Console must match `ProPlan` in `BillingManager.kt`: `certmaster_monthly`, `certmaster_yearly` (subscriptions) and `certmaster_lifetime` (one-time).

## Editing questions

Each trade is one JSON file in `app/src/main/assets/`:

```json
{
  "id": "electrician",
  "title": "Electrician",
  "desc": "NEC & Residential",
  "icon": "bolt",
  "questions": [
    {
      "text": "Question text",
      "options": ["A", "B", "C", "D"],
      "correctIndex": 2,
      "reasoning": "Why C is right.",
      "id": "unique-within-this-trade"
    }
  ]
}
```

Keep each question's `id` stable, because progress is saved against `tradeId/questionId`. `QuestionBankTest` fails the build if a file has a missing or duplicate id, a `correctIndex` out of range, a blank option or explanation, or an icon with no mapping in `ui/components/Components.kt`.

## Privacy

See [Privacy_policy](Privacy_policy).
