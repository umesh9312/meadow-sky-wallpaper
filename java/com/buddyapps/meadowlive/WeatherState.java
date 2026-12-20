package com.buddyapps.meadowlive;

public enum WeatherState {
    AUTO(-1, "Auto (Live Weather)"),
    CLEAR(0, "Clear / Sunny"),
    CLOUDY(1, "Cloudy / Overcast"),
    RAIN(2, "Rain / Thunderstorm"),
    FOG(3, "Fog / Mist"),
    FROST(4, "Severe Cold / Frost"),
    SNOW(5, "Snowfall");

    public final int id;
    public final String label;

    WeatherState(int id, String label) {
        this.id = id;
        this.label = label;
    }

    public static WeatherState fromId(int id) {
        for (WeatherState s : values()) {
            if (s.id == id) return s;
        }
        return AUTO;
    }

    public static WeatherState fromOpenMeteo(int wmoCode, float tempC, float snowfallCm, float frostThresholdC) {
        if (snowfallCm > 0.05f || (wmoCode >= 71 && wmoCode <= 77) || wmoCode == 85 || wmoCode == 86) {
            return SNOW;
        }
        if (wmoCode == 45 || wmoCode == 48) {
            return FOG;
        }
        if ((wmoCode >= 51 && wmoCode <= 67) || (wmoCode >= 80 && wmoCode <= 82) || (wmoCode >= 95 && wmoCode <= 99)) {
            return RAIN;
        }
        if (tempC <= frostThresholdC) {
            return FROST;
        }
        if (wmoCode == 2 || wmoCode == 3) {
            return CLOUDY;
        }
        return CLEAR;
    }

    public static boolean isThunderstormWmo(int wmoCode) {
        return wmoCode >= 95 && wmoCode <= 99;
    }
}
