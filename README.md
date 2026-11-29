# SafeSpot - community safety reporting for Android

[![License](https://img.shields.io/badge/license-Apache%202.0-green?style=flat-square)](LICENSE)
![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?style=flat-square)
![Language](https://img.shields.io/badge/language-Java-orange?style=flat-square)

SafeSpot lets people report an incident where it happens (text or voice memo, photo, position, date)
and see, on a clustered Google Map, the reports that a moderator has validated.

It is the Android client of **[SafeSpotAPI](https://github.com/ybitite/SafeSpotAPI)** (ASP.NET Core + SQL Server),
which stores the reports and provides the moderation panel.

> **Résumé en français.** SafeSpot est une application Android (Java) de signalement d'incidents :
> l'utilisateur envoie un signalement (texte ou mémo vocal, photo, position GPS ou adresse saisie,
> date), un modérateur le valide dans le panneau d'administration de SafeSpotAPI, puis il apparaît
> sur une carte Google Maps avec regroupement des marqueurs. Projet personnel réalisé de février à
> mai 2025. Pour le lancer : mettre une clé Google Maps et l'adresse de l'API dans `local.properties`
> (voir `local.properties.example`), puis ouvrir le projet dans Android Studio.

## Features

- **Map of validated reports** with marker clustering (cluster colour and size depend on the number
  of reports), custom map style, info window with photo, full-screen image view.
- **Report an incident**: text description *or* voice memo (AAC), optional photo from the gallery,
  current GPS position *or* a typed address (geocoded), editable date and time.
- **Dashboard**: list of validated reports, search by description, sort by date (toggle), expandable rows.
- **Offline cache**: validated reports are kept in a local Room database, refreshed every 2 hours or on demand.
- **Lighter uploads**: photos are resized and compressed (JPEG, max 1024x768) before sending;
  transient server errors are retried.
- **Localised UI**: English, French, German, Italian, Spanish, Arabic, Persian, Chinese (partial).

## Screenshots

Screenshots will be added from a device configured with a Maps key and a running API
(the map stays blank without a key).

## Architecture

```
app/src/main/java/ch/y/bitite/safespot/
├── ui/              Fragments (map, dashboard, add report) and the full-screen image activity
├── viewmodel/       HomeViewModel, DashboardViewModel, AddReportViewModel (LiveData)
├── repository/      ReportRepository = single entry point for the UI
│   ├── ReportRemoteDataSource   Retrofit calls, image compression, retry policy
│   ├── ReportLocalDataSource    Room cache synchronisation
│   └── ReportFileDataSource     copies picked content (content://) to a file
├── network/         Retrofit ApiService (GET/POST /api/reports), OkHttp client
├── model/           Report (sent), ReportValidated (received, Room entity), cluster item
├── di/              Hilt modules (network, repository, database, adapters)
└── utils/           location helper, image loader (Glide), file and list helpers
```

MVVM with a repository, dependency injection with Hilt, Room for the cache, Retrofit/OkHttp for the API,
RxJava for the periodic refresh, Google Maps SDK and android-maps-utils for clustering.

```
 Android app ──POST /api/reports (multipart)──▶ SafeSpotAPI ──▶ SQL Server: Reports (pending)
      ▲                                              │  a moderator validates in /admin
      └──────GET /api/reports (validated)────────────┘  SQL Server: ValidatedReports
```

## Getting started

### Requirements

- Android Studio (Ladybug or newer), JDK 17, Android SDK 35
- A device or emulator with Android 8.0 (API 26) or newer and Google Play services
- A running [SafeSpotAPI](https://github.com/ybitite/SafeSpotAPI) instance
- A Google Maps API key (Maps SDK for Android)

### Configuration

Secrets and URLs are **not** stored in the code. Copy `local.properties.example` to `local.properties`
(ignored by git) and fill it in:

```properties
sdk.dir=/path/to/Android/Sdk
MAPS_API_KEY=your-google-maps-key
SAFESPOT_API_URL=https://your-safespot-api.example.com/
```

- `MAPS_API_KEY`: create it in the Google Cloud console, enable *Maps SDK for Android* and
  **restrict it** to the package `ch.y.bitite.safespot` and your signing certificate.
- `SAFESPOT_API_URL`: base URL of SafeSpotAPI. Default `http://10.0.2.2:5266/`, i.e. the API running
  on your computer as seen from the Android emulator. Plain HTTP is only allowed for `10.0.2.2` and
  `localhost` (`res/xml/network_security_config.xml`); use HTTPS everywhere else.

Both values can also be passed as environment variables (handy for CI).

### Build and run

```bash
./gradlew assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # JVM unit tests
./gradlew installDebug           # install on a connected device or emulator
```

Or open the project in Android Studio and press *Run*.

## Usage

1. Open the app: the map shows the validated reports (centred on Bern, then on your position).
2. Zoom in to split clusters, tap a marker to see the description, date and photo; tap the info window
   to open the photo full screen.
3. Tap **Add**: write a description or record a voice memo, optionally pick a photo, keep your current
   position or type an address, adjust the date and time, then send.
4. The report stays pending until a moderator validates it in the SafeSpotAPI admin panel; it then
   appears on the map and in the dashboard.
5. In the **Dashboard**, search by description, sort by date, tap a row to expand it.

## Tests

`app/src/test` holds JVM unit tests for the date sent to the API (including Arabic and Persian locales),
the parsing of API dates, the dashboard sort and search logic, and file-name sanitising.

## Project status

Personal project, working end to end (February to May 2025). A maintenance pass in November 2026
repaired the build, the missing microphone permission, permission handling, several crashes and leaks,
and moved the Maps key and the API URL out of the source code.

Not implemented: playing voice memos in the app, user accounts, push notifications, camera capture.

## License

Apache License 2.0, see [LICENSE](LICENSE).

## Author

Youness Bitite - [y.bitite.ch](https://y.bitite.ch)
