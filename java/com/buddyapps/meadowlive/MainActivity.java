package com.buddyapps.meadowlive;

import android.Manifest;
import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int REQ_COARSE_LOCATION = 101;

    private GLSurfaceView previewGl;
    private MeadowRenderer previewRenderer;
    private LinearLayout topRow;
    private int previewW;
    private int previewH;
    private LinearLayout rootLayout;
    private LinearLayout controlsWrap;
    private Button fullPreviewBtn;
    private boolean fullPreviewMode = false;

    private TextView statusText;
    private TextView timeValueText;
    private TextView moonValueText;
    private TextView frostValueText;
    private Switch autoLocSwitch;
    private EditText latInput;
    private EditText lonInput;
    private Button applyLocBtn;
    private Button syncBtn;
    private Switch fpsSwitch;
    private boolean updatingUi = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WeatherSyncJobService.schedule(this);

        LinearLayout root = new LinearLayout(this);
        rootLayout = root;
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D131C"));
        int topPad = getStatusBarHeight() + dp(8);
        root.setPadding(dp(12), topPad, dp(12), dp(12));

        // Top Row: True Phone-Aspect Live Preview Card on Left + Action Controls on Right
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int screenH = getResources().getDisplayMetrics().heightPixels;
        previewH = (int) (screenH * 0.42f);
        previewW = Math.max(dp(140), Math.round(previewH * ((float) screenW / (float) screenH)));

        topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        previewBox = new FrameLayout(this);
        previewBox.setBackground(roundedBox("#16202E", 16));
        previewBox.setPadding(dp(2), dp(2), dp(2), dp(2));
        previewGl = new GLSurfaceView(this);
        previewGl.setEGLContextClientVersion(2);
        previewRenderer = new MeadowRenderer(this);
        previewGl.setRenderer(previewRenderer);
        previewGl.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        previewBox.addView(previewGl, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        fullPreviewBtn = new Button(this);
        fullPreviewBtn.setText("Full Screen");
        fullPreviewBtn.setAllCaps(false);
        fullPreviewBtn.setTextColor(Color.WHITE);
        fullPreviewBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        fullPreviewBtn.setBackground(roundedBox("#770D131C", 8));
        fullPreviewBtn.setPadding(dp(8), dp(2), dp(8), dp(2));
        FrameLayout.LayoutParams fpLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(26));
        fpLp.gravity = Gravity.TOP | Gravity.END;
        fpLp.topMargin = dp(6);
        fpLp.rightMargin = dp(6);
        previewBox.addView(fullPreviewBtn, fpLp);
        fullPreviewBtn.setOnClickListener(v -> toggleFullPreview());

        LinearLayout.LayoutParams prevLp = new LinearLayout.LayoutParams(previewW, previewH);
        prevLp.rightMargin = dp(12);
        topRow.addView(previewBox, prevLp);

        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.VERTICAL);
        rightCol.setGravity(Gravity.CENTER_VERTICAL);

        Button setWallBtn = makeActionButton("Set Live Wallpaper", "#2D6CDF");
        setWallBtn.setOnClickListener(v -> openWallpaperPicker());
        syncBtn = makeActionButton("Sync Weather", "#253447");
        syncBtn.setOnClickListener(v -> triggerWeatherSync());

        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        b1.bottomMargin = dp(8);
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        b2.bottomMargin = dp(10);
        rightCol.addView(setWallBtn, b1);
        rightCol.addView(syncBtn, b2);

        statusText = new TextView(this);
        statusText.setTextColor(Color.parseColor("#9DB4CC"));
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        rightCol.addView(statusText);

        topRow.addView(rightCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topLp.bottomMargin = dp(10);
        root.addView(topRow, topLp);

        controlsWrap = new LinearLayout(this);
        controlsWrap.setOrientation(LinearLayout.VERTICAL);
        root.addView(controlsWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        // Scrollable Settings Panel
        ScrollView scroll = new ScrollView(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(panel, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        controlsWrap.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        WallpaperPrefs.Snapshot snap = WallpaperPrefs.read(this);

        // --- Section: Preview / Override Mode ---
        LinearLayout overrideCard = makeCard(panel, "Preview & Override Mode");

        // Weather selector
        TextView wLbl = makeLabel("Weather State");
        overrideCard.addView(wLbl);
        Spinner weatherSpinner = new Spinner(this);
        WeatherState[] states = WeatherState.values();
        String[] labels = new String[states.length];
        int selectedIdx = 0;
        for (int i = 0; i < states.length; i++) {
            labels[i] = states[i].label;
            if (states[i].id == snap.overrideWeatherId) selectedIdx = i;
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        weatherSpinner.setAdapter(adapter);
        weatherSpinner.setSelection(selectedIdx);
        weatherSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (updatingUi) return;
                if (view instanceof TextView) ((TextView) view).setTextColor(Color.WHITE);
                WallpaperPrefs.setOverrideWeather(MainActivity.this, states[pos]);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        overrideCard.addView(weatherSpinner);

        // Time of Day override
        Switch timeSwitch = makeSwitchRow(overrideCard, "Manual Time of Day", snap.overrideTimeEnabled);
        timeValueText = makeSubLabel(formatHour(snap.overrideTimeHours));
        overrideCard.addView(timeValueText);
        SeekBar timeSeek = new SeekBar(this);
        timeSeek.setMax(96); // 15-min increments
        timeSeek.setProgress(Math.round(snap.overrideTimeHours * 4.0f));
        timeSeek.setEnabled(snap.overrideTimeEnabled);
        overrideCard.addView(timeSeek);

        timeSwitch.setOnCheckedChangeListener((b, checked) -> {
            timeSeek.setEnabled(checked);
            float h = timeSeek.getProgress() / 4.0f;
            WallpaperPrefs.setOverrideTime(this, checked, h);
        });
        timeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                float h = p / 4.0f;
                timeValueText.setText(formatHour(h));
                if (fromUser) {
                    if (!timeSwitch.isChecked()) timeSwitch.setChecked(true);
                    WallpaperPrefs.setOverrideTime(MainActivity.this, true, h);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });

        // Moon Phase override
        Switch moonSwitch = makeSwitchRow(overrideCard, "Manual Moon Phase", snap.overrideMoonEnabled);
        moonValueText = makeSubLabel(formatMoon(snap.overrideMoonPhase));
        overrideCard.addView(moonValueText);
        SeekBar moonSeek = new SeekBar(this);
        moonSeek.setMax(100);
        moonSeek.setProgress(Math.round(snap.overrideMoonPhase * 100.0f));
        moonSeek.setEnabled(snap.overrideMoonEnabled);
        overrideCard.addView(moonSeek);

        moonSwitch.setOnCheckedChangeListener((b, checked) -> {
            moonSeek.setEnabled(checked);
            float ph = moonSeek.getProgress() / 100.0f;
            WallpaperPrefs.setOverrideMoon(this, checked, ph);
        });
        moonSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                float ph = p / 100.0f;
                moonValueText.setText(formatMoon(ph));
                if (fromUser) {
                    if (!moonSwitch.isChecked()) moonSwitch.setChecked(true);
                    WallpaperPrefs.setOverrideMoon(MainActivity.this, true, ph);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });

        // --- Section: Climate & Performance ---
        LinearLayout climateCard = makeCard(panel, "Climate & Performance");
        frostValueText = makeSubLabel(String.format(Locale.US, "Frost trigger threshold: %.0f°C", snap.frostThresholdC));
        climateCard.addView(frostValueText);
        SeekBar frostSeek = new SeekBar(this);
        frostSeek.setMax(12); // 0°C .. 12°C
        frostSeek.setProgress(Math.round(snap.frostThresholdC));
        frostSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                frostValueText.setText(String.format(Locale.US, "Frost trigger threshold: %d°C", p));
                if (fromUser) WallpaperPrefs.setFrostThreshold(MainActivity.this, p);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        climateCard.addView(frostSeek);

        fpsSwitch = makeSwitchRow(climateCard, "60 FPS Smooth Mode (off = 30 FPS Battery)", snap.fpsCap >= 60);
        fpsSwitch.setOnCheckedChangeListener((b, checked) -> WallpaperPrefs.setFpsCap(this, checked ? 60 : 30));

        // --- Section: Location ---
        LinearLayout locCard = makeCard(panel, "Location (Open-Meteo)");
        autoLocSwitch = makeSwitchRow(locCard, "Auto Coarse Location", snap.autoLocation);
        LinearLayout coordRow = new LinearLayout(this);
        coordRow.setOrientation(LinearLayout.HORIZONTAL);
        latInput = makeNumberInput("Latitude", String.format(Locale.US, "%.4f", snap.latitude));
        lonInput = makeNumberInput("Longitude", String.format(Locale.US, "%.4f", snap.longitude));
        LinearLayout.LayoutParams cLp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cLp1.rightMargin = dp(8);
        LinearLayout.LayoutParams cLp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        coordRow.addView(latInput, cLp1);
        coordRow.addView(lonInput, cLp2);
        locCard.addView(coordRow);

        applyLocBtn = makeActionButton("Save Coordinates & Sync", "#253447");
        LinearLayout.LayoutParams apLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        apLp.topMargin = dp(8);
        locCard.addView(applyLocBtn, apLp);

        updateLocationControls(snap.autoLocation);

        autoLocSwitch.setOnCheckedChangeListener((b, checked) -> {
            if (updatingUi) return;
            WallpaperPrefs.setAutoLocation(this, checked);
            updateLocationControls(checked);
            if (checked) {
                if (!OpenMeteoClient.hasCoarseLocationPermission(this)) {
                    requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_COARSE_LOCATION);
                } else {
                    triggerWeatherSync();
                }
            }
        });

        applyLocBtn.setOnClickListener(v -> {
            try {
                double lat = Double.parseDouble(latInput.getText().toString().trim());
                double lon = Double.parseDouble(lonInput.getText().toString().trim());
                if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
                    Toast.makeText(this, "Enter valid latitude (-90..90) and longitude (-180..180)", Toast.LENGTH_SHORT).show();
                    return;
                }
                WallpaperPrefs.setAutoLocation(this, false);
                autoLocSwitch.setChecked(false);
                updateLocationControls(false);
                WallpaperPrefs.setManualCoordinates(this, lat, lon, "Manual");
                triggerWeatherSync();
            } catch (NumberFormatException e) {
                Toast.makeText(this, "Invalid numbers", Toast.LENGTH_SHORT).show();
            }
        });

        setContentView(root);
        refreshStatusLine();

        // Auto-sync on launch if stale
        if (System.currentTimeMillis() - snap.cachedWeatherTimeMs > 30L * 60L * 1000L) {
            triggerWeatherSync();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (previewGl != null) previewGl.onResume();
        refreshStatusLine();
    }

    @Override
    protected void onPause() {
        if (previewGl != null) previewGl.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (previewRenderer != null) previewRenderer.release();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_COARSE_LOCATION) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) {
                triggerWeatherSync();
            } else {
                Toast.makeText(this, "Location denied — using manual coordinates", Toast.LENGTH_SHORT).show();
                updatingUi = true;
                autoLocSwitch.setChecked(false);
                updatingUi = false;
                WallpaperPrefs.setAutoLocation(this, false);
                updateLocationControls(false);
            }
        }
    }

    private void updateLocationControls(boolean auto) {
        boolean manual = !auto;
        latInput.setEnabled(manual);
        lonInput.setEnabled(manual);
        latInput.setAlpha(manual ? 1.0f : 0.55f);
        lonInput.setAlpha(manual ? 1.0f : 0.55f);
    }

    private void triggerWeatherSync() {
        syncBtn.setEnabled(false);
        syncBtn.setText("Syncing…");
        new Thread(() -> {
            OpenMeteoClient.SyncResult res = OpenMeteoClient.fetchAndStore(getApplicationContext());
            runOnUiThread(() -> {
                syncBtn.setEnabled(true);
                syncBtn.setText("Sync Weather");
                WallpaperPrefs.Snapshot s = WallpaperPrefs.read(MainActivity.this);
                updatingUi = true;
                latInput.setText(String.format(Locale.US, "%.4f", s.latitude));
                lonInput.setText(String.format(Locale.US, "%.4f", s.longitude));
                updatingUi = false;
                refreshStatusLine();
                Toast.makeText(MainActivity.this, res.message, Toast.LENGTH_SHORT).show();
            });
        }).start();
    }

    private void refreshStatusLine() {
        WallpaperPrefs.Snapshot s = WallpaperPrefs.read(this);
        WeatherState eff = WeatherState.fromOpenMeteo(s.cachedWmoCode, s.cachedTempC, s.cachedSnowfallCm, s.frostThresholdC);
        String timeStr = s.cachedWeatherTimeMs == 0L
                ? "never synced"
                : new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(s.cachedWeatherTimeMs));
        statusText.setText(String.format(
                Locale.US,
                "Live: %.1f°C · %s · Wind %.0f km/h · %s (%s)",
                s.cachedTempC, eff.label, s.cachedWindSpeedKmh, s.locationSource, timeStr
        ));
    }

    private FrameLayout previewBox;

    private void toggleFullPreview() {
        fullPreviewMode = !fullPreviewMode;
        if (fullPreviewMode) {
            controlsWrap.setVisibility(View.GONE);
            topRow.getChildAt(1).setVisibility(View.GONE);
            rootLayout.setPadding(0, 0, 0, 0);
            previewBox.setPadding(0, 0, 0, 0);
            topRow.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            previewBox.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            fullPreviewBtn.setText("Exit Full");
            FrameLayout.LayoutParams fpLp = (FrameLayout.LayoutParams) fullPreviewBtn.getLayoutParams();
            fpLp.topMargin = getStatusBarHeight() + dp(8);
            fullPreviewBtn.setLayoutParams(fpLp);
        } else {
            controlsWrap.setVisibility(View.VISIBLE);
            topRow.getChildAt(1).setVisibility(View.VISIBLE);
            rootLayout.setPadding(dp(12), getStatusBarHeight() + dp(8), dp(12), dp(12));
            previewBox.setPadding(dp(2), dp(2), dp(2), dp(2));
            LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            topLp.bottomMargin = dp(10);
            topRow.setLayoutParams(topLp);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(previewW, previewH);
            lp.rightMargin = dp(12);
            previewBox.setLayoutParams(lp);
            fullPreviewBtn.setText("Full Screen");
            FrameLayout.LayoutParams fpLp = (FrameLayout.LayoutParams) fullPreviewBtn.getLayoutParams();
            fpLp.topMargin = dp(6);
            fullPreviewBtn.setLayoutParams(fpLp);
        }
    }

    private void openWallpaperPicker() {
        try {
            Intent intent = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
            intent.putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    new ComponentName(this, MeadowWallpaperService.class)
            );
            startActivity(intent);
        } catch (Exception e) {
            try {
                startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
            } catch (Exception e2) {
                Toast.makeText(this, "Open Android Wallpaper settings and select Meadow Sky Live", Toast.LENGTH_LONG).show();
            }
        }
    }

    private LinearLayout makeCard(LinearLayout parent, String title) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundedBox("#16202E", 14));
        card.setPadding(dp(12), dp(10), dp(12), dp(12));

        TextView hdr = new TextView(this);
        hdr.setText(title);
        hdr.setTextColor(Color.parseColor("#E6EFFA"));
        hdr.setTypeface(null, Typeface.BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        hdr.setPadding(0, 0, 0, dp(6));
        card.addView(hdr);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        parent.addView(card, lp);
        return card;
    }

    private Switch makeSwitchRow(LinearLayout parent, String label, boolean checked) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(4));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.parseColor("#D5E1EE"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(checked);
        row.addView(sw);
        parent.addView(row);
        return sw;
    }

    private TextView makeLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#D5E1EE"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setPadding(0, dp(2), 0, dp(2));
        return tv;
    }

    private TextView makeSubLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#8CA3BC"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setPadding(0, dp(2), 0, dp(2));
        return tv;
    }

    private EditText makeNumberInput(String hint, String val) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(val);
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(Color.parseColor("#6E8299"));
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        et.setBackground(roundedBox("#0E1520", 8));
        et.setPadding(dp(10), dp(8), dp(10), dp(8));
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        return et;
    }

    private Button makeActionButton(String text, String hexColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setBackground(roundedBox(hexColor, 10));
        return b;
    }

    private GradientDrawable roundedBox(String hex, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(hex));
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private int getStatusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
    }

    private static String formatHour(float hours) {
        int totalMin = Math.round(hours * 60.0f) % (24 * 60);
        int h = totalMin / 60;
        int m = totalMin % 60;
        return String.format(Locale.US, "Time: %02d:%02d", h, m);
    }

    private static String formatMoon(float phase) {
        int pct = Math.round(phase * 100.0f);
        String name;
        if (phase < 0.06f || phase > 0.94f) name = "New Moon";
        else if (phase < 0.22f) name = "Waxing Crescent";
        else if (phase < 0.28f) name = "First Quarter";
        else if (phase < 0.44f) name = "Waxing Gibbous";
        else if (phase < 0.56f) name = "Full Moon";
        else if (phase < 0.72f) name = "Waning Gibbous";
        else if (phase < 0.78f) name = "Last Quarter";
        else name = "Waning Crescent";
        return String.format(Locale.US, "Moon Phase: %d%% (%s)", pct, name);
    }
}
