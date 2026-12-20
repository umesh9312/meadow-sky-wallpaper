package com.buddyapps.meadowlive;

import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLContext;
import javax.microedition.khronos.egl.EGLDisplay;
import javax.microedition.khronos.egl.EGLSurface;
import javax.microedition.khronos.opengles.GL10;

public final class MeadowWallpaperService extends WallpaperService {
    @Override
    public void onCreate() {
        super.onCreate();
        WeatherSyncJobService.schedule(this);
        WallpaperPrefs.Snapshot snap = WallpaperPrefs.read(this);
        if (System.currentTimeMillis() - snap.cachedWeatherTimeMs > 30L * 60L * 1000L) {
            WeatherSyncJobService.syncNowAsync(this, null);
        }
    }

    @Override
    public Engine onCreateEngine() {
        return new MeadowEngine();
    }

    private final class MeadowEngine extends Engine {
        private RenderThread renderThread;

        @Override
        public void onSurfaceCreated(SurfaceHolder holder) {
            super.onSurfaceCreated(holder);
            renderThread = new RenderThread(holder);
            renderThread.start();
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            if (renderThread != null) {
                renderThread.setSize(width, height);
            }
        }

        @Override
        public void onVisibilityChanged(boolean visible) {
            super.onVisibilityChanged(visible);
            if (renderThread != null) {
                renderThread.setVisible(visible);
            }
            if (visible) {
                WallpaperPrefs.Snapshot snap = WallpaperPrefs.read(MeadowWallpaperService.this);
                if (System.currentTimeMillis() - snap.cachedWeatherTimeMs > 45L * 60L * 1000L) {
                    WeatherSyncJobService.syncNowAsync(MeadowWallpaperService.this, null);
                }
            }
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            if (renderThread != null) {
                renderThread.shutdown();
                renderThread = null;
            }
            super.onSurfaceDestroyed(holder);
        }
    }

    private final class RenderThread extends Thread {
        private final SurfaceHolder holder;
        private final Object lock = new Object();
        private boolean running = true;
        private boolean visible = true;
        private boolean sizeChanged = true;
        private int width = 1080;
        private int height = 1920;

        private EGL10 egl;
        private EGLDisplay display = EGL10.EGL_NO_DISPLAY;
        private EGLContext context = EGL10.EGL_NO_CONTEXT;
        private EGLSurface surface = EGL10.EGL_NO_SURFACE;
        private MeadowRenderer renderer;

        RenderThread(SurfaceHolder holder) {
            super("MeadowWallpaperGL");
            this.holder = holder;
        }

        void setVisible(boolean v) {
            synchronized (lock) {
                visible = v;
                lock.notifyAll();
            }
        }

        void setSize(int w, int h) {
            synchronized (lock) {
                width = Math.max(1, w);
                height = Math.max(1, h);
                sizeChanged = true;
                lock.notifyAll();
            }
        }

        void shutdown() {
            synchronized (lock) {
                running = false;
                lock.notifyAll();
            }
            try {
                join(1500);
            } catch (InterruptedException ignored) {
            }
        }

        @Override
        public void run() {
            if (!initEgl()) {
                return;
            }
            renderer = new MeadowRenderer(MeadowWallpaperService.this);
            renderer.onSurfaceCreated((GL10) context.getGL(), null);

            while (true) {
                int w, h;
                boolean doResize;
                synchronized (lock) {
                    while (running && !visible) {
                        try {
                            lock.wait();
                        } catch (InterruptedException ignored) {
                        }
                    }
                    if (!running) break;
                    w = width;
                    h = height;
                    doResize = sizeChanged;
                    sizeChanged = false;
                }

                long frameStart = System.nanoTime();
                GL10 gl = (GL10) context.getGL();
                if (doResize) {
                    renderer.onSurfaceChanged(gl, w, h);
                }
                renderer.onDrawFrame(gl);
                egl.eglSwapBuffers(display, surface);

                int fpsCap = WallpaperPrefs.read(MeadowWallpaperService.this).fpsCap;
                long targetNs = 1_000_000_000L / Math.max(15, fpsCap);
                long elapsed = System.nanoTime() - frameStart;
                long sleepMs = (targetNs - elapsed) / 1_000_000L;
                if (sleepMs > 1) {
                    try {
                        Thread.sleep(sleepMs);
                    } catch (InterruptedException ignored) {
                    }
                }
            }

            renderer.release();
            destroyEgl();
        }

        private boolean initEgl() {
            egl = (EGL10) EGLContext.getEGL();
            display = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY);
            if (display == EGL10.EGL_NO_DISPLAY) return false;

            int[] version = new int[2];
            if (!egl.eglInitialize(display, version)) return false;

            int[] configSpec = {
                    EGL10.EGL_RENDERABLE_TYPE, 4, // EGL_OPENGL_ES2_BIT
                    EGL10.EGL_RED_SIZE, 8,
                    EGL10.EGL_GREEN_SIZE, 8,
                    EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_ALPHA_SIZE, 8,
                    EGL10.EGL_NONE
            };
            EGLConfig[] configs = new EGLConfig[1];
            int[] numConfig = new int[1];
            if (!egl.eglChooseConfig(display, configSpec, configs, 1, numConfig) || numConfig[0] == 0) {
                return false;
            }
            EGLConfig config = configs[0];

            int[] ctxAttribs = {0x3098, 2, EGL10.EGL_NONE}; // EGL_CONTEXT_CLIENT_VERSION = 2
            context = egl.eglCreateContext(display, config, EGL10.EGL_NO_CONTEXT, ctxAttribs);
            if (context == EGL10.EGL_NO_CONTEXT) return false;

            surface = egl.eglCreateWindowSurface(display, config, holder, null);
            if (surface == EGL10.EGL_NO_SURFACE) return false;

            return egl.eglMakeCurrent(display, surface, surface, context);
        }

        private void destroyEgl() {
            if (display != EGL10.EGL_NO_DISPLAY) {
                egl.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT);
                if (surface != EGL10.EGL_NO_SURFACE) egl.eglDestroySurface(display, surface);
                if (context != EGL10.EGL_NO_CONTEXT) egl.eglDestroyContext(display, context);
                egl.eglTerminate(display);
            }
            surface = EGL10.EGL_NO_SURFACE;
            context = EGL10.EGL_NO_CONTEXT;
            display = EGL10.EGL_NO_DISPLAY;
        }
    }
}
