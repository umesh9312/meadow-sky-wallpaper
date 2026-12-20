package com.buddyapps.meadowlive;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.concurrent.CopyOnWriteArrayList;

public final class WallpaperPrefs {
    private static final String PREF_NAME = "meadow_sky_prefs";

    private static final String KEY_AUTO_LOCATION = "auto_location";
    private static final String KEY_LATITUDE = "latitude";
    private static final String KEY_LONGITUDE = "longitude";
    private static final String KEY_FROST_THRESHOLD = "frost_threshold";
    private static final String KEY_FPS_CAP = "fps_cap";

    private static final String KEY_OVERRIDE_TIME_ENABLED = "override_time_enabled";
    private static final String KEY_OVERRIDE_TIME_HOURS = "override_time_hours";
    private static final String KEY_OVERRIDE_MOON_ENABLED = "override_moon_enabled";
    private static final String KEY_OVERRIDE_MOON_PHASE = "override_moon_phase";
    private static final String KEY_OVERRIDE_WEATHER = "override_weather";

    private static final String KEY_TEMP_C = "cached_temp_c";
    private static final String KEY_WMO_CODE = "cached_wmo_code";
    private static final String KEY_CLOUD_COVER = "cached_cloud_cover";
    private static final String KEY_WIND_KMH = "cached_wind_kmh";
    private static final String KEY_PRECIP_MM = "cached_precip_mm";
    private static final String KEY_SNOWFALL_CM = "cached_snowfall_cm";
    private static final String KEY_SUNRISE_H = "cached_sunrise_h";
    private static final String KEY_SUNSET_H = "cached_sunset_h";
    private static final String KEY_WEATHER_TIME_MS = "cached_weather_time_ms";
    private static final String KEY_LOCATION_SOURCE = "cached_location_source";

    public interface Listener {
        void onPrefsChanged();
    }

    private static final CopyOnWriteArrayList<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    public static void addListener(Listener l) {
        if (l != null && !LISTENERS.contains(l)) {
            LISTENERS.add(l);
        }
    }

    public static void removeListener(Listener l) {
        LISTENERS.remove(l);
    }

    public static void notifyListeners() {
        for (Listener l : LISTENERS) {
            l.onPrefsChanged();
        }
    }

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static final class Snapshot {
        public final boolean autoLocation;
        public final double latitude;
        public final double longitude;
        public final float frostThresholdC;
        public final int fpsCap;

        public final boolean overrideTimeEnabled;
        public final float overrideTimeHours;
        public final boolean overrideMoonEnabled;
        public final float overrideMoonPhase;
        public final int overrideWeatherId;

        public final float cachedTempC;
        public final int cachedWmoCode;
        public final float cachedCloudCover;
        public final float cachedWindSpeedKmh;
        public final float cachedPrecipMm;
        public final float cachedSnowfallCm;
        public final float cachedSunriseHours;
        public final float cachedSunsetHours;
        public final long cachedWeatherTimeMs;
        public final String locationSource;

        Snapshot(SharedPreferences p) {
            autoLocation = p.getBoolean(KEY_AUTO_LOCATION, true);
            latitude = Double.longBitsToDouble(p.getLong(KEY_LATITUDE, Double.doubleToRawLongBits(28.6139)));
            longitude = Double.longBitsToDouble(p.getLong(KEY_LONGITUDE, Double.doubleToRawLongBits(77.2090)));
            frostThresholdC = p.getFloat(KEY_FROST_THRESHOLD, 6.0f);
            fpsCap = p.getInt(KEY_FPS_CAP, 30);

            overrideTimeEnabled = p.getBoolean(KEY_OVERRIDE_TIME_ENABLED, false);
            overrideTimeHours = p.getFloat(KEY_OVERRIDE_TIME_HOURS, 12.0f);
            overrideMoonEnabled = p.getBoolean(KEY_OVERRIDE_MOON_ENABLED, false);
            overrideMoonPhase = p.getFloat(KEY_OVERRIDE_MOON_PHASE, 0.5f);
            overrideWeatherId = p.getInt(KEY_OVERRIDE_WEATHER, WeatherState.AUTO.id);

            cachedTempC = p.getFloat(KEY_TEMP_C, 21.0f);
            cachedWmoCode = p.getInt(KEY_WMO_CODE, 1);
            cachedCloudCover = p.getFloat(KEY_CLOUD_COVER, 0.28f);
            cachedWindSpeedKmh = p.getFloat(KEY_WIND_KMH, 9.0f);
            cachedPrecipMm = p.getFloat(KEY_PRECIP_MM, 0.0f);
            cachedSnowfallCm = p.getFloat(KEY_SNOWFALL_CM, 0.0f);
            cachedSunriseHours = p.getFloat(KEY_SUNRISE_H, -1.0f);
            cachedSunsetHours = p.getFloat(KEY_SUNSET_H, -1.0f);
            cachedWeatherTimeMs = p.getLong(KEY_WEATHER_TIME_MS, 0L);
            locationSource = p.getString(KEY_LOCATION_SOURCE, "Default");
        }

        public WeatherState effectiveWeatherState() {
            WeatherState manual = WeatherState.fromId(overrideWeatherId);
            if (manual != WeatherState.AUTO) {
                return manual;
            }
            return WeatherState.fromOpenMeteo(cachedWmoCode, cachedTempC, cachedSnowfallCm, frostThresholdC);
        }

        public boolean isThunderstorm() {
            return overrideWeatherId == WeatherState.AUTO.id && WeatherState.isThunderstormWmo(cachedWmoCode);
        }
    }

    public static Snapshot read(Context ctx) {
        return new Snapshot(prefs(ctx));
    }

    public static void setAutoLocation(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_AUTO_LOCATION, enabled).apply();
        notifyListeners();
    }

    public static void setManualCoordinates(Context ctx, double lat, double lon, String source) {
        prefs(ctx).edit()
                .putLong(KEY_LATITUDE, Double.doubleToRawLongBits(lat))
                .putLong(KEY_LONGITUDE, Double.doubleToRawLongBits(lon))
                .putString(KEY_LOCATION_SOURCE, source)
                .apply();
        notifyListeners();
    }

    public static void setFrostThreshold(Context ctx, float tempC) {
        prefs(ctx).edit().putFloat(KEY_FROST_THRESHOLD, tempC).apply();
        notifyListeners();
    }

    public static void setFpsCap(Context ctx, int fps) {
        prefs(ctx).edit().putInt(KEY_FPS_CAP, fps >= 60 ? 60 : 30).apply();
        notifyListeners();
    }

    public static void setOverrideTime(Context ctx, boolean enabled, float hours) {
        prefs(ctx).edit()
                .putBoolean(KEY_OVERRIDE_TIME_ENABLED, enabled)
                .putFloat(KEY_OVERRIDE_TIME_HOURS, hours)
                .apply();
        notifyListeners();
    }

    public static void setOverrideMoon(Context ctx, boolean enabled, float phase01) {
        prefs(ctx).edit()
                .putBoolean(KEY_OVERRIDE_MOON_ENABLED, enabled)
                .putFloat(KEY_OVERRIDE_MOON_PHASE, phase01)
                .apply();
        notifyListeners();
    }

    public static void setOverrideWeather(Context ctx, WeatherState state) {
        prefs(ctx).edit().putInt(KEY_OVERRIDE_WEATHER, state.id).apply();
        notifyListeners();
    }

    public static void saveWeather(
            Context ctx,
            float tempC,
            int wmoCode,
            float cloudCover01,
            float windKmh,
            float precipMm,
            float snowfallCm,
            float sunriseH,
            float sunsetH,
            String locationSource
    ) {
        prefs(ctx).edit()
                .putFloat(KEY_TEMP_C, tempC)
                .putInt(KEY_WMO_CODE, wmoCode)
                .putFloat(KEY_CLOUD_COVER, cloudCover01)
                .putFloat(KEY_WIND_KMH, windKmh)
                .putFloat(KEY_PRECIP_MM, precipMm)
                .putFloat(KEY_SNOWFALL_CM, snowfallCm)
                .putFloat(KEY_SUNRISE_H, sunriseH)
                .putFloat(KEY_SUNSET_H, sunsetH)
                .putLong(KEY_WEATHER_TIME_MS, System.currentTimeMillis())
                .putString(KEY_LOCATION_SOURCE, locationSource)
                .apply();
        notifyListeners();
    }
}
