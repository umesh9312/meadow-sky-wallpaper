# Meadow Sky Live Wallpaper

<p align="center">
  <img src="res/drawable-nodpi/meadow_grass.png" alt="Green meadow wallpaper preview" width="720">
</p>

<p align="center">
  <strong>A native Android live wallpaper that turns the time, weather, and seasons into a living sky.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/OpenGL-ES%202.0-5586A4?style=for-the-badge&logo=opengl&logoColor=white" alt="OpenGL ES 2.0">
  <img src="https://img.shields.io/badge/Version-2.1-blue?style=for-the-badge" alt="Version 2.1">
</p>

## About

**Meadow Sky** is a native Android live wallpaper built with OpenGL ES 2.0. Its animated daytime scene changes with the sun and moon, moving clouds, rotating constellations, and seasonal meadow textures. It also syncs local weather from Open-Meteo and smoothly changes between six weather effects.

Package: `com.buddyapps.meadowlive`

## Highlights

- Dynamic daylight cycle with a moving sun and moon arc
- Accurate moon phase display and slowly rotating constellations
- Green meadow and snowy winter scenery
- Natural wind sway for grass and treeline layers
- Six smooth weather transitions
- Live weather synchronization with Open-Meteo
- Interactive live preview and settings interface
- Lightweight native rendering with Android wallpaper APIs
- Optimized for Android 8.0 (API 26) and newer

## Visual Preview

| Meadow | Winter |
|:---:|:---:|
| ![Green meadow](res/drawable-nodpi/meadow_grass.png) | ![Snowy meadow](res/drawable-nodpi/meadow_snow.png) |

| Treeline | Snowy treeline |
|:---:|:---:|
| ![Treeline](res/drawable-nodpi/treeline.png) | ![Snowy treeline](res/drawable-nodpi/treeline_snow.png) |

| Moving clouds | Moon |
|:---:|:---:|
| ![Cloud texture](res/drawable-nodpi/clouds_tile.png) | ![Moon texture](res/drawable-nodpi/moon.png) |

## Weather and Atmosphere

The wallpaper periodically checks local weather using `JobScheduler` and Open-Meteo. Scene changes are blended smoothly instead of switching abruptly, keeping the landscape calm and natural.

**Supported weather scenes**

- Clear
- Cloudy
- Rain
- Snow
- Fog
- Storm

## Technical Details

| Detail | Value |
|---|---|
| Platform | Android |
| Minimum SDK | API 26 (Android 8.0) |
| Rendering | OpenGL ES 2.0 |
| Weather API | Open-Meteo |
| Wallpaper service | `WallpaperService` |
| Weather scheduler | `JobScheduler` |
| Current version | 2.1 |
| Build version code | 6 |

## Installation

1. Download or build the Android APK.
2. Install the APK on an Android 8.0 or newer device.
3. Open **Meadow Sky** from the app launcher.
4. Choose **Set wallpaper** or open the live wallpaper picker.
5. Select **Meadow Sky Live** and apply it to the home or lock screen where supported.

APK files are ignored by Git and should be distributed through a GitHub Release.

## Project Structure

```text
AndroidManifest.xml       App and live wallpaper service declarations
app.properties            Version and minimum Android SDK settings
res/drawable-nodpi/       Wallpaper textures and layer assets
res/drawable/             Adaptive launcher icon
res/values/               App names and wallpaper description
res/xml/                  Live wallpaper metadata
```

## Permissions

- `INTERNET` - request current weather data
- `ACCESS_NETWORK_STATE` - avoid network updates when offline
- `ACCESS_COARSE_LOCATION` - determine the local weather location
- Live Wallpaper binding - required to register and render the wallpaper service

## Requirements

- Android 8.0 or later
- A device with OpenGL ES 2.0 support
- Internet access for automatic weather updates
