package com.buddyapps.meadowlive;

import java.util.Calendar;
import java.util.TimeZone;

public final class Astronomy {
    public static final float HORIZON_Y = 0.255f;

    public static final class CelestialState {
        public final float hourOfDay;
        public final float sunriseHour;
        public final float sunsetHour;
        public final float sunX;
        public final float sunY;
        public final float sunElevation; // -1..+1 approx

        public final float moonX;
        public final float moonY;
        public final float moonElevation; // -1..+1
        public final float moonPhase;     // 0=New, 0.25=FirstQ, 0.5=Full, 0.75=LastQ
        public final float moonIllum;     // 0..1

        public final float starAngleRad;

        CelestialState(
                float hourOfDay, float sunriseHour, float sunsetHour,
                float sunX, float sunY, float sunElevation,
                float moonX, float moonY, float moonElevation,
                float moonPhase, float moonIllum, float starAngleRad
        ) {
            this.hourOfDay = hourOfDay;
            this.sunriseHour = sunriseHour;
            this.sunsetHour = sunsetHour;
            this.sunX = sunX;
            this.sunY = sunY;
            this.sunElevation = sunElevation;
            this.moonX = moonX;
            this.moonY = moonY;
            this.moonElevation = moonElevation;
            this.moonPhase = moonPhase;
            this.moonIllum = moonIllum;
            this.starAngleRad = starAngleRad;
        }
    }

    private Astronomy() {}

    public static CelestialState compute(WallpaperPrefs.Snapshot snap, long nowMillis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMillis);
        int dayOfYear = cal.get(Calendar.DAY_OF_YEAR);

        float realHour = cal.get(Calendar.HOUR_OF_DAY)
                + cal.get(Calendar.MINUTE) / 60.0f
                + cal.get(Calendar.SECOND) / 3600.0f;

        float hour = snap.overrideTimeEnabled ? clamp(snap.overrideTimeHours, 0.0f, 24.0f) : realHour;

        float sunriseH = snap.cachedSunriseHours;
        float sunsetH = snap.cachedSunsetHours;
        if (sunriseH < 0.0f || sunsetH <= sunriseH) {
            double[] srSs = estimateSunriseSunset(dayOfYear, snap.latitude, snap.longitude, cal.getTimeZone(), nowMillis);
            sunriseH = (float) srSs[0];
            sunsetH = (float) srSs[1];
        }

        // Sun curved arc across sky from sunrise (left-center) to midday (upper-right/center) to sunset (right horizon)
        float dayLen = Math.max(4.0f, sunsetH - sunriseH);
        float solarNoon = (sunriseH + sunsetH) * 0.5f;
        float dayT = (hour - sunriseH) / dayLen; // 0 at sunrise, 1 at sunset

        // Smooth elevation curve: +1 at solar noon, 0 at sunrise/sunset, negative at night
        float sunElev;
        if (hour >= sunriseH && hour <= sunsetH) {
            sunElev = (float) Math.sin(clamp(dayT, 0.0f, 1.0f) * Math.PI);
        } else {
            // Distance in hours from nearest twilight
            float distNight;
            if (hour < sunriseH) {
                float prevSunset = sunsetH - 24.0f;
                float nightLen = sunriseH - prevSunset;
                float nt = (hour - prevSunset) / Math.max(4.0f, nightLen);
                distNight = (float) Math.sin(clamp(nt, 0.0f, 1.0f) * Math.PI);
            } else {
                float nextSunrise = sunriseH + 24.0f;
                float nightLen = nextSunrise - sunsetH;
                float nt = (hour - sunsetH) / Math.max(4.0f, nightLen);
                distNight = (float) Math.sin(clamp(nt, 0.0f, 1.0f) * Math.PI);
            }
            sunElev = -distNight;
        }

        // Map dayT in [0, 1] across a gentle portrait arc (matches sunrise center, midday upper-right, sunset lower-right)
        float arcDay = clamp(dayT, -0.25f, 1.25f);
        float sunX = 0.45f + 0.34f * (float) Math.sin((arcDay - 0.15f) * 1.35);
        if (dayT < 0.0f || dayT > 1.0f) {
            // Keep smooth continuation below horizon
            sunX = 0.45f + 0.34f * (float) Math.sin((arcDay - 0.15f) * 1.35);
        }
        float sunY = HORIZON_Y + sunElev * 0.56f;

        // Moon phase from Julian day (29.53058867-day synodic cycle)
        double jd = nowMillis / 86400000.0 + 2440587.5;
        double synodicMonth = 29.53058867;
        double daysSinceNew = jd - 2451550.1;
        double naturalPhase = (daysSinceNew / synodicMonth) % 1.0;
        if (naturalPhase < 0.0) naturalPhase += 1.0;

        float moonPhase = snap.overrideMoonEnabled ? clamp(snap.overrideMoonPhase, 0.0f, 1.0f) : (float) naturalPhase;
        float moonIllum = 0.5f * (1.0f - (float) Math.cos(2.0 * Math.PI * moonPhase));

        // Moon arc:
        // In natural mode: transit occurs ~ (12 + phase * 24) % 24 hours.
        // In manual moon override mode: place moon gracefully in night sky so user can inspect all phases.
        float moonProgress;
        if (snap.overrideMoonEnabled) {
            // Visible from 18:00 through 06:00 centered at midnight
            float shifted = (hour < 12.0f) ? (hour + 24.0f) : hour;
            moonProgress = (shifted - 18.0f) / 12.0f; // 0 at 18:00, 0.5 at 00:00, 1 at 06:00
        } else {
            double transitH = (solarNoon + moonPhase * 24.0) % 24.0;
            double diff = hour - transitH;
            if (diff > 12.0) diff -= 24.0;
            if (diff < -12.0) diff += 24.0;
            // Visible for ~12.4 hours centered on transit
            moonProgress = (float) ((diff + 6.2) / 12.4);
        }

        float moonElev;
        if (moonProgress >= 0.0f && moonProgress <= 1.0f) {
            moonElev = (float) Math.sin(moonProgress * Math.PI);
        } else {
            float off = moonProgress < 0.0f ? -moonProgress : (moonProgress - 1.0f);
            moonElev = -clamp(off * 1.4f, 0.0f, 1.0f);
        }

        // Keep moon nicely framed near center-horizon at rise/high arc at transit (matches night photo)
        float clampedMP = clamp(moonProgress, -0.2f, 1.2f);
        float moonX = 0.34f + 0.34f * clampedMP;
        float moonY = HORIZON_Y + 0.03f + moonElev * 0.44f;

        // Sidereal star rotation: smooth continuous angle driven by day + hour
        double totalHours = (jd - 2451545.0) * 24.0;
        float starAngle = (float) (((hour * 15.0 + (totalHours * 0.04107)) * Math.PI / 180.0) % (2.0 * Math.PI));

        return new CelestialState(
                hour, sunriseH, sunsetH,
                sunX, sunY, sunElev,
                moonX, moonY, moonElev,
                moonPhase, moonIllum, starAngle
        );
    }

    private static double[] estimateSunriseSunset(int dayOfYear, double latDeg, double lonDeg, TimeZone tz, long nowMillis) {
        double tzOffsetHours = tz.getOffset(nowMillis) / 3600000.0;
        double gamma = 2.0 * Math.PI / 365.0 * (dayOfYear - 1);
        double eqTime = 229.18 * (0.000075
                + 0.001868 * Math.cos(gamma)
                - 0.032077 * Math.sin(gamma)
                - 0.014615 * Math.cos(2 * gamma)
                - 0.040849 * Math.sin(2 * gamma));
        double decl = 0.006918
                - 0.399912 * Math.cos(gamma)
                + 0.070257 * Math.sin(gamma)
                - 0.006758 * Math.cos(2 * gamma)
                + 0.000907 * Math.sin(2 * gamma)
                - 0.002697 * Math.cos(3 * gamma)
                + 0.001480 * Math.sin(3 * gamma);

        double latRad = Math.toRadians(clamp((float) latDeg, -65.0f, 65.0f));
        double cosHa = (Math.cos(Math.toRadians(90.833)) / (Math.cos(latRad) * Math.cos(decl)))
                - Math.tan(latRad) * Math.tan(decl);
        cosHa = Math.max(-0.98, Math.min(0.98, cosHa));
        double haDeg = Math.toDegrees(Math.acos(cosHa));

        double solarNoonMin = 720.0 - 4.0 * lonDeg - eqTime + tzOffsetHours * 60.0;
        double sunriseH = (solarNoonMin - haDeg * 4.0) / 60.0;
        double sunsetH = (solarNoonMin + haDeg * 4.0) / 60.0;
        return new double[]{
                Math.max(3.5, Math.min(9.5, sunriseH)),
                Math.max(15.0, Math.min(21.5, sunsetH))
        };
    }

    public static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
