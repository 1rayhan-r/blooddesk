package com.blooddesk.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

/**
 * Hardware-blitted SurfaceView with:
 * - Tile-granular dirty-rect Bitmap updates (zero full-frame copies)
 * - Dual input modes: Precision Trackpad (velocity-accelerated cursor, 1-tap click, 2-finger tap right-click,
 *   double-tap-and-drag) AND Direct Touch (tap-to-click, long-press right-click, drag-lock)
 * - Focal-point pinch-to-zoom (1x-5x) + 2-finger pan & scroll + local zero-latency cursor + tap ripple
 * - Full Android IME InputConnection so Gboard/SwiftKey swipe typing, Spanish accents, and symbols work seamlessly
 */
public final class RemoteSurfaceView extends SurfaceView implements SurfaceHolder.Callback {
    public interface InputSink {
        boolean isControlEnabled();
        void onMouseMove(int x, int y, int screenW, int screenH);
        void onMouseButton(int button, boolean down);
        void onMouseWheel(int deltaY);
        void onUnicodeText(String text);
        void onBackspace();
        void onEnter();
    }

    private final InputSink sink;
    private final Paint blitPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint cursorFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cursorStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ripplePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path cursorPath = new Path();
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

    // Input mode & virtual precision cursor (normalized 0..1 across remote desktop)
    private volatile boolean trackpadMode = true;
    private volatile boolean dragLocked = false;
    private float curNormX = 0.5f;
    private float curNormY = 0.5f;
    private float rippleX = -1f;
    private float rippleY = -1f;
    private long rippleTimeMs = 0L;

    // Viewport zoom/pan (focal-point anchored)
    private float zoom = 1.0f;
    private float panX = 0f;
    private float panY = 0f;

    // Touch gesture tracking
    private float downX;
    private float downY;
    private float lastX;
    private float lastY;
    private float lastMidX;
    private float lastMidY;
    private long downTimeMs;
    private long lastTapUpMs;
    private long twoFingerDownMs;
    private boolean moved;
    private boolean twoFingerMoved;
    private boolean longPressed;
    private boolean multiTouchUsed;
    private boolean doubleTapDragging;
    private long lastMoveSentMs;

    public RemoteSurfaceView(Context ctx, InputSink sink) {
        super(ctx);
        this.sink = sink;

        cursorFill.setStyle(Paint.Style.FILL);
        cursorFill.setColor(Color.WHITE);
        cursorStroke.setStyle(Paint.Style.STROKE);
        cursorStroke.setStrokeWidth(2.4f);
        cursorStroke.setColor(Color.rgb(217, 20, 58));
        ripplePaint.setStyle(Paint.Style.STROKE);
        ripplePaint.setStrokeWidth(3f);

        this.longPressTask = () -> {
            if (!moved && !multiTouchUsed && this.sink.isControlEnabled()) {
                longPressed = true;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                this.sink.onMouseButton(1, true);
                this.sink.onMouseButton(1, false);
                triggerRipple();
            }
        };

        this.scaleDetector = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                float prevZoom = zoom;
                float nextZoom = Math.max(1.0f, Math.min(5.0f, zoom * d.getScaleFactor()));
                if (nextZoom <= 1.03f) {
                    zoom = 1.0f;
                    panX = 0f;
                    panY = 0f;
                } else {
                    // Keep pinch focal point stationary under user's fingers.
                    float cx = getWidth() * 0.5f;
                    float cy = getHeight() * 0.5f;
                    float fx = d.getFocusX() - cx;
                    float fy = d.getFocusY() - cy;
                    float ratio = nextZoom / prevZoom;
                    panX = fx - (fx - panX) * ratio;
                    panY = fy - (fy - panY) * ratio;
                    zoom = nextZoom;
                }
                drawNow();
                return true;
            }
        });

        getHolder().addCallback(this);
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    public boolean isTrackpadMode() {
        return trackpadMode;
    }

    public void setTrackpadMode(boolean enabled) {
        this.trackpadMode = enabled;
        drawNow();
    }

    public boolean isDragLocked() {
        return dragLocked;
    }

    public void setDragLocked(boolean locked) {
        if (this.dragLocked != locked) {
            this.dragLocked = locked;
            if (sink.isControlEnabled()) {
                sink.onMouseButton(0, locked);
            }
            drawNow();
        }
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

    private void triggerRipple() {
        if (dstRect.width() > 0f && dstRect.height() > 0f) {
            rippleX = dstRect.left + curNormX * dstRect.width();
            rippleY = dstRect.top + curNormY * dstRect.height();
            rippleTimeMs = System.currentTimeMillis();
            drawNow();
        }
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

                    // Draw crisp local zero-latency cursor in Trackpad mode (or when Drag is locked)
                    if (trackpadMode || dragLocked) {
                        float cx = dstRect.left + curNormX * dstRect.width();
                        float cy = dstRect.top + curNormY * dstRect.height();
                        float s = getResources().getDisplayMetrics().density;
                        cursorPath.reset();
                        cursorPath.moveTo(cx, cy);
                        cursorPath.lineTo(cx, cy + 16f * s);
                        cursorPath.lineTo(cx + 4.8f * s, cy + 12.2f * s);
                        cursorPath.lineTo(cx + 9.2f * s, cy + 17.5f * s);
                        cursorPath.lineTo(cx + 11.6f * s, cy + 15.8f * s);
                        cursorPath.lineTo(cx + 7.4f * s, cy + 10.6f * s);
                        cursorPath.lineTo(cx + 12.6f * s, cy + 10.6f * s);
                        cursorPath.close();
                        cursorStroke.setColor(dragLocked ? Color.rgb(16, 185, 129) : Color.rgb(217, 20, 58));
                        canvas.drawPath(cursorPath, cursorFill);
                        canvas.drawPath(cursorPath, cursorStroke);
                    }

                    // Subtle crimson tap confirmation ring
                    long age = System.currentTimeMillis() - rippleTimeMs;
                    if (rippleX >= 0f && age >= 0 && age < 220L) {
                        float t = age / 220f;
                        int alpha = (int) ((1f - t) * 200f);
                        ripplePaint.setColor(Color.argb(alpha, 239, 35, 74));
                        float r = (6f + t * 20f) * getResources().getDisplayMetrics().density;
                        canvas.drawCircle(rippleX, rippleY, r, ripplePaint);
                    }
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
        float dens = getResources().getDisplayMetrics().density;
        float slop = 10f * dens;

        if (action == MotionEvent.ACTION_DOWN) {
            downX = ev.getX();
            downY = ev.getY();
            lastX = downX;
            lastY = downY;
            downTimeMs = System.currentTimeMillis();
            moved = false;
            twoFingerMoved = false;
            longPressed = false;
            multiTouchUsed = false;
            doubleTapDragging = false;

            // Double-tap-and-hold within 260ms starts click-and-drag cleanly in Trackpad mode!
            if (trackpadMode && sink.isControlEnabled() && (downTimeMs - lastTapUpMs) < 260L) {
                doubleTapDragging = true;
                sink.onMouseButton(0, true);
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            } else if (!trackpadMode && sink.isControlEnabled()) {
                mapDirectPoint(downX, downY);
                sendCursorNow();
                mainHandler.removeCallbacks(longPressTask);
                mainHandler.postDelayed(longPressTask, 420L);
            } else if (trackpadMode && sink.isControlEnabled()) {
                mainHandler.removeCallbacks(longPressTask);
                mainHandler.postDelayed(longPressTask, 520L);
            }
        } else if (action == MotionEvent.ACTION_POINTER_DOWN && ev.getPointerCount() >= 2) {
            moved = true;
            multiTouchUsed = true;
            twoFingerDownMs = System.currentTimeMillis();
            twoFingerMoved = false;
            mainHandler.removeCallbacks(longPressTask);
            if (doubleTapDragging) {
                doubleTapDragging = false;
                sink.onMouseButton(0, false);
            }
            lastMidX = (ev.getX(0) + ev.getX(1)) * 0.5f;
            lastMidY = (ev.getY(0) + ev.getY(1)) * 0.5f;
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (ev.getPointerCount() == 1 && !multiTouchUsed) {
                float x = ev.getX();
                float y = ev.getY();
                if (Math.hypot(x - downX, y - downY) > slop) {
                    moved = true;
                    mainHandler.removeCallbacks(longPressTask);
                }
                if (sink.isControlEnabled()) {
                    if (trackpadMode) {
                        float dx = x - lastX;
                        float dy = y - lastY;
                        lastX = x;
                        lastY = y;
                        // Velocity acceleration curve: fine aim when slow, fast sweep across 3440px when flicked.
                        float speed = (float) Math.hypot(dx, dy) / Math.max(1f, dens);
                        float gain = (1.15f + Math.min(2.4f, speed * 0.14f)) / Math.max(1f, zoom * 0.7f);
                        float span = Math.max(240f, Math.min(getWidth(), getHeight()));
                        curNormX = clamp01(curNormX + (dx * gain) / span);
                        curNormY = clamp01(curNormY + (dy * gain) / (span * ((float) remoteH / Math.max(1, remoteW))));
                        throttledCursorSend();
                        drawNow();
                    } else {
                        mapDirectPoint(x, y);
                        throttledCursorSend();
                    }
                }
            } else if (ev.getPointerCount() >= 2 && !scaleDetector.isInProgress()) {
                float midX = (ev.getX(0) + ev.getX(1)) * 0.5f;
                float midY = (ev.getY(0) + ev.getY(1)) * 0.5f;
                float dx = midX - lastMidX;
                float dy = midY - lastMidY;
                if (Math.hypot(dx, dy) > 6f * dens) twoFingerMoved = true;
                if (zoom > 1.05f) {
                    panX += dx;
                    panY += dy;
                    lastMidX = midX;
                    lastMidY = midY;
                    drawNow();
                } else if (sink.isControlEnabled() && Math.abs(dy) >= 12f * dens) {
                    lastMidY = midY;
                    sink.onMouseWheel(dy > 0 ? 120 : -120);
                }
            }
        } else if (action == MotionEvent.ACTION_POINTER_UP && ev.getPointerCount() == 2) {
            // Crisp 2-finger tap -> Right Click (works in both Trackpad & Direct Touch!)
            if (!twoFingerMoved && !scaleDetector.isInProgress()
                    && sink.isControlEnabled()
                    && (System.currentTimeMillis() - twoFingerDownMs) < 280L) {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                sink.onMouseButton(1, true);
                sink.onMouseButton(1, false);
                triggerRipple();
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            mainHandler.removeCallbacks(longPressTask);
            if (doubleTapDragging) {
                doubleTapDragging = false;
                if (sink.isControlEnabled()) sink.onMouseButton(0, false);
            } else if (action == MotionEvent.ACTION_UP && !moved && !longPressed && !multiTouchUsed
                    && sink.isControlEnabled()
                    && (System.currentTimeMillis() - downTimeMs) < 350L) {
                if (!trackpadMode) mapDirectPoint(ev.getX(), ev.getY());
                sendCursorNow();
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                sink.onMouseButton(0, true);
                sink.onMouseButton(0, false);
                lastTapUpMs = System.currentTimeMillis();
                triggerRipple();
            }
        }
        return true;
    }

    private void mapDirectPoint(float vx, float vy) {
        if (dstRect.width() <= 0f || dstRect.height() <= 0f) return;
        curNormX = clamp01((vx - dstRect.left) / dstRect.width());
        curNormY = clamp01((vy - dstRect.top) / dstRect.height());
    }

    private void throttledCursorSend() {
        long now = System.currentTimeMillis();
        if (now - lastMoveSentMs >= 8L) {
            lastMoveSentMs = now;
            sendCursorNow();
        }
    }

    private void sendCursorNow() {
        int rx = Math.max(0, Math.min(remoteW - 1, Math.round(curNormX * (remoteW - 1))));
        int ry = Math.max(0, Math.min(remoteH - 1, Math.round(curNormY * (remoteH - 1))));
        sink.onMouseMove(rx, ry, remoteW, remoteH);
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    // ==================== FULL ANDROID IME SUPPORT (GBOARD SWIPE, ACCENTS, SYMBOLS) ====================

    @Override
    public boolean onCheckIsTextEditor() {
        return true;
    }

    @Override
    public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_NONE;
        return new BaseInputConnection(this, false) {
            @Override
            public boolean commitText(CharSequence text, int newCursorPosition) {
                if (text != null && text.length() > 0 && sink.isControlEnabled()) {
                    sink.onUnicodeText(text.toString());
                }
                return true;
            }

            @Override
            public boolean deleteSurroundingText(int beforeLength, int afterLength) {
                if (sink.isControlEnabled() && beforeLength > 0) {
                    for (int i = 0; i < beforeLength; i++) sink.onBackspace();
                }
                return true;
            }

            @Override
            public boolean sendKeyEvent(KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && sink.isControlEnabled()) {
                    if (event.getKeyCode() == KeyEvent.KEYCODE_DEL) {
                        sink.onBackspace();
                        return true;
                    }
                    if (event.getKeyCode() == KeyEvent.KEYCODE_ENTER) {
                        sink.onEnter();
                        return true;
                    }
                }
                return super.sendKeyEvent(event);
            }
        };
    }

    @Override public void surfaceCreated(SurfaceHolder holder) { surfaceReady = true; drawNow(); }
    @Override public void surfaceChanged(SurfaceHolder holder, int f, int w, int h) { drawNow(); }
    @Override public void surfaceDestroyed(SurfaceHolder holder) { surfaceReady = false; }
}
