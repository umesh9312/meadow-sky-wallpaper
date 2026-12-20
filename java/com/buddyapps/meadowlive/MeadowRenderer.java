package com.buddyapps.meadowlive;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public final class MeadowRenderer implements GLSurfaceView.Renderer {
    private final Context appContext;
    private volatile WallpaperPrefs.Snapshot snapshot;
    private final WallpaperPrefs.Listener prefListener = this::reloadPrefs;

    private int width = 1080;
    private int height = 1920;
    private float aspect = 9.0f / 16.0f;

    // Programs
    private ShaderProgram skyProg;
    private ShaderProgram cloudProg;
    private ShaderProgram treeProg;
    private ShaderProgram meadowProg;
    private ShaderProgram particleProg;

    // HD Texture IDs
    private int texMoon;
    private int texCloud;
    private int texTree;
    private int texTreeSnow;
    private int texMeadow;
    private int texMeadowSnow;

    // Buffers
    private FloatBuffer quadBuf;
    private FloatBuffer rainBuf;
    private int rainVertexCount;
    private FloatBuffer snowBuf;
    private int snowVertexCount;

    // Smooth continuous phase state
    private long lastFrameNs = 0L;
    private float cloudScroll = 0.0f;   // wraps [0, 1.0)
    private float mistScroll = 0.0f;    // wraps [0, 1.0)
    private float windPhase = 0.0f;     // wraps [0, 2*PI*4)
    private float twinklePhase = 0.0f;  // wraps [0, 2*PI*4)
    private float rainScroll = 0.0f;    // wraps [0, 6.0)
    private float snowScroll = 0.0f;    // wraps [0, 6.0)
    private float snowWobble = 0.0f;    // wraps [0, 2*PI*4)

    // Smooth weather blending weights (~4s transition)
    private float curCloudy = 0.0f;
    private float curRain = 0.0f;
    private float curFog = 0.0f;
    private float curFrost = 0.0f;
    private float curSnow = 0.0f;
    private float curCloudCover = 0.25f;
    private float curWindSpeed = 8.0f;
    private boolean weightsInitialized = false;

    private float thunderFlash = 0.0f;
    private float nextThunderSec = 11.0f;
    private final Random rng = new Random(42L);

    public MeadowRenderer(Context ctx) {
        this.appContext = ctx.getApplicationContext();
        this.snapshot = WallpaperPrefs.read(appContext);
        WallpaperPrefs.addListener(prefListener);
    }

    public void reloadPrefs() {
        this.snapshot = WallpaperPrefs.read(appContext);
    }

    public void release() {
        WallpaperPrefs.removeListener(prefListener);
        if (skyProg != null) skyProg.release();
        if (cloudProg != null) cloudProg.release();
        if (treeProg != null) treeProg.release();
        if (meadowProg != null) meadowProg.release();
        if (particleProg != null) particleProg.release();
        int[] texIds = {texMoon, texCloud, texTree, texTreeSnow, texMeadow, texMeadowSnow};
        GLES20.glDeleteTextures(texIds.length, texIds, 0);
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);

        skyProg = new ShaderProgram(Shaders.QUAD_VERT, Shaders.SKY_FRAG);
        cloudProg = new ShaderProgram(Shaders.QUAD_VERT, Shaders.CLOUD_FRAG);
        treeProg = new ShaderProgram(Shaders.QUAD_VERT, Shaders.TREELINE_FRAG);
        meadowProg = new ShaderProgram(Shaders.QUAD_VERT, Shaders.MEADOW_FRAG);
        particleProg = new ShaderProgram(Shaders.PARTICLE_VERT, Shaders.PARTICLE_FRAG);

        texMoon = TextureLoader.loadDrawable(appContext, R.drawable.moon, false);
        texCloud = TextureLoader.loadDrawable(appContext, R.drawable.clouds_tile, true);
        texTree = TextureLoader.loadDrawable(appContext, R.drawable.treeline, false);
        texTreeSnow = TextureLoader.loadDrawable(appContext, R.drawable.treeline_snow, false);
        texMeadow = TextureLoader.loadDrawable(appContext, R.drawable.meadow_grass, true);
        texMeadowSnow = TextureLoader.loadDrawable(appContext, R.drawable.meadow_snow, true);

        buildBuffers();
        lastFrameNs = System.nanoTime();
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int w, int h) {
        width = Math.max(1, w);
        height = Math.max(1, h);
        aspect = (float) width / (float) height;
        GLES20.glViewport(0, 0, width, height);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long nowNs = System.nanoTime();
        float dt = (lastFrameNs == 0L) ? 0.016f : (nowNs - lastFrameNs) / 1_000_000_000.0f;
        lastFrameNs = nowNs;
        if (dt < 0.0f || dt > 0.25f) dt = 0.033f;

        WallpaperPrefs.Snapshot snap = this.snapshot;
        long nowMs = System.currentTimeMillis();
        Astronomy.CelestialState cel = Astronomy.compute(snap, nowMs);

        WeatherState target = snap.effectiveWeatherState();
        float tCloudy = (target == WeatherState.CLOUDY) ? 1.0f : 0.0f;
        float tRain = (target == WeatherState.RAIN) ? 1.0f : 0.0f;
        float tFog = (target == WeatherState.FOG) ? 1.0f : 0.0f;
        float tFrost = (target == WeatherState.FROST) ? 1.0f : 0.0f;
        float tSnow = (target == WeatherState.SNOW) ? 1.0f : 0.0f;

        float tCloudCover;
        switch (target) {
            case RAIN: tCloudCover = 0.94f; break;
            case FOG: tCloudCover = 0.85f; break;
            case SNOW: tCloudCover = 0.88f; break;
            case CLOUDY: tCloudCover = Math.max(0.62f, snap.cachedCloudCover); break;
            case FROST: tCloudCover = 0.18f; break;
            case CLEAR:
            default:
                tCloudCover = (snap.overrideWeatherId == WeatherState.AUTO.id)
                        ? Math.min(0.42f, snap.cachedCloudCover)
                        : 0.22f;
                break;
        }
        float tWind = (snap.overrideWeatherId == WeatherState.AUTO.id)
                ? snap.cachedWindSpeedKmh
                : (target == WeatherState.RAIN ? 22.0f : target == WeatherState.SNOW ? 12.0f : 9.0f);

        if (!weightsInitialized) {
            curCloudy = tCloudy;
            curRain = tRain;
            curFog = tFog;
            curFrost = tFrost;
            curSnow = tSnow;
            curCloudCover = tCloudCover;
            curWindSpeed = tWind;
            weightsInitialized = true;
        } else {
            float alpha = 1.0f - (float) Math.exp(-dt * 0.85);
            curCloudy += (tCloudy - curCloudy) * alpha;
            curRain += (tRain - curRain) * alpha;
            curFog += (tFog - curFog) * alpha;
            curFrost += (tFrost - curFrost) * alpha;
            curSnow += (tSnow - curSnow) * alpha;
            curCloudCover += (tCloudCover - curCloudCover) * alpha;
            curWindSpeed += (tWind - curWindSpeed) * alpha;
        }

        float windNorm = Astronomy.clamp(curWindSpeed / 25.0f, 0.25f, 1.8f);
        cloudScroll = wrap(cloudScroll + dt * (0.0055f + 0.0065f * windNorm), 1.0f);
        mistScroll = wrap(mistScroll + dt * (0.0040f + 0.0035f * windNorm), 1.0f);
        float twoPi4 = (float) (Math.PI * 8.0);
        windPhase = wrap(windPhase + dt * (1.15f + 1.25f * windNorm), twoPi4);
        twinklePhase = wrap(twinklePhase + dt * 1.4f, twoPi4);
        rainScroll = wrap(rainScroll + dt * 1.65f, 6.0f);
        snowScroll = wrap(snowScroll + dt * 0.16f, 6.0f);
        snowWobble = wrap(snowWobble + dt * 1.25f, twoPi4);

        if (curRain > 0.5f && snap.isThunderstorm()) {
            nextThunderSec -= dt;
            if (nextThunderSec <= 0.0f) {
                thunderFlash = 0.85f;
                nextThunderSec = 8.0f + rng.nextFloat() * 16.0f;
            }
        }
        thunderFlash *= (float) Math.exp(-dt * 7.5);

        float night = smoothstep(0.06f, -0.18f, cel.sunElevation);

        GLES20.glClearColor(0.0f, 0.0f, 0.0f, 1.0f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);

        // 1. Sky + Stars + Sun + Textured Moon
        drawQuad(skyProg, () -> {
            bindTex(0, texMoon);
            skyProg.set1i("uMoonTex", 0);
            skyProg.set1f("uAspect", aspect);
            skyProg.set1f("uHorizonY", Astronomy.HORIZON_Y);
            skyProg.set1f("uSunElev", cel.sunElevation);
            skyProg.set2f("uSunPos", cel.sunX, cel.sunY);
            skyProg.set2f("uMoonPos", cel.moonX, cel.moonY);
            skyProg.set1f("uMoonElev", cel.moonElevation);
            skyProg.set1f("uMoonPhase", cel.moonPhase);
            skyProg.set1f("uMoonIllum", cel.moonIllum);
            skyProg.set1f("uStarAngle", cel.starAngleRad);
            skyProg.set1f("uTwinklePhase", twinklePhase);
            skyProg.set1f("uCloudCover", curCloudCover);
            skyProg.set1f("uRain", curRain);
            skyProg.set1f("uFog", curFog);
            skyProg.set1f("uFrost", curFrost);
            skyProg.set1f("uSnow", curSnow);
            skyProg.set1f("uThunder", thunderFlash);
        });

        // 2. Seamless Textured Clouds
        drawQuad(cloudProg, () -> {
            bindTex(0, texCloud);
            cloudProg.set1i("uCloudTex", 0);
            cloudProg.set1f("uAspect", aspect);
            cloudProg.set1f("uHorizonY", Astronomy.HORIZON_Y);
            cloudProg.set1f("uCloudScroll", cloudScroll);
            cloudProg.set1f("uCloudCover", Math.max(curCloudCover, curCloudy * 0.68f));
            cloudProg.set1f("uSunElev", cel.sunElevation);
            cloudProg.set2f("uSunPos", cel.sunX, cel.sunY);
            cloudProg.set2f("uMoonPos", cel.moonX, cel.moonY);
            cloudProg.set1f("uMoonIllum", cel.moonIllum);
            cloudProg.set1f("uRain", curRain);
            cloudProg.set1f("uFog", curFog);
            cloudProg.set1f("uFrost", curFrost);
            cloudProg.set1f("uSnow", curSnow);
            cloudProg.set1f("uThunder", thunderFlash);
        });

        // 3. Textured HD Treeline + Snow/Frost + Horizon Mist
        drawQuad(treeProg, () -> {
            bindTex(0, texTree);
            bindTex(1, texTreeSnow);
            treeProg.set1i("uTreeTex", 0);
            treeProg.set1i("uTreeSnowTex", 1);
            treeProg.set1f("uAspect", aspect);
            treeProg.set1f("uHorizonY", Astronomy.HORIZON_Y);
            treeProg.set1f("uMistScroll", mistScroll);
            treeProg.set1f("uSunElev", cel.sunElevation);
            treeProg.set1f("uMoonIllum", cel.moonIllum);
            treeProg.set1f("uRain", curRain);
            treeProg.set1f("uFog", curFog);
            treeProg.set1f("uFrost", curFrost);
            treeProg.set1f("uSnow", curSnow);
        });

        // 4. Textured HD Meadow Grass + Wind Sway Shader
        drawQuad(meadowProg, () -> {
            bindTex(0, texMeadow);
            bindTex(1, texMeadowSnow);
            meadowProg.set1i("uMeadowTex", 0);
            meadowProg.set1i("uMeadowSnowTex", 1);
            meadowProg.set1f("uAspect", aspect);
            meadowProg.set1f("uHorizonY", Astronomy.HORIZON_Y);
            meadowProg.set1f("uWindPhase", windPhase);
            meadowProg.set1f("uWindAmp", 0.0045f + 0.0075f * windNorm);
            meadowProg.set1f("uSunElev", cel.sunElevation);
            meadowProg.set1f("uMoonIllum", cel.moonIllum);
            meadowProg.set1f("uCloudCover", curCloudCover);
            meadowProg.set1f("uRain", curRain);
            meadowProg.set1f("uFog", curFog);
            meadowProg.set1f("uFrost", curFrost);
            meadowProg.set1f("uSnow", curSnow);
        });

        // 5. Weather particles (strictly downward, seamless)
        if (curRain > 0.015f) {
            drawParticles(rainBuf, rainVertexCount, 0.0f, rainScroll, 0.0f, curRain, night);
        }
        if (curSnow > 0.015f) {
            drawParticles(snowBuf, snowVertexCount, 1.0f, snowScroll, snowWobble, curSnow, night);
        }
    }

    private static void bindTex(int unit, int texId) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId);
    }

    private void drawQuad(ShaderProgram prog, Runnable bindUniforms) {
        prog.use();
        bindUniforms.run();
        int aPos = prog.attrib("aPos");
        quadBuf.position(0);
        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 8, quadBuf);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glDisableVertexAttribArray(aPos);
    }

    private void drawParticles(
            FloatBuffer buf, int count, float isSnow, float scroll, float wobble, float opacity, float night
    ) {
        particleProg.use();
        particleProg.set1f("uAspect", aspect);
        particleProg.set1f("uScroll", scroll);
        particleProg.set1f("uWobble", wobble);
        particleProg.set1f("uIsSnow", isSnow);
        particleProg.set1f("uOpacity", opacity);
        particleProg.set1f("uNight", night);

        int stride = 6 * 4;
        int aCorner = particleProg.attrib("aCorner");
        int aSeed = particleProg.attrib("aSeed");
        int aSpeed = particleProg.attrib("aSpeed");

        GLES20.glEnableVertexAttribArray(aCorner);
        GLES20.glEnableVertexAttribArray(aSeed);
        GLES20.glEnableVertexAttribArray(aSpeed);

        buf.position(0);
        GLES20.glVertexAttribPointer(aCorner, 2, GLES20.GL_FLOAT, false, stride, buf);
        buf.position(2);
        GLES20.glVertexAttribPointer(aSeed, 3, GLES20.GL_FLOAT, false, stride, buf);
        buf.position(5);
        GLES20.glVertexAttribPointer(aSpeed, 1, GLES20.GL_FLOAT, false, stride, buf);

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count);

        GLES20.glDisableVertexAttribArray(aCorner);
        GLES20.glDisableVertexAttribArray(aSeed);
        GLES20.glDisableVertexAttribArray(aSpeed);
    }

    private void buildBuffers() {
        float[] quad = {
                -1f, -1f,
                 1f, -1f,
                -1f,  1f,
                 1f,  1f
        };
        quadBuf = allocFloats(quad);

        float[] rainSpeeds = {2.0f / 6.0f, 3.0f / 6.0f, 4.0f / 6.0f, 5.0f / 6.0f};
        rainBuf = buildParticleBuffer(220, rainSpeeds, new Random(701L));
        rainVertexCount = 220 * 6;

        float[] snowSpeeds = {1.0f / 6.0f, 2.0f / 6.0f, 3.0f / 6.0f};
        snowBuf = buildParticleBuffer(180, snowSpeeds, new Random(909L));
        snowVertexCount = 180 * 6;
    }

    private FloatBuffer buildParticleBuffer(int count, float[] speeds, Random pr) {
        float[] data = new float[count * 6 * 6];
        int idx = 0;
        float[][] quad = {
                {-1f, -1f}, {1f, -1f}, {-1f, 1f},
                {1f, -1f}, {1f, 1f}, {-1f, 1f}
        };
        for (int i = 0; i < count; i++) {
            float sx = pr.nextFloat();
            float sy = pr.nextFloat();
            float depth = pr.nextFloat();
            int spIdx = Math.min(speeds.length - 1, (int) (depth * speeds.length));
            float speed = speeds[spIdx];
            for (float[] c : quad) {
                data[idx++] = c[0];
                data[idx++] = c[1];
                data[idx++] = sx;
                data[idx++] = sy;
                data[idx++] = depth;
                data[idx++] = speed;
            }
        }
        return allocFloats(data);
    }

    private static FloatBuffer allocFloats(float[] arr) {
        FloatBuffer fb = ByteBuffer.allocateDirect(arr.length * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer();
        fb.put(arr).position(0);
        return fb;
    }

    private static float wrap(float v, float period) {
        v %= period;
        return v < 0.0f ? v + period : v;
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = Astronomy.clamp((x - edge0) / (edge1 - edge0), 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }
}
