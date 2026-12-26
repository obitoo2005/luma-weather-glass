# Luma Weather

A native, standalone Android weather app with an illustrated mountain lake and refractive glass controls. It runs on Android 12 through 17 (API 31–37) with OpenGL ES 3.0.

[Download the signed APK](https://github.com/obitoo2005/luma-weather-glass/releases/latest/download/Luma-Weather.apk) · [Releases and verification files](https://github.com/obitoo2005/luma-weather-glass/releases) · [GitHub Actions](https://github.com/obitoo2005/luma-weather-glass/actions)

## Explore the app

- Tap **Search** to find a city. Selecting a result saves it on this device. The first launch opens Karachi without requesting GPS access.
- Swipe the hourly strip to view the next 24 hours. Tap an hour or drag the panel upward to inspect rain probability, sun times, UV and pressure. Swipe down to collapse it.
- Open **Week** for daily ranges and tap a day for details. **Places** lets you change cities or remove a saved location.
- Tap the temperature to switch units. Tap the date below the city to refresh.
- Use the sliders icon for automatic, day, dusk and night skies, glass tint, quality, haptics and motion. Try Dusk with motion enabled, then drag the panel across the ridges.

## Rendering

The same OpenGL ES 3 renderer runs on all supported versions. An original landscape is rasterized when the sky changes. A fragment shader samples that scene through signed-distance rounded surfaces. The edge normal changes the sample position, with separate red and blue offsets, mipmapped blur, tint, specular light and shadows. The lake ripples with time, and gravity sensor readings move the highlights on supported devices. Text and weather symbols are drawn by the Android Canvas layer.

Eco reduces sampling and the idle redraw rate. Balanced adds color separation. Ultra uses extra blur samples. Switch off motion to stop idle animation. Performance depends on the device GPU.

## Data and privacy

Forecasts and place searches use [Open-Meteo](https://open-meteo.com/) and its [Geocoding API](https://open-meteo.com/en/docs/geocoding-api) with location data from GeoNames. Forecast data is attributed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Luma rounds values, converts units, maps weather codes to illustrations and displays times local to the selected city. The test fixture is an Open-Meteo response for Tokyo.

Luma sends the typed search term or selected coordinates to those endpoints over HTTPS. It stores preferences and the last successful forecast per saved city on the device. The first forecast requires internet access. A **Saved** timestamp marks cached results when a refresh fails. There are no ads, accounts, analytics or background location services.

Typography uses [Inter](INTER-LICENSE.txt). The artwork, weather symbols and glass shader are original. Luma is independent of Apple.

## Build and verification

The Android Studio project uses Kotlin, Gradle 9.5, Java 17 and Android SDK 37. The [APK workflow](.github/workflows/android.yml) runs the JVM tests, builds the release, verifies the signature with apksigner and uploads the APK with a SHA-256 checksum. Signing uses the repository secrets `LUMA_KEYSTORE` (base64 PKCS12 with alias `luma`) and `LUMA_PASSWORD`. A fork needs its own signing identity.

The [emulator workflow](.github/workflows/screens.yml) takes a successful APK run ID, downloads that exact artifact, verifies its checksum, boots each requested Android version, installs the APK and exercises navigation, touch and search. Screenshots and logs are attached to each job.
