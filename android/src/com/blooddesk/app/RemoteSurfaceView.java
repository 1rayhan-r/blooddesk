package com.blooddesk.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

/**
 * Hardware-blitted SurfaceView with tile-granular dirty-rect Bitmap updates (zero full-frame copies).
 * Gestures: 1-finger drag = move, tap = left-click, long-press (450ms) = right-click, 2-finger drag = scroll.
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
    private final Rect dstRect = new Rect();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Object frameLock = new Object();

    private volatile boolean surfaceReady;
    private Bitmap bitmap;
    private int remoteW;
    private int remoteH;

    private float downX;
    private float downY;
    private float lastTwoFingerY;
    private long downTimeMs;
    private boolean moved;
    private boolean longPressed;
    private long lastMoveSentMs;

    private final Runnable longPressTask;

    public RemoteSurfaceView(Context ctx, InputSink sink) {
        super(ctx);
        this.sink = sink;
        this.longPressTask = () -> {
            if (!moved && this.sink.isControlEnabled()) {
                longPressed = true;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                this.sink.onMouseButton(1, true);
                this.sink.onMouseButton(1, false);
            }
        };
        getHolder().addCallback(this);
        setFocusable(true);
        setFocusableInTouchMode(true);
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

    /** Writes ONLY a single changed 64x64 tile directly into the persistent Bitmap. */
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

    private static void computeDstRect(int vw, int vh, int rw, int rh, Rect out) {
        float scale = Math.min((float) vw / rw, (float) vh / rh);
        int dw = Math.round(rw * scale);
        int dh = Math.round(rh * scale);
        int left = (vw - dw) / 2;
        int top = (vh - dh) / 2;
        out.set(left, top, left + dw, top + dh);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!sink.isControlEnabled() || remoteW <= 0 || remoteH <= 0) return true;
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = ev.getX();
            downY = ev.getY();
            downTimeMs = System.currentTimeMillis();
            moved = false;
            longPressed = false;
            sendMappedMove(downX, downY);
            mainHandler.removeCallbacks(longPressTask);
            mainHandler.postDelayed(longPressTask, 450L);
        } else if (action == MotionEvent.ACTION_POINTER_DOWN && ev.getPointerCount() == 2) {
            moved = true;
            mainHandler.removeCallbacks(longPressTask);
            lastTwoFingerY = (ev.getY(0) + ev.getY(1)) * 0.5f;
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (ev.getPointerCount() == 1) {
                float x = ev.getX();
                float y = ev.getY();
                if (Math.hypot(x - downX, y - downY) > 18f) {
                    moved = true;
                    mainHandler.removeCallbacks(longPressTask);
                }
                long now = System.currentTimeMillis();
                if (now - lastMoveSentMs >= 12L) {
                    lastMoveSentMs = now;
                    sendMappedMove(x, y);
                }
            } else if (ev.getPointerCount() >= 2) {
                float midY = (ev.getY(0) + ev.getY(1)) * 0.5f;
                float dy = midY - lastTwoFingerY;
                if (Math.abs(dy) >= 16f) {
                    lastTwoFingerY = midY;
                    sink.onMouseWheel(dy > 0 ? 120 : -120);
                }
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            mainHandler.removeCallbacks(longPressTask);
            if (action == MotionEvent.ACTION_UP && !moved && !longPressed
                    && System.currentTimeMillis() - downTimeMs < 400L) {
                sendMappedMove(ev.getX(), ev.getY());
                sink.onMouseButton(0, true);
                sink.onMouseButton(0, false);
            }
        }
        return true;
    }

    private void sendMappedMove(float vx, float vy) {
        if (dstRect.width() <= 0 || dstRect.height() <= 0) return;
        float nx = (vx - dstRect.left) / (float) dstRect.width();
        float ny = (vy - dstRect.top) / (float) dstRect.height();
        int rx = Math.max(0, Math.min(remoteW - 1, Math.round(nx * remoteW)));
        int ry = Math.max(0, Math.min(remoteH - 1, Math.round(ny * remoteH)));
        sink.onMouseMove(rx, ry, remoteW, remoteH);
    }

    @Override public void surfaceCreated(SurfaceHolder holder) { surfaceReady = true; drawNow(); }
    @Override public void surfaceChanged(SurfaceHolder holder, int f, int w, int h) { drawNow(); }
    @Override public void surfaceDestroyed(SurfaceHolder holder) { surfaceReady = false; }
}
