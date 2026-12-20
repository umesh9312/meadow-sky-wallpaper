package com.buddyapps.meadowlive;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

public final class OpenMeteoClient {
    public static final class SyncResult {
        public final boolean success;
        public final String message;

        SyncResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    private OpenMeteoClient() {}

    public static boolean hasNetwork(Context ctx) {
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        if (Build.VERSION.SDK_INT >= 23) {
            android.net.Network net = cm.getActiveNetwork();
            if (net == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(net);
            return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        }
        return true;
    }

    public static double[] resolveCoordinates(Context ctx, WallpaperPrefs.Snapshot snap, String[] outSource) {
        double lat = snap.latitude;
        double lon = snap.longitude;
        outSource[0] = "Manual";

        if (snap.autoLocation && hasCoarseLocationPermission(ctx)) {
            LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
            if (lm != null) {
                Location best = null;
                List<String> providers = lm.getProviders(true);
                for (String p : providers) {
                    try {
                        Location loc = lm.getLastKnownLocation(p);
                        if (loc != null && (best == null || loc.getTime() > best.getTime())) {
                            best = loc;
                        }
                    } catch (SecurityException ignored) {
                    }
                }
                if (best != null) {
                    lat = best.getLatitude();
                    lon = best.getLongitude();
                    outSource[0] = "Coarse GPS";
                    WallpaperPrefs.setManualCoordinates(ctx, lat, lon, outSource[0]);
                } else {
                    outSource[0] = snap.locationSource != null ? snap.locationSource : "Default";
                }
            }
        }
        return new double[]{lat, lon};
    }

    public static boolean hasCoarseLocationPermission(Context ctx) {
        return ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static SyncResult fetchAndStore(Context ctx) {
        if (!hasNetwork(ctx)) {
            return new SyncResult(false, "Offline (using cached weather)");
        }

        WallpaperPrefs.Snapshot snap = WallpaperPrefs.read(ctx);
        String[] src = new String[1];
        double[] coords = resolveCoordinates(ctx, snap, src);

        String urlStr = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                        + "&current=temperature_2m,weather_code,precipitation,snowfall,cloud_cover,wind_speed_10m"
                        + "&daily=sunrise,sunset&timezone=auto&forecast_days=1",
                coords[0], coords[1]
        );

        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                return new SyncResult(false, "HTTP " + code + " (using cache)");
            }

            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }
            }

            JSONObject root = new JSONObject(sb.toString());
            JSONObject current = root.getJSONObject("current");
            float tempC = (float) current.optDouble("temperature_2m", snap.cachedTempC);
            int wmo = current.optInt("weather_code", snap.cachedWmoCode);
            float cloud01 = (float) Math.max(0.0, Math.min(1.0, current.optDouble("cloud_cover", 25.0) / 100.0));
            float windKmh = (float) Math.max(0.0, current.optDouble("wind_speed_10m", 8.0));
            float precipMm = (float) Math.max(0.0, current.optDouble("precipitation", 0.0));
            float snowfallCm = (float) Math.max(0.0, current.optDouble("snowfall", 0.0));

            float sunriseH = snap.cachedSunriseHours;
            float sunsetH = snap.cachedSunsetHours;
            JSONObject daily = root.optJSONObject("daily");
            if (daily != null) {
                JSONArray srArr = daily.optJSONArray("sunrise");
                JSONArray ssArr = daily.optJSONArray("sunset");
                if (srArr != null && srArr.length() > 0) {
                    sunriseH = parseIsoTimeHours(srArr.optString(0, ""), sunriseH);
                }
                if (ssArr != null && ssArr.length() > 0) {
                    sunsetH = parseIsoTimeHours(ssArr.optString(0, ""), sunsetH);
                }
            }

            WallpaperPrefs.saveWeather(
                    ctx, tempC, wmo, cloud01, windKmh, precipMm, snowfallCm, sunriseH, sunsetH, src[0]
            );
            WeatherState resolved = WeatherState.fromOpenMeteo(wmo, tempC, snowfallCm, snap.frostThresholdC);
            return new SyncResult(true, String.format(Locale.US, "%.1f°C · %s", tempC, resolved.label));
        } catch (Exception e) {
            return new SyncResult(false, "Sync error: " + e.getClass().getSimpleName());
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static float parseIsoTimeHours(String iso, float fallback) {
        // Format: 2026-12-20T07:08
        int tIdx = iso.indexOf('T');
        if (tIdx < 0 || tIdx + 5 >= iso.length()) return fallback;
        try {
            String hm = iso.substring(tIdx + 1);
            String[] parts = hm.split(":");
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1].substring(0, 2));
            return h + m / 60.0f;
        } catch (Exception ignored) {
            return fallback;
        }
    }
}
