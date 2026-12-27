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
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

/**
 * Ultra-accessible hardware-blitted remote viewport:
 * - True 1:1 isotropic Trackpad cursor (same speed horizontally & vertically regardless of monitor aspect!)
 * - Smooth animated zoom (1.0x -> 8.0x) via pinch-to-zoom, accessible +/- buttons, and 1-tap Fit / Fill Screen
 * - Smart auto-follow camera: moving cursor near zoomed viewport edges glides camera smoothly (1-handed control!)
 * - Dedicated right-edge thumb scroll rail for effortless scrolling even while zoomed in
 * - Scalable high-visibility cursor (Normal / Large / XL) + visual long-press ring & crimson tap confirmation
 * - Direct Touch mode with accurate tap, double-tap, and animated long-press right-click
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
    private final ScaleGestureDetector scaleDetector;
    private final Runnable longPressTask;
    private final Runnable animTick;

    private volatile boolean surfaceReady;
    private Bitmap bitmap;
    private Canvas backCanvas;
    private int remoteW;
    private int remoteH;

    // Accessibility & ergonomics config
    private volatile boolean trackpadMode = true;
    private volatile boolean dragLocked = false;
    private volatile boolean autoFollow = true;
    private volatile boolean scrollRailEnabled = true;
    private volatile boolean hapticsEnabled = true;
    private volatile float pointerGain = 1.0f;
    private volatile float cursorScale = 1.35f;

    // Cursor in remote-pixel coordinates (exact 1:1 isotropic tracking!)
    private float curPxX = 0f;
    private float curPxY = 0f;
    private boolean cursorInitialized = false;

    // Smooth camera state (current + animated targets)
    private float zoom = 1.0f;
    private float targetZoom = 1.0f;
    private float panX = 0f;
    private float panY = 0f;
    private float targetPanX = 0f;
    private float targetPanY = 0f;
    private boolean animatingCamera = false;

    // Visual feedback states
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

    // Touch gesture states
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
        railTrackPaint.setColor(Color.argb(95, 25, 27, 36));
        railThumbPaint.setStyle(Paint.Style.FILL);
        railThumbPaint.setColor(Color.argb(175, 217, 20, 58));

        this.animTick = new Runnable() {
            @Override
            public void run() {
                boolean keepRunning = false;
                if (animatingCamera) {
                    zoom += (targetZoom - zoom) * 0.34f;
                    panX += (targetPanX - panX) * 0.34f;
                    panY += (targetPanY - panY) * 0.34f;
                    if (Math.abs(targetZoom - zoom) < 0.01f
                            && Math.abs(targetPanX - panX) < 1f
                            && Math.abs(targetPanY - panY) < 1f) {
                        zoom = targetZoom;
                        panX = targetPanX;
                        panY = targetPanY;
                        animatingCamera = false;
                    } else {
                        keepRunning = true;
                    }
                    sink.onZoomChanged(zoom);
                }
                if (lpProgressActive || (rippleX >= 0f && System.currentTimeMillis() - rippleTimeMs < 240L)) {
                    keepRunning = true;
                }
                drawNow();
                if (keepRunning && surfaceReady) {
                    mainHandler.postDelayed(this, 16L);
                }
            }
        };

        this.longPressTask = () -> {
            lpProgressActive = false;
            if (!trackpadMode && !moved && !multiTouchUsed && this.sink.isControlEnabled()) {
                longPressed = true;
                haptic(HapticFeedbackConstants.LONG_PRESS);
                this.sink.onMouseButton(1, true);
                this.sink.onMouseButton(1, false);
                triggerRipple();
            }
        };

        this.scaleDetector = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                animatingCamera = false;
                float prevZoom = zoom;
                float nextZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * d.getScaleFactor()));
                if (nextZoom <= 1.03f) {
                    zoom = 1.0f;
                    panX = 0f;
                    panY = 0f;
                } else {
                    float cx = getWidth() * 0.5f;
                    float cy = getHeight() * 0.5f;
                    float fx = d.getFocusX() - cx;
                    float fy = d.getFocusY() - cy;
                    float ratio = nextZoom / prevZoom;
                    panX = fx - (fx - panX) * ratio;
                    panY = fy - (fy - panY) * ratio;
                    zoom = nextZoom;
                }
                targetZoom = zoom;
                targetPanX = panX;
                targetPanY = panY;
                sink.onZoomChanged(zoom);
                drawNow();
                return true;
            }
        });

        getHolder().addCallback(this);
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    public void applyPrefs(UiPrefs p) {
        this.trackpadMode = p.trackpadDefault;
        this.autoFollow = p.autoFollowCursor;
        this.scrollRailEnabled = p.scrollRail;
        this.hapticsEnabled = p.haptics;
        this.pointerGain = p.pointerGainMultiplier();
        this.cursorScale = p.cursorScaleFactor();
        drawNow();
    }

    public boolean isTrackpadMode() { return trackpadMode; }

    public void setTrackpadMode(boolean enabled) {
        this.trackpadMode = enabled;
        drawNow();
    }

    public boolean isDragLocked() { return dragLocked; }

    public void setDragLocked(boolean locked) {
        if (this.dragLocked != locked) {
            this.dragLocked = locked;
            if (sink.isControlEnabled()) sink.onMouseButton(0, locked);
            drawNow();
        }
    }

    public float getZoom() { return zoom; }

    /** Smoothly steps zoom around the current cursor position (for accessible +/- buttons). */
    public void stepZoom(float factor) {
        float next = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, targetZoom * factor));
        if (next <= 1.06f) {
            resetZoom();
            return;
        }
        zoomToCursor(next);
    }

    /** Toggles between Full Fit (1.0x) and Readable Fill Height (auto-calculated for ultrawide portrait!). */
    public void toggleFitOrFill() {
        if (zoom > 1.15f) {
            resetZoom();
        } else {
            float fillZoom = computeFillZoom();
            zoomToCursor(Math.max(2.0f, Math.min(4.5f, fillZoom)));
        }
    }

    /** Zooms cleanly so the current cursor is centered in the visible viewport. */
    public void zoomToCursor(float nextZoom) {
        int vw = getWidth();
        int vh = getHeight();
        if (vw <= 0 || vh <= 0 || remoteW <= 0 || remoteH <= 0) {
            targetZoom = nextZoom;
            zoom = nextZoom;
            sink.onZoomChanged(zoom);
            drawNow();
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
        startAnim();
    }

    /** Centers the camera smoothly on the cursor (used when soft keyboard opens so typed box stays visible!). */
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
        startAnim();
    }

    private float computeFillZoom() {
        int vw = getWidth();
        int vh = getHeight();
        if (vw <= 0 || vh <= 0 || remoteW <= 0 || remoteH <= 0) return 2.2f;
        float fitScale = Math.min((float) vw / remoteW, (float) vh / remoteH);
        float fillScale = Math.max((float) vw / remoteW, (float) vh / remoteH);
        return Math.min(4.5f, Math.max(1.8f, (fillScale / Math.max(0.0001f, fitScale)) * 0.85f));
    }

    private void startAnim() {
        animatingCamera = true;
        mainHandler.removeCallbacks(animTick);
        mainHandler.post(animTick);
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
            if (bitmap != null && x0 + tw <= remoteW && y0 + th <= remoteH) {
                bitmap.setPixels(argb, 0, tw, x0, y0, tw, th);
            }
        }
    }

    /** Hardware-accelerated libjpeg-turbo NEON decode + zero-contention blit onto back framebuffer. */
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
        drawNow();
    }

    private void haptic(int kind) {
        if (hapticsEnabled) performHapticFeedback(kind);
    }

    private void triggerRipple() {
        if (dstRect.width() > 0f && dstRect.height() > 0f && remoteW > 0 && remoteH > 0) {
            rippleX = dstRect.left + (curPxX / remoteW) * dstRect.width();
            rippleY = dstRect.top + (curPxY / remoteH) * dstRect.height();
            rippleTimeMs = System.currentTimeMillis();
            mainHandler.removeCallbacks(animTick);
            mainHandler.post(animTick);
        }
    }

    private void drawNow() {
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

                        // Draw high-visibility scalable cursor in Trackpad mode (or when Drag locked)
                        if (trackpadMode || dragLocked) {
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

                        // Long-press right-click radial progress ring (Direct Touch mode)
                        if (lpProgressActive) {
                            float elapsed = Math.min(1f, (System.currentTimeMillis() - lpStartMs) / 420f);
                            float r = 22f * dens;
                            RectF oval = new RectF(lpX - r, lpY - r, lpX + r, lpY + r);
                            canvas.drawArc(oval, -90f, 360f * elapsed, false, lpRingPaint);
                        }

                        // Subtle crimson tap confirmation ring
                        long age = System.currentTimeMillis() - rippleTimeMs;
                        if (rippleX >= 0f && age >= 0 && age < 240L) {
                            float t = age / 240f;
                            int alpha = (int) ((1f - t) * 210f);
                            ripplePaint.setColor(Color.argb(alpha, 239, 35, 74));
                            float r = (6f + t * 22f) * dens;
                            canvas.drawCircle(rippleX, rippleY, r, ripplePaint);
                        }

                        // Tactile right-edge thumb scroll rail
                        if (scrollRailEnabled && vw > 0 && vh > 0) {
                            float rw = 6f * dens;
                            float pad = 8f * dens;
                            float rh = Math.min(vh * 0.44f, 220f * dens);
                            float top = (vh - rh) * 0.5f;
                            railRect.set(vw - pad - rw, top, vw - pad, top + rh);
                            canvas.drawRoundRect(railRect, rw, rw, railTrackPaint);
                            float th = Math.max(28f * dens, rh * 0.24f);
                            float ty = top + (rh - th) * railThumbPos;
                            railThumbPaint.setAlpha(scrollingOnRail ? 235 : 130);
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

    /** Gently pans the zoomed camera whenever the cursor approaches viewport edges (one-handed navigation!). */
    private void autoFollowIfZoomed() {
        if (!autoFollow || zoom <= 1.05f || dstRect.width() <= 0f || remoteW <= 0 || remoteH <= 0) return;
        int vw = getWidth();
        int vh = getHeight();
        if (vw <= 0 || vh <= 0) return;

        float cx = dstRect.left + (curPxX / remoteW) * dstRect.width();
        float cy = dstRect.top + (curPxY / remoteH) * dstRect.height();
        float marginX = vw * 0.18f;
        float marginY = vh * 0.18f;

        if (cx < marginX) panX += (marginX - cx);
        else if (cx > vw - marginX) panX -= (cx - (vw - marginX));

        if (cy < marginY) panY += (marginY - cy);
        else if (cy > vh - marginY) panY -= (cy - (vh - marginY));

        targetPanX = panX;
        targetPanY = panY;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        scaleDetector.onTouchEvent(ev);
        if (remoteW <= 0 || remoteH <= 0) return true;

        int action = ev.getActionMasked();
        float dens = getResources().getDisplayMetrics().density;
        float slop = 10f * dens;
        float railHitZone = 34f * dens;

        // 1. Right-edge thumb scroll rail (effortless 1-finger vertical scrolling even while zoomed!)
        if (action == MotionEvent.ACTION_DOWN && scrollRailEnabled && ev.getPointerCount() == 1
                && ev.getX() >= getWidth() - railHitZone
                && ev.getY() >= railRect.top - 24f * dens
                && ev.getY() <= railRect.bottom + 24f * dens) {
            scrollingOnRail = true;
            railLastY = ev.getY();
            haptic(HapticFeedbackConstants.KEYBOARD_TAP);
            drawNow();
            return true;
        }
        if (scrollingOnRail) {
            if (action == MotionEvent.ACTION_MOVE) {
                float dy = ev.getY() - railLastY;
                if (Math.abs(dy) >= 8f * dens) {
                    railLastY = ev.getY();
                    railThumbPos = Math.max(0f, Math.min(1f, (ev.getY() - railRect.top) / Math.max(1f, railRect.height())));
                    if (sink.isControlEnabled()) {
                        sink.onMouseWheel(dy > 0 ? -120 : 120);
                    }
                    drawNow();
                }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                scrollingOnRail = false;
                railThumbPos = 0.5f;
                drawNow();
            }
            return true;
        }

        if (action == MotionEvent.ACTION_DOWN) {
            animatingCamera = false;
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
            lpProgressActive = false;

            if (trackpadMode && sink.isControlEnabled() && (downTimeMs - lastTapUpMs) < 260L) {
                // Double-tap-and-hold -> click-and-drag cleanly in Trackpad mode
                doubleTapDragging = true;
                sink.onMouseButton(0, true);
                haptic(HapticFeedbackConstants.KEYBOARD_TAP);
            } else if (!trackpadMode && sink.isControlEnabled()) {
                mapDirectPoint(downX, downY);
                sendCursorNow();
                lpProgressActive = true;
                lpX = downX;
                lpY = downY;
                lpStartMs = downTimeMs;
                mainHandler.removeCallbacks(longPressTask);
                mainHandler.postDelayed(longPressTask, 420L);
                mainHandler.removeCallbacks(animTick);
                mainHandler.post(animTick);
            }
        } else if (action == MotionEvent.ACTION_POINTER_DOWN && ev.getPointerCount() >= 2) {
            moved = true;
            multiTouchUsed = true;
            lpProgressActive = false;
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
                    lpProgressActive = false;
                    mainHandler.removeCallbacks(longPressTask);
                }
                if (sink.isControlEnabled()) {
                    if (trackpadMode) {
                        float dx = x - lastX;
                        float dy = y - lastY;
                        lastX = x;
                        lastY = y;

                        // True 1:1 isotropic pixel mapping: identical physical feel in X and Y!
                        float speedDp = (float) Math.hypot(dx, dy) / Math.max(1f, dens);
                        float accel = (1.0f + Math.min(2.2f, speedDp * 0.11f)) * pointerGain;
                        float pxPerViewPx = (dstRect.width() > 1f) ? (remoteW / dstRect.width()) : 1.5f;
                        // Cap sensitivity gently so zoomed-in fine aim stays surgical and zoomed-out stays reachable.
                        float scale = Math.max(0.45f, Math.min(2.4f, pxPerViewPx * 0.85f)) * accel;

                        curPxX = Math.max(0f, Math.min(remoteW - 1f, curPxX + dx * scale));
                        curPxY = Math.max(0f, Math.min(remoteH - 1f, curPxY + dy * scale));
                        autoFollowIfZoomed();
                        throttledCursorSend();
                        drawNow();
                    } else {
                        mapDirectPoint(x, y);
                        throttledCursorSend();
                        drawNow();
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
                    targetPanX = panX;
                    targetPanY = panY;
                    lastMidX = midX;
                    lastMidY = midY;
                    drawNow();
                } else if (sink.isControlEnabled() && Math.abs(dy) >= 12f * dens) {
                    lastMidY = midY;
                    sink.onMouseWheel(dy > 0 ? 120 : -120);
                }
            }
        } else if (action == MotionEvent.ACTION_POINTER_UP && ev.getPointerCount() == 2) {
            // Crisp 2-finger tap -> Right Click!
            if (!twoFingerMoved && !scaleDetector.isInProgress()
                    && sink.isControlEnabled()
                    && (System.currentTimeMillis() - twoFingerDownMs) < 280L) {
                haptic(HapticFeedbackConstants.KEYBOARD_TAP);
                sink.onMouseButton(1, true);
                sink.onMouseButton(1, false);
                triggerRipple();
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            lpProgressActive = false;
            mainHandler.removeCallbacks(longPressTask);
            if (doubleTapDragging) {
                doubleTapDragging = false;
                if (sink.isControlEnabled()) sink.onMouseButton(0, false);
            } else if (action == MotionEvent.ACTION_UP && !moved && !longPressed && !multiTouchUsed
                    && sink.isControlEnabled()
                    && (System.currentTimeMillis() - downTimeMs) < 350L) {
                if (!trackpadMode) mapDirectPoint(ev.getX(), ev.getY());
                sendCursorNow();
                haptic(HapticFeedbackConstants.KEYBOARD_TAP);
                sink.onMouseButton(0, true);
                sink.onMouseButton(0, false);
                lastTapUpMs = System.currentTimeMillis();
                triggerRipple();
            }
            drawNow();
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

    @Override public void surfaceCreated(SurfaceHolder holder) { surfaceReady = true; drawNow(); }
    @Override public void surfaceChanged(SurfaceHolder holder, int f, int w, int h) {
        if (w > h && zoom > 1.05f) {
            // Reset portrait zoom cleanly when rotating to Landscape so full desktop fits crisply!
            zoom = 1.0f; targetZoom = 1.0f; panX = 0f; panY = 0f; targetPanX = 0f; targetPanY = 0f;
            sink.onZoomChanged(1.0f);
        }
        drawNow();
    }
    @Override public void surfaceDestroyed(SurfaceHolder holder) {
        synchronized (surfaceLock) { surfaceReady = false; }
    }
}
