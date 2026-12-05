# SafeSpot - community safety reporting for Android

[![License](https://img.shields.io/badge/license-Apache%202.0-green?style=flat-square)](LICENSE)
![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?style=flat-square)
![Language](https://img.shields.io/badge/language-Java-orange?style=flat-square)
![Tests](https://img.shields.io/badge/tests-34%20passing-2ea44f?style=flat-square)

SafeSpot lets people report an incident where it happens (text or voice memo, photo, position, date)
and see, on a clustered Google Map, the reports that a moderator has validated.

It is the Android client of **[SafeSpotAPI](https://github.com/ybitite/SafeSpotAPI)** (ASP.NET Core,
SQL Server), which stores the reports and provides the moderation panel.

> **Résumé en français.** SafeSpot est une application Android (Java) de signalement d'incidents :
> l'utilisateur envoie un signalement (texte ou mémo vocal, photo prise ou choisie, position GPS ou
> adresse saisie, date), un modérateur le valide dans le panneau de SafeSpotAPI, puis il apparaît sur
> une carte Google Maps avec regroupement des marqueurs et dans une liste consultable hors ligne, avec le
> commentaire du modérateur et le mémo vocal à écouter. Projet personnel de février à mai 2025, terminé
> en novembre 2026. Pour l'essayer : lancer SafeSpotAPI en local (`dotnet run`), puis l'application dans
> l'émulateur ; la clé Google Maps se met dans `local.properties` (voir `local.properties.example`).

## Screenshots

| Dashboard | Report detail (moderator comment) | New report |
|---|---|---|
| ![Dashboard](docs/screenshots/dashboard.png) | ![Report detail](docs/screenshots/report-detail.png) | ![Add report](docs/screenshots/add-report.png) |

Taken on the emulator against a local SafeSpotAPI with its demo data (device language: French).
The map screen needs a Google Maps key; without one the app shows a banner explaining it.

## Features

- **Map of validated reports** with marker clustering (colour and size by number of reports), custom map
  style, info window with photo, date and moderator comment; tap it for the full report.
- **Report detail**: photo full screen, description, moderator comment, voice memo player.
- **Report an incident**: text description *or* voice memo (AAC), photo taken with the camera or picked
  from the gallery, current GPS position *or* a typed address (geocoded off the main thread), date and
  time (never in the future).
- **Dashboard**: validated reports with search, sort by date, expandable rows with comment and voice
  memo, empty and loading states, error messages that keep the cached list visible.
- **Offline cache**: validated reports are kept in Room and refreshed every 2 hours or on demand; the
  API is read page by page.
- **Reliable uploads**: photos resized and compressed (JPEG, max 1024x768); network and server errors
  retried, refusals (validation, rate limit) explained with the server's message.
- **8 languages**: English, French, German, Italian, Spanish, Arabic, Persian, Chinese.

## Architecture

```
app/src/main/java/ch/y/bitite/safespot/
├── ui/              Fragments (map, dashboard, add report) and the report detail activity
├── viewmodel/       HomeViewModel, DashboardViewModel, AddReportViewModel (LiveData)
├── repository/      ReportRepository = single entry point for the UI
│   ├── ReportRemoteDataSource   paginated download, submission, retry policy, error messages
│   ├── ReportLocalDataSource    Room cache synchronisation
│   └── ReportFileDataSource     copies picked or captured content (content://) to a file
├── network/         Retrofit ApiService, OkHttp client, problem-details error parser
├── model/           Report (sent), ReportValidated (received, Room entity), cluster item
├── di/              Hilt modules (network, repository, database, adapters)
└── utils/           location, image loading and compression, audio player, list and file helpers
```

MVVM with a repository, Hilt for dependency injection, Room for the cache, Retrofit/OkHttp for the API,
RxJava for the periodic refresh, Google Maps SDK and android-maps-utils for clustering.

```
 Android app ──POST /api/reports (multipart)──▶ SafeSpotAPI ──▶ Reports (pending)
      ▲                                              │  a moderator validates in /admin
      └──GET /api/reports (pages) + /uploads/{file}──┘  ValidatedReports
```

## Getting started

### Requirements

- Android Studio (Ladybug or newer), JDK 17, Android SDK 35
- A device or emulator with Android 8.0 (API 26) or newer and Google Play services
- [SafeSpotAPI](https://github.com/ybitite/SafeSpotAPI): `cd SafeSpotAPI && dotnet run` starts it locally
  with demo data on port 5266, the app's default
- Optional: a Google Maps API key (Maps SDK for Android) for the map screen

### Configuration

Secrets and URLs are **not** stored in the code. Copy `local.properties.example` to `local.properties`
(ignored by git) and fill it in:

```properties
sdk.dir=/path/to/Android/Sdk
MAPS_API_KEY=your-google-maps-key
SAFESPOT_API_URL=https://your-safespot-api.example.com/
```

- `MAPS_API_KEY`: create it in the Google Cloud console, enable *Maps SDK for Android* and **restrict it**
  to the package `ch.y.bitite.safespot` and your signing certificate.
- `SAFESPOT_API_URL`: base URL of SafeSpotAPI. Default `http://10.0.2.2:5266/`, i.e. the API running on
  your computer as seen from the Android emulator. Plain HTTP is only allowed for `10.0.2.2` and
  `localhost` (`res/xml/network_security_config.xml`); use HTTPS everywhere else.

Both values can also be passed as environment variables (handy for CI).

### Build, test, run

```bash
./gradlew assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # 34 JVM unit tests
./gradlew lintDebug              # Android lint (0 errors)
./gradlew installDebug           # install on a connected device or emulator
```

Or open the project in Android Studio and press *Run*.

## Usage

1. The map shows the validated reports (centred on Bern, then on your position). Zoom to split
   clusters, tap a marker, then its info window for the full report.
2. **Add**: write a description or record a voice memo, take or pick a photo, keep your position or
   type an address, adjust the date and time, then send. The report waits for moderation.
3. Once a moderator validates it in the SafeSpotAPI panel, it appears on the map and in the dashboard
   with the moderator's comment.
4. **Dashboard**: search, sort by date, tap a row to expand it and play the voice memo.

## Tests

`app/src/test` (JVM, no device needed):

- `ReportRemoteDataSourceTest`: the real Retrofit/OkHttp stack against MockWebServer: pagination,
  form fields sent, retry of server errors, no retry on validation errors or rate limiting, server
  messages shown to the user.
- `DashboardViewModelTest`, `AddReportViewModelTest`: sort and search kept across refreshes, loading and
  error states, observers removed, report built from the form.
- `ApiErrorParserTest`, `ReportTest`, `ReportListUtilsTest`, `FileUtilsTest`: error parsing, dates
  (including Arabic and Persian locales), list helpers, file-name sanitising.

## CI

`docs/ci/android.yml` runs the tests, lint and the debug build. Move it to `.github/workflows/` to enable
it (the token used for this pull request cannot push workflow files).

## Project status

Personal project written from February to May 2025, completed in November 2026: build repaired,
permissions and lifecycle fixed, secrets moved out of the code, paginated API, voice memo playback,
moderator comments, camera capture, empty/error states, Android 15 edge-to-edge, 34 tests.

Not implemented on purpose: user accounts (reports are anonymous), push notifications.

## License

Apache License 2.0, see [LICENSE](LICENSE).

## Author

Youness Bitite - [y.bitite.ch](https://y.bitite.ch)
