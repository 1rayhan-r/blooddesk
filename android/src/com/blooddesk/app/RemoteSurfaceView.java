package com.blooddesk.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * RustDesk-grade hardware-blitted mobile remote viewport:
 * - Direct simultaneous 2-finger pinch-to-zoom + 2-finger pan (no ScaleGestureDetector lockup!)
 * - 3-finger vertical drag smooth scroll (exact RustDesk gesture) + optional right-edge 1-thumb scroll rail
 * - Mouse Mode (1:1 isotropic trackpad, auto-snap cursor into view if off-screen, auto-follow camera,
 *   1-tap left click, 2-finger tap right click, double-tap & hold drag)
 * - Touch Mode (1-tap direct click, double-tap, 1-finger direct drag, animated long-press right click)
 * - VSYNC Choreographer coalesced rendering + native NEON libjpeg-turbo dirty-rect blit
 */
public final class RemoteSurfaceView extends SurfaceView implements SurfaceHolder.Callback {
    public interface InputSink {
        boolean isControlEnabled();
        void onMouseMove(int x, int y, int screenW, int screenH);
        void onMouseButton(int button, boolean down);
        void onMouseWheel(int deltaY);
        void onZoomChanged(float zoom);
    }

    private static final float MIN_ZOOM = 1.0f;
    private static final float MAX_ZOOM = 8.0f;

    private final InputSink sink;
    private final Paint blitPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint cursorFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cursorOuter = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cursorInner = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ripplePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint railTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint railThumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lpRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path cursorPath = new Path();
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();
    private final RectF railRect = new RectF();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Object frameLock = new Object();
    private final Object surfaceLock = new Object();
    private final BitmapFactory.Options jpegOpts = new BitmapFactory.Options();
    private final AtomicBoolean vsyncQueued = new AtomicBoolean(false);
    private final Runnable longPressTask;
    private final Choreographer.FrameCallback vsyncCallback;

    private volatile boolean surfaceReady;
    private Bitmap bitmap;
    private Canvas backCanvas;
    private int remoteW;
    private int remoteH;

    // Mode & preferences
    private volatile boolean touchMode = false; // false = Mouse/Trackpad, true = Touch
    private volatile boolean canvasLocked = false;
    private volatile boolean dragLocked = false;
    private volatile boolean autoFollow = true;
    private volatile boolean scrollRailEnabled = true;
    private volatile boolean hapticsEnabled = true;
    private volatile float pointerGain = 1.0f;
    private volatile float cursorScale = 1.35f;

    // Cursor in remote pixels
    private float curPxX = 0f;
    private float curPxY = 0f;
    private boolean cursorInitialized = false;

    // Camera zoom & pan (smoothly interpolated on button clicks, instant 1:1 on pinch/pan)
    private float zoom = 1.0f;
    private float targetZoom = 1.0f;
    private float panX = 0f;
    private float panY = 0f;
    private float targetPanX = 0f;
    private float targetPanY = 0f;
    private boolean animatingCamera = false;

    // Visual effects
    private float rippleX = -1f;
    private float rippleY = -1f;
    private long rippleTimeMs = 0L;
    private boolean lpProgressActive = false;
    private float lpX = 0f;
    private float lpY = 0f;
    private long lpStartMs = 0L;
    private boolean scrollingOnRail = false;
    private float railLastY = 0f;
    private float railThumbPos = 0.5f;

    // Multi-touch gesture state (no ScaleGestureDetector lockup!)
    private float downX, downY;
    private float lastX, lastY;
    private float prevMidX, prevMidY;
    private float prevSpan;
    private float threeFingerY;
    private float scrollAccum;
    private float twoFingerTravel;
    private long downTimeMs;
    private long lastTapUpMs;
    private long twoFingerDownMs;
    private boolean moved;
    private boolean longPressed;
    private boolean multiTouchUsed;
    private boolean threeFingerUsed;
    private boolean doubleTapDragging;
    private boolean touchDirectDragging;
    private long lastMoveSentMs;

    public RemoteSurfaceView(Context ctx, InputSink sink) {
        super(ctx);
        this.sink = sink;
        this.jpegOpts.inPreferredConfig = Bitmap.Config.ARGB_8888;

        cursorFill.setStyle(Paint.Style.FILL);
        cursorFill.setColor(Color.WHITE);
        cursorOuter.setStyle(Paint.Style.STROKE);
        cursorOuter.setStrokeWidth(3.6f);
        cursorOuter.setColor(Color.rgb(10, 10, 14));
        cursorOuter.setStrokeJoin(Paint.Join.ROUND);
        cursorInner.setStyle(Paint.Style.STROKE);
        cursorInner.setStrokeWidth(1.8f);
        cursorInner.setColor(Color.rgb(217, 20, 58));
        cursorInner.setStrokeJoin(Paint.Join.ROUND);

        ripplePaint.setStyle(Paint.Style.STROKE);
        ripplePaint.setStrokeWidth(3.2f);
        lpRingPaint.setStyle(Paint.Style.STROKE);
        lpRingPaint.setStrokeWidth(4.5f);
        lpRingPaint.setColor(Color.rgb(239, 35, 74));

        railTrackPaint.setStyle(Paint.Style.FILL);
        railTrackPaint.setColor(Color.argb(72, 25, 27, 36));
        railThumbPaint.setStyle(Paint.Style.FILL);
        railThumbPaint.setColor(Color.argb(155, 217, 20, 58));

        this.vsyncCallback = frameTimeNanos -> {
            vsyncQueued.set(false);
            boolean keep = false;
            if (animatingCamera) {
                zoom += (targetZoom - zoom) * 0.36f;
                panX += (targetPanX - panX) * 0.36f;
                panY += (targetPanY - panY) * 0.36f;
                if (Math.abs(targetZoom - zoom) < 0.01f
                        && Math.abs(targetPanX - panX) < 1f
                        && Math.abs(targetPanY - panY) < 1f) {
                    zoom = targetZoom;
                    panX = targetPanX;
                    panY = targetPanY;
                    animatingCamera = false;
                } else {
                    keep = true;
                }
                sink.onZoomChanged(zoom);
            }
            if (lpProgressActive || (rippleX >= 0f && System.currentTimeMillis() - rippleTimeMs < 240L)) {
                keep = true;
            }
            drawFrameLocked();
            if (keep && surfaceReady) {
                requestRender();
            }
        };

        this.longPressTask = () -> {
            lpProgressActive = false;
            if (touchMode && !moved && !multiTouchUsed && this.sink.isControlEnabled()) {
                longPressed = true;
                haptic(HapticFeedbackConstants.LONG_PRESS);
                this.sink.onMouseButton(1, true);
                this.sink.onMouseButton(1, false);
                triggerRipple();
            }
        };

        getHolder().addCallback(this);
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    public void applyPrefs(UiPrefs p) {
        this.touchMode = p.touchMode;
        this.canvasLocked = p.lockCanvas;
        this.autoFollow = p.autoFollowCursor;
        this.scrollRailEnabled = p.scrollRail;
        this.hapticsEnabled = p.haptics;
        this.pointerGain = p.pointerGainMultiplier();
        this.cursorScale = p.cursorScaleFactor();
        requestRender();
    }

    public boolean isTouchMode() { return touchMode; }
    public float getZoom() { return zoom; }

    public void setDragLocked(boolean locked) {
        if (this.dragLocked != locked) {
            this.dragLocked = locked;
            if (sink.isControlEnabled()) sink.onMouseButton(0, locked);
            requestRender();
        }
    }

    public boolean isDragLocked() { return dragLocked; }

    /** Moves cursor directly from the Floating Virtual Mouse widget (screen-view coordinates). */
    public void moveCursorFromOverlay(float viewX, float viewY) {
        if (remoteW <= 0 || remoteH <= 0 || dstRect.width() <= 0f || dstRect.height() <= 0f) return;
        mapDirectPoint(viewX, viewY);
        autoFollowIfZoomed();
        sendCursorNow();
        requestRender();
    }

    public void stepZoom(float factor) {
        float next = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, targetZoom * factor));
        if (next <= 1.06f) {
            resetZoom();
            return;
        }
        zoomToCursor(next);
    }

    /** Toggles Fit (1.0x) <-> Fill Screen (readable ultrawide height!). */
    public void toggleFitOrFill() {
        if (zoom > 1.15f) resetZoom();
        else zoomToCursor(computeFillZoom());
    }

    public void setZoomExact(float z) {
        if (z <= 1.04f) resetZoom();
        else zoomToCursor(z);
    }

    public void zoomToCursor(float nextZoom) {
        int vw = getWidth();
        int vh = getHeight();
        if (vw <= 0 || vh <= 0 || remoteW <= 0 || remoteH <= 0) {
            targetZoom = nextZoom; zoom = nextZoom;
            sink.onZoomChanged(zoom);
            requestRender();
            return;
        }
        float clamped = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, nextZoom));
        float baseScale = Math.min((float) vw / remoteW, (float) vh / remoteH);
        float dw = remoteW * baseScale * clamped;
        float dh = remoteH * baseScale * clamped;
        float normX = curPxX / Math.max(1f, remoteW);
        float normY = curPxY / Math.max(1f, remoteH);
        targetZoom = clamped;
        targetPanX = (0.5f - normX) * dw;
        targetPanY = (0.5f - normY) * dh;
        animatingCamera = true;
        requestRender();
    }

    public void centerCameraOnCursor() {
        if (zoom <= 1.05f) {
            float fill = computeFillZoom();
            if (fill > 1.35f) {
                zoomToCursor(Math.min(3.0f, fill));
                return;
            }
        }
        zoomToCursor(zoom);
    }

    public void resetZoom() {
        targetZoom = 1.0f;
        targetPanX = 0f;
        targetPanY = 0f;
        animatingCamera = true;
        requestRender();
    }

    private float computeFillZoom() {
        int vw = getWidth();
        int vh = getHeight();
        if (vw <= 0 || vh <= 0 || remoteW <= 0 || remoteH <= 0) return 2.2f;
        float fitScale = Math.min((float) vw / remoteW, (float) vh / remoteH);
        float fillScale = Math.max((float) vw / remoteW, (float) vh / remoteH);
        return Math.min(4.5f, Math.max(1.8f, (fillScale / Math.max(0.0001f, fitScale)) * 0.88f));
    }

    public void resizeBitmap(int w, int h) {
        synchronized (frameLock) {
            if (bitmap == null || remoteW != w || remoteH != h) {
                float nx = (remoteW > 0 && cursorInitialized) ? (curPxX / remoteW) : 0.5f;
                float ny = (remoteH > 0 && cursorInitialized) ? (curPxY / remoteH) : 0.5f;
                if (bitmap != null) bitmap.recycle();
                bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                backCanvas = new Canvas(bitmap);
                remoteW = w;
                remoteH = h;
                srcRect.set(0, 0, w, h);
                curPxX = nx * w;
                curPxY = ny * h;
                cursorInitialized = true;
            }
        }
    }

    public void blitTile(int x0, int y0, int tw, int th, int[] argb) {
        synchronized (frameLock) {
            if (bitmap != null && !bitmap.isRecycled() && x0 + tw <= remoteW && y0 + th <= remoteH) {
                bitmap.setPixels(argb, 0, tw, x0, y0, tw, th);
            }
        }
    }

    public void blitJpegRect(int x, int y, byte[] data, int off, int len) {
        Bitmap decoded = BitmapFactory.decodeByteArray(data, off, len, jpegOpts);
        if (decoded == null) return;
        try {
            synchronized (frameLock) {
                if (backCanvas != null && bitmap != null && !bitmap.isRecycled()) {
                    backCanvas.drawBitmap(decoded, x, y, null);
                }
            }
        } finally {
            decoded.recycle();
        }
    }

    public void present() {
        requestRender();
    }

    private void requestRender() {
        if (!surfaceReady) return;
        if (vsyncQueued.compareAndSet(false, true)) {
            mainHandler.post(() -> Choreographer.getInstance().postFrameCallback(vsyncCallback));
        }
    }

    private void haptic(int kind) {
        if (hapticsEnabled) performHapticFeedback(kind);
    }

    private void triggerRipple() {
        if (dstRect.width() > 0f && dstRect.height() > 0f && remoteW > 0 && remoteH > 0) {
            rippleX = dstRect.left + (curPxX / remoteW) * dstRect.width();
            rippleY = dstRect.top + (curPxY / remoteH) * dstRect.height();
            rippleTimeMs = System.currentTimeMillis();
            requestRender();
        }
    }

    private void drawFrameLocked() {
        if (!surfaceReady) return;
        synchronized (surfaceLock) {
            if (!surfaceReady) return;
            SurfaceHolder holder = getHolder();
            Canvas canvas = null;
            try {
                canvas = holder.lockHardwareCanvas();
                if (canvas == null) return;
                int vw = canvas.getWidth();
                int vh = canvas.getHeight();
                canvas.drawColor(Color.rgb(6, 6, 8));

                synchronized (frameLock) {
                    if (bitmap != null && !bitmap.isRecycled() && remoteW > 0 && remoteH > 0) {
                        computeDstRect(vw, vh, remoteW, remoteH, dstRect);
                        canvas.drawBitmap(bitmap, srcRect, dstRect, blitPaint);

                        float dens = getResources().getDisplayMetrics().density;

                        if (!touchMode || dragLocked) {
                            float cx = dstRect.left + (curPxX / remoteW) * dstRect.width();
                            float cy = dstRect.top + (curPxY / remoteH) * dstRect.height();
                            float s = dens * cursorScale;
                            cursorPath.reset();
                            cursorPath.moveTo(cx, cy);
                            cursorPath.lineTo(cx, cy + 16f * s);
                            cursorPath.lineTo(cx + 4.8f * s, cy + 12.2f * s);
                            cursorPath.lineTo(cx + 9.2f * s, cy + 17.5f * s);
                            cursorPath.lineTo(cx + 11.6f * s, cy + 15.8f * s);
                            cursorPath.lineTo(cx + 7.4f * s, cy + 10.6f * s);
                            cursorPath.lineTo(cx + 12.6f * s, cy + 10.6f * s);
                            cursorPath.close();

                            cursorInner.setColor(dragLocked ? Color.rgb(16, 185, 129) : Color.rgb(217, 20, 58));
                            canvas.drawPath(cursorPath, cursorOuter);
                            canvas.drawPath(cursorPath, cursorFill);
                            canvas.drawPath(cursorPath, cursorInner);
                        }

                        if (lpProgressActive) {
                            float elapsed = Math.min(1f, (System.currentTimeMillis() - lpStartMs) / 420f);
                            float r = 22f * dens;
                            RectF oval = new RectF(lpX - r, lpY - r, lpX + r, lpY + r);
                            canvas.drawArc(oval, -90f, 360f * elapsed, false, lpRingPaint);
                        }

                        long age = System.currentTimeMillis() - rippleTimeMs;
                        if (rippleX >= 0f && age >= 0 && age < 240L) {
                            float t = age / 240f;
                            int alpha = (int) ((1f - t) * 210f);
                            ripplePaint.setColor(Color.argb(alpha, 239, 35, 74));
                            float r = (6f + t * 22f) * dens;
                            canvas.drawCircle(rippleX, rippleY, r, ripplePaint);
                        }

                        if (scrollRailEnabled && vw > 0 && vh > 0) {
                            float rw = 5f * dens;
                            float pad = 6f * dens;
                            float rh = Math.min(vh * 0.40f, 200f * dens);
                            float top = (vh - rh) * 0.5f;
                            railRect.set(vw - pad - rw, top, vw - pad, top + rh);
                            canvas.drawRoundRect(railRect, rw, rw, railTrackPaint);
                            float th = Math.max(26f * dens, rh * 0.24f);
                            float ty = top + (rh - th) * railThumbPos;
                            railThumbPaint.setAlpha(scrollingOnRail ? 235 : 115);
                            canvas.drawRoundRect(railRect.left, ty, railRect.right, ty + th, rw, rw, railThumbPaint);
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

    /** RustDesk remote_input.dart:404 — if cursor is off-screen when starting a Mouse drag, bring it to visible center! */
    private void snapCursorIntoViewIfOffscreen() {
        if (dstRect.width() <= 0f || remoteW <= 0 || remoteH <= 0) return;
        float cx = dstRect.left + (curPxX / remoteW) * dstRect.width();
        float cy = dstRect.top + (curPxY / remoteH) * dstRect.height();
        if (cx < 0f || cx > getWidth() || cy < 0f || cy > getHeight()) {
            mapDirectPoint(getWidth() * 0.5f, getHeight() * 0.5f);
            sendCursorNow();
        }
    }

    private void autoFollowIfZoomed() {
        if (!autoFollow || canvasLocked || zoom <= 1.05f || dstRect.width() <= 0f || remoteW <= 0 || remoteH <= 0) return;
        int vw = getWidth();
        int vh = getHeight();
        if (vw <= 0 || vh <= 0) return;

        float cx = dstRect.left + (curPxX / remoteW) * dstRect.width();
        float cy = dstRect.top + (curPxY / remoteH) * dstRect.height();
        float marginX = vw * 0.16f;
        float marginY = vh * 0.16f;

        if (cx < marginX) panX += (marginX - cx);
        else if (cx > vw - marginX) panX -= (cx - (vw - marginX));

        if (cy < marginY) panY += (marginY - cy);
        else if (cy > vh - marginY) panY -= (cy - (vh - marginY));

        targetPanX = panX;
        targetPanY = panY;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (remoteW <= 0 || remoteH <= 0) return true;

        int action = ev.getActionMasked();
        int count = ev.getPointerCount();
        float dens = getResources().getDisplayMetrics().density;
        float slop = 9f * dens;
        float railHitZone = 30f * dens;

        // 1. Optional Right-Edge 1-Thumb Scroll Rail
        if (action == MotionEvent.ACTION_DOWN && scrollRailEnabled && count == 1
                && ev.getX() >= getWidth() - railHitZone
                && ev.getY() >= railRect.top - 20f * dens
                && ev.getY() <= railRect.bottom + 20f * dens) {
            scrollingOnRail = true;
            railLastY = ev.getY();
            haptic(HapticFeedbackConstants.KEYBOARD_TAP);
            requestRender();
            return true;
        }
        if (scrollingOnRail) {
            if (action == MotionEvent.ACTION_MOVE) {
                float dy = ev.getY() - railLastY;
                if (Math.abs(dy) >= 7f * dens) {
                    railLastY = ev.getY();
                    railThumbPos = Math.max(0f, Math.min(1f, (ev.getY() - railRect.top) / Math.max(1f, railRect.height())));
                    if (sink.isControlEnabled()) sink.onMouseWheel(dy > 0 ? -120 : 120);
                    requestRender();
                }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                scrollingOnRail = false;
                railThumbPos = 0.5f;
                requestRender();
            }
            return true;
        }

        if (action == MotionEvent.ACTION_DOWN) {
            animatingCamera = false;
            downX = ev.getX(); downY = ev.getY();
            lastX = downX; lastY = downY;
            downTimeMs = System.currentTimeMillis();
            moved = false;
            longPressed = false;
            multiTouchUsed = false;
            threeFingerUsed = false;
            doubleTapDragging = false;
            touchDirectDragging = false;
            lpProgressActive = false;

            if (!touchMode && sink.isControlEnabled() && (downTimeMs - lastTapUpMs) < 260L) {
                // RustDesk Mouse Mode: double-tap & hold -> left click-and-drag!
                doubleTapDragging = true;
                sink.onMouseButton(0, true);
                haptic(HapticFeedbackConstants.KEYBOARD_TAP);
            } else if (touchMode && sink.isControlEnabled()) {
                mapDirectPoint(downX, downY);
                sendCursorNow();
                lpProgressActive = true;
                lpX = downX; lpY = downY;
                lpStartMs = downTimeMs;
                mainHandler.removeCallbacks(longPressTask);
                mainHandler.postDelayed(longPressTask, 420L);
                requestRender();
            }
        } else if (action == MotionEvent.ACTION_POINTER_DOWN) {
            moved = true;
            multiTouchUsed = true;
            lpProgressActive = false;
            mainHandler.removeCallbacks(longPressTask);
            if (doubleTapDragging) {
                doubleTapDragging = false;
                sink.onMouseButton(0, false);
            }
            if (touchDirectDragging) {
                touchDirectDragging = false;
                sink.onMouseButton(0, false);
            }
            if (count == 2) {
                twoFingerDownMs = System.currentTimeMillis();
                twoFingerTravel = 0f;
                prevMidX = (ev.getX(0) + ev.getX(1)) * 0.5f;
                prevMidY = (ev.getY(0) + ev.getY(1)) * 0.5f;
                prevSpan = (float) Math.hypot(ev.getX(1) - ev.getX(0), ev.getY(1) - ev.getY(0));
            } else if (count >= 3) {
                threeFingerUsed = true;
                threeFingerY = (ev.getY(0) + ev.getY(1) + ev.getY(2)) / 3f;
                scrollAccum = 0f;
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (count == 1 && !multiTouchUsed) {
                float x = ev.getX();
                float y = ev.getY();
                if (!moved && Math.hypot(x - downX, y - downY) > slop) {
                    moved = true;
                    lpProgressActive = false;
                    mainHandler.removeCallbacks(longPressTask);
                    if (!touchMode) {
                        snapCursorIntoViewIfOffscreen();
                    } else if (sink.isControlEnabled()) {
                        // RustDesk Touch Mode: 1-finger drag = Left button down & drag!
                        touchDirectDragging = true;
                        sink.onMouseButton(0, true);
                    }
                }
                if (moved && sink.isControlEnabled()) {
                    if (!touchMode) {
                        float dx = x - lastX;
                        float dy = y - lastY;
                        lastX = x; lastY = y;
                        float speedDp = (float) Math.hypot(dx, dy) / Math.max(1f, dens);
                        float accel = (1.0f + Math.min(2.2f, speedDp * 0.11f)) * pointerGain;
                        float pxPerViewPx = (dstRect.width() > 1f) ? (remoteW / dstRect.width()) : 1.5f;
                        float scale = Math.max(0.45f, Math.min(2.4f, pxPerViewPx * 0.88f)) * accel;

                        curPxX = Math.max(0f, Math.min(remoteW - 1f, curPxX + dx * scale));
                        curPxY = Math.max(0f, Math.min(remoteH - 1f, curPxY + dy * scale));
                        autoFollowIfZoomed();
                        throttledCursorSend();
                        requestRender();
                    } else {
                        mapDirectPoint(x, y);
                        throttledCursorSend();
                        requestRender();
                    }
                }
            } else if (count == 2 && !threeFingerUsed) {
                // EXACT RustDesk onTwoFingerScaleUpdate: simultaneous focal Pinch-Zoom + 2-Finger Pan!
                float midX = (ev.getX(0) + ev.getX(1)) * 0.5f;
                float midY = (ev.getY(0) + ev.getY(1)) * 0.5f;
                float span = (float) Math.hypot(ev.getX(1) - ev.getX(0), ev.getY(1) - ev.getY(0));
                float dMidX = midX - prevMidX;
                float dMidY = midY - prevMidY;
                float dSpan = Math.abs(span - prevSpan);
                twoFingerTravel += (float) Math.hypot(dMidX, dMidY) + dSpan;

                if (!canvasLocked && twoFingerTravel > 6f * dens) {
                    float factor = (prevSpan > 20f * dens && span > 20f * dens) ? (span / prevSpan) : 1.0f;
                    // Dampen tiny accidental zoom jitter while panning cleanly
                    if (Math.abs(factor - 1.0f) < 0.008f) factor = 1.0f;
                    float nextZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * factor));
                    if (nextZoom <= 1.02f && factor < 1.0f) {
                        zoom = 1.0f;
                        panX = 0f;
                        panY = 0f;
                    } else {
                        float cx = getWidth() * 0.5f;
                        float cy = getHeight() * 0.5f;
                        float fx = midX - cx;
                        float fy = midY - cy;
                        float ratio = nextZoom / Math.max(0.01f, zoom);
                        panX = fx - (fx - panX) * ratio + dMidX;
                        panY = fy - (fy - panY) * ratio + dMidY;
                        zoom = nextZoom;
                    }
                    targetZoom = zoom;
                    targetPanX = panX;
                    targetPanY = panY;
                    sink.onZoomChanged(zoom);
                    requestRender();
                } else if (canvasLocked && sink.isControlEnabled() && Math.abs(dMidY) >= 12f * dens) {
                    sink.onMouseWheel(dMidY > 0 ? 120 : -120);
                }
                prevMidX = midX; prevMidY = midY; prevSpan = span;
            } else if (count >= 3 && sink.isControlEnabled()) {
                // EXACT RustDesk onThreeFingerVerticalDragUpdate: smooth Mouse Wheel Scroll!
                float y3 = (ev.getY(0) + ev.getY(1) + ev.getY(2)) / 3f;
                float dy = y3 - threeFingerY;
                threeFingerY = y3;
                scrollAccum += dy / (10f * dens);
                while (scrollAccum >= 1f) {
                    sink.onMouseWheel(120);
                    scrollAccum -= 1f;
                }
                while (scrollAccum <= -1f) {
                    sink.onMouseWheel(-120);
                    scrollAccum += 1f;
                }
            }
        } else if (action == MotionEvent.ACTION_POINTER_UP) {
            if (count == 2 && !threeFingerUsed && twoFingerTravel < 18f * dens
                    && sink.isControlEnabled()
                    && (System.currentTimeMillis() - twoFingerDownMs) < 280L) {
                // RustDesk 2-finger tap -> Right Click!
                haptic(HapticFeedbackConstants.KEYBOARD_TAP);
                sink.onMouseButton(1, true);
                sink.onMouseButton(1, false);
                triggerRipple();
            } else if (count == 3) {
                // Re-anchor 2-finger midpoint when lifting 3rd finger so viewport never jumps!
                int lifted = ev.getActionIndex();
                int i0 = lifted == 0 ? 1 : 0;
                int i1 = lifted == 2 ? 1 : 2;
                prevMidX = (ev.getX(i0) + ev.getX(i1)) * 0.5f;
                prevMidY = (ev.getY(i0) + ev.getY(i1)) * 0.5f;
                prevSpan = (float) Math.hypot(ev.getX(i1) - ev.getX(i0), ev.getY(i1) - ev.getY(i0));
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            lpProgressActive = false;
            mainHandler.removeCallbacks(longPressTask);
            if (doubleTapDragging) {
                doubleTapDragging = false;
                if (sink.isControlEnabled()) sink.onMouseButton(0, false);
            } else if (touchDirectDragging) {
                touchDirectDragging = false;
                if (sink.isControlEnabled()) sink.onMouseButton(0, false);
            } else if (action == MotionEvent.ACTION_UP && !moved && !longPressed && !multiTouchUsed
                    && sink.isControlEnabled()
                    && (System.currentTimeMillis() - downTimeMs) < 350L) {
                if (touchMode) mapDirectPoint(ev.getX(), ev.getY());
                sendCursorNow();
                haptic(HapticFeedbackConstants.KEYBOARD_TAP);
                sink.onMouseButton(0, true);
                sink.onMouseButton(0, false);
                lastTapUpMs = System.currentTimeMillis();
                triggerRipple();
            }
            requestRender();
        }
        return true;
    }

    private void mapDirectPoint(float vx, float vy) {
        if (dstRect.width() <= 0f || dstRect.height() <= 0f) return;
        float nx = Math.max(0f, Math.min(1f, (vx - dstRect.left) / dstRect.width()));
        float ny = Math.max(0f, Math.min(1f, (vy - dstRect.top) / dstRect.height()));
        curPxX = nx * (remoteW - 1f);
        curPxY = ny * (remoteH - 1f);
    }

    private void throttledCursorSend() {
        long now = System.currentTimeMillis();
        if (now - lastMoveSentMs >= 8L) {
            lastMoveSentMs = now;
            sendCursorNow();
        }
    }

    private void sendCursorNow() {
        int rx = Math.max(0, Math.min(remoteW - 1, Math.round(curPxX)));
        int ry = Math.max(0, Math.min(remoteH - 1, Math.round(curPxY)));
        sink.onMouseMove(rx, ry, remoteW, remoteH);
    }

    @Override public void surfaceCreated(SurfaceHolder holder) { surfaceReady = true; requestRender(); }
    @Override public void surfaceChanged(SurfaceHolder holder, int f, int w, int h) {
        if (w > h && zoom > 1.05f) {
            zoom = 1.0f; targetZoom = 1.0f; panX = 0f; panY = 0f; targetPanX = 0f; targetPanY = 0f;
            sink.onZoomChanged(1.0f);
        }
        requestRender();
    }
    @Override public void surfaceDestroyed(SurfaceHolder holder) {
        synchronized (surfaceLock) { surfaceReady = false; }
    }
}
