package com.blooddesk.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

/**
 * Hardware-blitted SurfaceView with tile-granular dirty-rect Bitmap updates,
 * vertical-portrait pinch-to-zoom (1x-4x) + 2-finger pan/scroll, and direct touch mouse control.
 */
public final class RemoteSurfaceView extends SurfaceView implements SurfaceHolder.Callback {
    public interface InputSink {
        boolean isControlEnabled();
        void onMouseMove(int x, int y, int screenW, int screenH);
        void onMouseButton(int button, boolean down);
        void onMouseWheel(int deltaY);
    }

    private final InputSink sink;
    private final Paint blitPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Object frameLock = new Object();
    private final ScaleGestureDetector scaleDetector;
    private final Runnable longPressTask;

    private volatile boolean surfaceReady;
    private Bitmap bitmap;
    private int remoteW;
    private int remoteH;

    // Viewport zoom/pan for comfortable vertical portrait viewing
    private float zoom = 1.0f;
    private float panX = 0f;
    private float panY = 0f;

    // Touch state
    private float downX;
    private float downY;
    private float lastMidX;
    private float lastMidY;
    private long downTimeMs;
    private boolean moved;
    private boolean longPressed;
    private boolean multiTouchUsed;
    private long lastMoveSentMs;

    public RemoteSurfaceView(Context ctx, InputSink sink) {
        super(ctx);
        this.sink = sink;
        this.longPressTask = () -> {
            if (!moved && !multiTouchUsed && this.sink.isControlEnabled()) {
                longPressed = true;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                this.sink.onMouseButton(1, true);
                this.sink.onMouseButton(1, false);
            }
        };
        this.scaleDetector = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                zoom = Math.max(1.0f, Math.min(4.0f, zoom * d.getScaleFactor()));
                if (zoom <= 1.02f) {
                    zoom = 1.0f;
                    panX = 0f;
                    panY = 0f;
                }
                drawNow();
                return true;
            }
        });
        getHolder().addCallback(this);
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    public void resetZoom() {
        zoom = 1.0f;
        panX = 0f;
        panY = 0f;
        drawNow();
    }

    public void resizeBitmap(int w, int h) {
        synchronized (frameLock) {
            if (bitmap == null || remoteW != w || remoteH != h) {
                if (bitmap != null) bitmap.recycle();
                bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                remoteW = w;
                remoteH = h;
                srcRect.set(0, 0, w, h);
            }
        }
    }

    public void blitTile(int x0, int y0, int tw, int th, int[] argb) {
        synchronized (frameLock) {
            if (bitmap != null && x0 + tw <= remoteW && y0 + th <= remoteH) {
                bitmap.setPixels(argb, 0, tw, x0, y0, tw, th);
            }
        }
    }

    public void present() {
        drawNow();
    }

    private void drawNow() {
        if (!surfaceReady) return;
        SurfaceHolder holder = getHolder();
        Canvas canvas = null;
        try {
            canvas = holder.lockHardwareCanvas();
            if (canvas == null) return;
            canvas.drawColor(Color.rgb(6, 6, 8));
            synchronized (frameLock) {
                if (bitmap != null && remoteW > 0 && remoteH > 0) {
                    computeDstRect(canvas.getWidth(), canvas.getHeight(), remoteW, remoteH, dstRect);
                    canvas.drawBitmap(bitmap, srcRect, dstRect, blitPaint);
                }
            }
        } catch (IllegalStateException ignored) {
        } finally {
            if (canvas != null) {
                try { holder.unlockCanvasAndPost(canvas); } catch (IllegalStateException ignored) {}
            }
        }
    }

    private void computeDstRect(int vw, int vh, int rw, int rh, RectF out) {
        float baseScale = Math.min((float) vw / rw, (float) vh / rh);
        float dw = rw * baseScale * zoom;
        float dh = rh * baseScale * zoom;
        float maxPanX = Math.max(0f, (dw - vw) * 0.5f);
        float maxPanY = Math.max(0f, (dh - vh) * 0.5f);
        panX = Math.max(-maxPanX, Math.min(maxPanX, panX));
        panY = Math.max(-maxPanY, Math.min(maxPanY, panY));
        float left = (vw - dw) * 0.5f + panX;
        float top = (vh - dh) * 0.5f + panY;
        out.set(left, top, left + dw, top + dh);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        scaleDetector.onTouchEvent(ev);
        if (remoteW <= 0 || remoteH <= 0) return true;

        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = ev.getX();
            downY = ev.getY();
            downTimeMs = System.currentTimeMillis();
            moved = false;
            longPressed = false;
            multiTouchUsed = false;
            if (sink.isControlEnabled()) {
                sendMappedMove(downX, downY);
                mainHandler.removeCallbacks(longPressTask);
                mainHandler.postDelayed(longPressTask, 450L);
            }
        } else if (action == MotionEvent.ACTION_POINTER_DOWN && ev.getPointerCount() >= 2) {
            moved = true;
            multiTouchUsed = true;
            mainHandler.removeCallbacks(longPressTask);
            lastMidX = (ev.getX(0) + ev.getX(1)) * 0.5f;
            lastMidY = (ev.getY(0) + ev.getY(1)) * 0.5f;
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (ev.getPointerCount() == 1 && !multiTouchUsed) {
                float x = ev.getX();
                float y = ev.getY();
                if (Math.hypot(x - downX, y - downY) > 18f) {
                    moved = true;
                    mainHandler.removeCallbacks(longPressTask);
                }
                if (sink.isControlEnabled()) {
                    long now = System.currentTimeMillis();
                    if (now - lastMoveSentMs >= 12L) {
                        lastMoveSentMs = now;
                        sendMappedMove(x, y);
                    }
                }
            } else if (ev.getPointerCount() >= 2 && !scaleDetector.isInProgress()) {
                float midX = (ev.getX(0) + ev.getX(1)) * 0.5f;
                float midY = (ev.getY(0) + ev.getY(1)) * 0.5f;
                float dx = midX - lastMidX;
                float dy = midY - lastMidY;
                if (zoom > 1.05f) {
                    panX += dx;
                    panY += dy;
                    lastMidX = midX;
                    lastMidY = midY;
                    drawNow();
                } else if (sink.isControlEnabled() && Math.abs(dy) >= 16f) {
                    lastMidY = midY;
                    sink.onMouseWheel(dy > 0 ? 120 : -120);
                }
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            mainHandler.removeCallbacks(longPressTask);
            if (action == MotionEvent.ACTION_UP && !moved && !longPressed && !multiTouchUsed
                    && sink.isControlEnabled()
                    && System.currentTimeMillis() - downTimeMs < 400L) {
                sendMappedMove(ev.getX(), ev.getY());
                sink.onMouseButton(0, true);
                sink.onMouseButton(0, false);
            }
        }
        return true;
    }

    private void sendMappedMove(float vx, float vy) {
        if (dstRect.width() <= 0f || dstRect.height() <= 0f) return;
        float nx = (vx - dstRect.left) / dstRect.width();
        float ny = (vy - dstRect.top) / dstRect.height();
        int rx = Math.max(0, Math.min(remoteW - 1, Math.round(nx * remoteW)));
        int ry = Math.max(0, Math.min(remoteH - 1, Math.round(ny * remoteH)));
        sink.onMouseMove(rx, ry, remoteW, remoteH);
    }

    @Override public void surfaceCreated(SurfaceHolder holder) { surfaceReady = true; drawNow(); }
    @Override public void surfaceChanged(SurfaceHolder holder, int f, int w, int h) { drawNow(); }
    @Override public void surfaceDestroyed(SurfaceHolder holder) { surfaceReady = false; }
}
