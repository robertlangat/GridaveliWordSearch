# Gridaveli Word Search

An original Android word search game. Puzzles are endless and seeded, in 16
languages. It has the **Letter Trail** hint system, exact auto-save and resume,
and optional Google Play Games leaderboards and achievements.

| | |
|---|---|
| Package name | `com.gridaveli.wordsearch` |
| Min Android | 7.0 (API 24) |
| Target / compile SDK | Android 16 (API 36) |
| Stack | Kotlin 2.1, Jetpack Compose (Material 3), Gradle Kotlin DSL, AGP 8.11 |
| Online (optional) | Google Play Games Services v2 |

## Project layout

```
core/   Pure-Kotlin game engine with no Android dependencies, unit-tested on the JVM
        Language, TextNormalizer, PuzzleGenerator/Validator, Selection, GameRules
        (finding words, Letter Trail), Scoring, PlayerProfile/achievements,
        SaveCodec (JSON), word banks in src/main/resources/gridaveli/wordbanks/
app/    Android UI and platform code
        ui/       Compose screens: Home, Play, Settings, Leaderboards, Achievements
        ui/WordBoard.kt  grid drawing, drag selection, pinch zoom, hint animation
        data/     SaveStore (AtomicFile saves), SettingsStore
        games/    GamesConfig (IDs), PlayGamesManager (sign-in, sync, UIs)
docs/   WORD_BANKS.md (sources, licenses, review status)
tools/  make_icons.py (renders the PNG launcher icons and the Play Store icon)
store/  play_store_icon_512.png
```

## Build

You need JDK 17 or newer and the Android SDK with platform 36. Android Studio
Narwhal or newer includes both. Set the SDK path in `local.properties` or in
`ANDROID_HOME`.

```bash
./gradlew :core:test          # engine tests: all 16 languages, every grid size
./gradlew :app:assembleDebug  # debug APK
```

The installable debug APK is written to:

```
app/build/outputs/apk/debug/app-debug.apk
```

To install it: `adb install -r app/build/outputs/apk/debug/app-debug.apk`

**CI:** `.github/workflows/android.yml` runs the tests and builds the APK on every
push. The APK is attached to the workflow run as the **gridaveli-debug-apk**
artifact.

## Gameplay rules

**Progression.** The level sets everything. See `core/.../Difficulty.kt`.

| Levels | Grid | Words | Directions |
|---|---|---|---|
| 1–3 | 5 × 5 | 4 | → ↓ |
| 4–6 | 6 × 6 | 5 | + ↘ diagonal |
| 7–9 | 7 × 7 | 6 | + ↗ diagonal |
| 10–12 | 8 × 8 | 8 | + backwards ← ↑ |
| 13+ | grows by 1 every 3 levels | up to 18 | all 8 directions |
| 31+ | 15 × 15 | 18 | all 8 |

**Selection.** Drag one finger in a straight line. The drag snaps to the nearest of
the 8 directions, and you can start from either end of a word. Pinch with two
fingers to zoom and pan. The − / + / 1× buttons appear on 9 × 9 and larger grids,
and on any grid whose cells would be under 34 dp.

**Generator guarantees.** These are checked by `PuzzleValidator` before a puzzle is
returned.
- Each puzzle is seeded from FNV-1a("gridaveli:<lang>:<level>") with SplitMix64, so
  a given language and level always gives the same board on every device.
- Every listed word fits the grid, runs in an allowed direction, and can be
  selected as one straight line.
- Words may overlap only where their letters match.
- No listed word contains another, forwards or backwards.
- Every listed word appears **exactly once** in all 8 directions. If filler letters
  accidentally spell a listed word again, they are re-rolled.
- Filler letters come from the same language's letter frequencies, so a Czech grid
  never shows a Swedish Å.
- When a selection spells a listed word, forwards or backwards, it counts. Because
  each word appears exactly once, the rule always behaves the same way.

**Text normalization.** NFC, then a locale-independent upper case, with ß turned
into ẞ. Accents count: É is not E and Ё is not Е. Each grid cell holds one Unicode
letter.

**Letter Trail hints.**
- The first hint on an unfound word makes its first letter glow for about 4 seconds.
- A second hint on that word shows an arrow pointing the way it runs.
- When every unfound word has had both hints, you can replay the trail for free.
- Each language starts with 3 hints. You earn +1 per completed level, up to 99.

**Scoring.** The same rule applies on every device. See `core/.../GameSession.kt`.

```
base       = 10 × (total letters of all listed words)
multiplier = 150 %  if no hints were used,
             else max(50 %, 100 % − 15 % × hints used)
points     = floor(base × multiplier)
```

Each language and level pair can award points only once. The `PlayerProfile.completedKeys`
set enforces this. The leaderboard score is the total across all languages.

## Auto-save and resume

`SaveStore` writes to private app storage with `android.util.AtomicFile`. It saves
after **every valid word, every hint and every level transition**.

| File | Contents |
|---|---|
| `active_<lang>.json` | the full board, placements, found words with their cells, Letter Trail stages, hints used and points |
| `progress_<lang>.json` | level, hint balance, puzzles solved and score for that language |
| `profile.json` | totals, completed levels, unlocked achievements, and what has synced to Play Games |

**Continue** on the Home screen restores the exact board after the app closes, the
process is killed or the phone restarts. It reads the saved board, not the seed, so
it still works after word bank changes. On rotation the `ViewModel` keeps the game,
and the current screen and zoom are kept in saved state.

## Google Play Games

Play Games is optional. Until it is configured, the app runs fully offline, and the
Leaderboards, Achievements and Settings screens say that online features "are not
configured in this build".

### 1. Play Console

1. Create the app in Play Console with package `com.gridaveli.wordsearch`.
2. Go to **Grow users → Play Games Services → Setup and management → Configuration**
   and create a Play Games Services project.
3. **Credentials:** add an **Android** credential for the package, once for each
   signing certificate you use. You need the SHA-1 of:
   - the **debug** keystore, for local test builds:
     `keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android`
   - the **upload key**:
     `keytool -list -v -keystore <your-upload.jks> -alias <alias>`
   - the **app signing key** from Play Console → Test and release → App integrity →
     App signing. Builds installed from Play are signed with this key, so this
     credential is required.

   You also need an OAuth consent screen in the linked Google Cloud project.
4. **Leaderboard:** create one, named for example "Gridaveli Total Score". Use
   **Numeric**, **Larger is better**, and no limits.
5. **Achievements:** create these 10 as standard achievements, not incremental. The
   app unlocks each one when its local condition is met, which keeps re-syncing
   idempotent.

   | Resource name | Condition |
   |---|---|
   | achievement_first_word | find 1 word |
   | achievement_first_puzzle | complete 1 puzzle |
   | achievement_five_puzzles | complete 5 |
   | achievement_twenty_five_puzzles | complete 25 |
   | achievement_fifty_puzzles | complete 50 |
   | achievement_one_hundred_puzzles | complete 100 |
   | achievement_fifty_words_found | find 50 words |
   | achievement_five_hundred_words_found | find 500 words |
   | achievement_puzzle_without_hints | complete 1 puzzle with 0 hints |
   | achievement_first_15x15_puzzle | complete 1 puzzle on a 15 × 15 grid |

6. **Testers:** add your test Google accounts. Until the Play Games configuration is
   published, only these accounts can sign in.
7. Click **Get resources** in the configuration page and copy the Android XML.

### 2. App

Replace `app/src/main/res/values/games-ids.xml` with the exported XML. Keep or
rename the resource names so they match the file:
`game_services_project_id`, `leaderboard_total_score` and the 10 `achievement_*`
names above. The IDs are app resources, not code, so changing them doesn't need any
Kotlin edits. `GamesConfig.isConfigured` turns the online features on when the
placeholders are gone.

### Behaviour and limitations

- **Sign-in is optional.** Play Games v2 tries a silent sign-in at launch and when
  the app resumes. Players can also tap **Sign in**. There is no in-app sign-out,
  because Play Games v2 doesn't offer one. Players manage it in the Play Games app.
- **Offline progress is kept.** Scores and achievements earned offline or while
  signed out stay in `profile.json` as pending. They are pushed after sign-in, on
  every resume and after every completed level. A submission is marked as synced
  only when Play Games confirms it, so a failed one is retried.
- **No double counting.** Each language and level counts once. Leaderboards keep
  the player's best score and achievement unlocks are idempotent, so sending the
  same thing again does nothing.
- **Everyone and Friends views.** The Leaderboards screen opens the Play Games UI
  for Everyone (all time), Everyone (this week) and Friends.
  - The Friends view needs the player to allow this game to see their Play Games
    friends list. The app asks through `loadFriends`, which shows Google's consent
    dialog.
  - Players who keep their profile or friends list private, or who refuse consent,
    don't appear in friends rankings, and the Friends view may be empty.
  - Players with a hidden profile don't appear in public rankings either. These
    settings belong to the player's Play Games profile, and the app can't change
    them.
- **Several devices.** The score rule is the same everywhere. The total is kept per
  device, and Play Games keeps the highest total submitted. Progress isn't merged
  between devices, because cloud saves are not implemented. Adding Play Games Saved
  Games would allow merging.

## AdMob ads

| | |
|---|---|
| App ID | `ca-app-pub-8306955081407788~2371540012` |
| Banner | `ca-app-pub-8306955081407788/2574507962` (release builds) |
| Interstitial | `ca-app-pub-8306955081407788/8434385486` (release builds) |
| Rewarded | not set. Add `gridaveli.admob.rewardedId` to turn it on in release builds. |

The IDs are in `gradle.properties` under `gridaveli.admob.*`. **Debug builds always
use Google's official test ad units.** Never tap live ads on your own test phone,
because AdMob can suspend the account for invalid clicks.

**Where ads appear**
- **Banner:** an anchored adaptive banner at the bottom of the Home and Play screens.
- **Interstitial:** only when you tap *Next level*. Never before level 3 is done,
  at most once every 3 levels, and at most once every 3 minutes.
- **Rewarded:** when you have 0 hints, *Watch an ad for a hint* gives +1 Letter
  Trail hint, but only after you watch the whole ad.
- **Without ads:** if there is no network, no ad fill or no consent, the game just
  continues.

**Consent**
- Google's UMP SDK shows Google's consent form before any ad request where the
  law requires it: the EEA, UK and Switzerland, and US states with privacy laws.
- Create and publish the GDPR message, and the US states message if you want it, in
  AdMob → Privacy & messaging.
- Settings shows *Privacy and ad choices* when UMP says the player must be able to
  change consent.

**Privacy policy:** https://github.com/robertlangat/GridaveliWordSearch/blob/main/PRIVACY.md (`PRIVACY.md`, linked in Settings).
If GitHub Pages is turned on (Settings → Pages → main, /docs), the same policy is also at
https://robertlangat.github.io/GridaveliWordSearch/privacy-policy.html.

**Before release**
1. **Play Console → App content.** Declare *Contains ads*. Add a privacy policy URL.
   In Data safety, list the advertising ID and the data the Google Mobile Ads SDK
   collects.
2. **app-ads.txt.** Publish it on the developer website listed in the Play Store
   entry. AdMob → Apps → app-ads.txt gives you the line to use.
3. **Children.** If the game targets children, you must follow the Families policy
   and set child-directed tagging. The current build doesn't set it.

## Signed Android App Bundle (for Google Play)

Never commit keys or passwords. `.gitignore` already excludes `keystore.properties`,
`*.jks`, `*.keystore` and `*.p12`.

1. Create an upload key, once, and keep it outside the repo:
   ```bash
   keytool -genkeypair -v -keystore ~/keys/gridaveli-upload.jks -alias upload \
     -keyalg RSA -keysize 4096 -validity 10000
   ```
2. Give Gradle the key in one of two ways.
   - **Local:** create `keystore.properties` in the repo root. It is git-ignored.
     ```properties
     storeFile=/home/you/keys/gridaveli-upload.jks
     storePassword=...
     keyAlias=upload
     keyPassword=...
     ```
   - **CI:** set the environment variables `GRIDAVELI_KEYSTORE`,
     `GRIDAVELI_KEYSTORE_PASSWORD`, `GRIDAVELI_KEY_ALIAS` and
     `GRIDAVELI_KEY_PASSWORD` from your CI secret store.
3. Build the bundle:
   ```bash
   ./gradlew :app:bundleRelease
   # → app/build/outputs/bundle/release/app-release.aab
   ```
4. Upload it in Play Console and turn on **Play App Signing**. Google keeps the app
   signing key, and your key is only the upload key. Add the app signing
   certificate's SHA-1 as a Play Games credential (step 3 above).

Raise `versionCode` in `app/build.gradle.kts` for every upload.

## Testing and verification

`core` unit tests are in `core/src/test/` and run with `./gradlew :core:test`.

| Test | Covers |
|---|---|
| `allSixteenLanguagesHaveBanks` | 16 banks load, ≥140 words each, all normalized |
| `banksSupportEveryDifficulty` | enough candidate words (≥3×) for every size 5–15 |
| `generatesValidPuzzlesForAllLanguagesAndSizes` | 16 languages × 11 sizes × 3 seeds validate. No foreign letters. |
| `levelProgressionFirst150LevelsAllLanguages` | 2,400 level puzzles validate |
| `progressionIsGradual` | sizes, word counts, and when diagonals and backwards unlock |
| `generationIsReproducible` | same seed gives the same puzzle |
| `accentedAndCyrillicWordsArePlacedIntact` | words with Ř Ô Ż Ё Ї Å Ø Ä É Ñ Ã Ü Ï À Æ are found forwards and backwards |
| `selectsHorizontalVerticalDiagonalAndBackward`, `selectsFromEitherEnd`, `overlappingWordsAreBothFindable`, `alreadyFoundAndNoMatch` | selection rules |
| `accentsAreSignificantAndNormalized` | NFD→NFC, ß→ẞ, Cyrillic, É ≠ E, apostrophes and hyphens rejected |
| `snapProducesStraightLinesWithinBounds` | drag snapping and clamping |
| `letterTrailHints`, `hintReplayIsFreeWhenEveryWordHasBothStages` | hint stages, cost, no hints left, free replay |
| `exactRestoreAfterProcessRestart` | a 15 × 15 game mid-play is written to disk, read back cold, and equals the original |
| `profileAndProgressRoundTrip`, `completionCountsOnceAndUnlocksAchievements` | saves, no double counting, all 10 achievement thresholds |

### Manual device checklist

- **Compact phone.** Use a 360 × 640 dp emulator or a Pixel 4a.
  - Levels 1, 13 and 31: the board fits, the word list scrolls, and pinch-zoom
    works on 15 × 15.
  - Landscape: the board sits beside the word list.
- **Tablet.** Use 7" (Nexus 7, 600 dp) and 10" (Pixel Tablet) in portrait and
  landscape.
- **Process death.** Find a word, then run
  `adb shell am kill com.gridaveli.wordsearch` with the app in the background.
  Reopen it and tap Continue. The board, found words and hint count should match.
- **Offline.** Turn on airplane mode, play and complete a level, then go back
  online with Play Games configured. The pending score and achievements should
  sync.
- **Settings.** Switch the puzzle language and check that each language keeps its
  own level. Check dark and light themes, and sound and vibration on and off.
