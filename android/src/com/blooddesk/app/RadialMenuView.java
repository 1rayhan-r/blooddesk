package com.blooddesk.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/**
 * CS:GO Buy-Menu inspired 6-wedge Radial Command Wheel for BloodDesk Android v1.0.0.
 * Matches classic CS:GO radial geometry:
 * - Translucent dark obsidian circle with 6 crisp 60-degree wedges numbered 1..6 around inner ring
 * - Central circular BloodDesk crimson emblem hub (Back on sub-wheels / Close on main wheel)
 * - Crimson active wedge highlight + outer rim glow + haptic tick on wedge transition
 * - Works BOTH via Tap-to-Open -> Tap Slice AND Press-Hold-Drag-Release flick straight from the Blood Orb!
 */
public final class RadialMenuView extends View {
    public interface Listener {
        void onRadialAction(String actionId);
        void onRadialDismissed();
    }

    public static final class Slice {
        public final String id;
        public final String label;
        public final boolean active;
        public final boolean danger;

        public Slice(String id, String label, boolean active, boolean danger) {
            this.id = id;
            this.label = label;
            this.active = active;
            this.danger = danger;
        }
    }

    private final Listener listener;
    private final Paint scrimPaint = new Paint();
    private final Paint wheelBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hoverWedgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint activeWedgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hoverArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hubFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hubRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dropMainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dropHiPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint numPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF outerOval = new RectF();
    private final RectF innerOval = new RectF();
    private final Path wedgePath = new Path();
    private final Path dropPath = new Path();

    private Slice[] slices = new Slice[6];
    private String wheelTitle = "";
    private boolean isSubMenu = false;
    private int hoveredIdx = -1;
    private boolean hapticsEnabled = true;

    private float cx, cy, outerR, innerR;

    public RadialMenuView(Context ctx, Listener listener) {
        super(ctx);
        this.listener = listener;
        setVisibility(GONE);

        float d = getResources().getDisplayMetrics().density;
        scrimPaint.setColor(Color.argb(132, 4, 5, 8));

        wheelBgPaint.setStyle(Paint.Style.FILL);
        wheelBgPaint.setColor(Color.argb(232, 11, 12, 17));

        hoverWedgePaint.setStyle(Paint.Style.FILL);
        hoverWedgePaint.setColor(Color.argb(118, 217, 20, 58));

        activeWedgePaint.setStyle(Paint.Style.FILL);
        activeWedgePaint.setColor(Color.argb(46, 217, 20, 58));

        hoverArcPaint.setStyle(Paint.Style.STROKE);
        hoverArcPaint.setStrokeWidth(3.2f * d);
        hoverArcPaint.setColor(Color.rgb(240, 37, 77));

        dividerPaint.setStyle(Paint.Style.STROKE);
        dividerPaint.setStrokeWidth(1.25f * d);
        dividerPaint.setColor(Color.argb(56, 255, 255, 255));

        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(2.2f * d);
        rimPaint.setColor(Color.argb(72, 255, 255, 255));

        hubFillPaint.setStyle(Paint.Style.FILL);
        hubFillPaint.setColor(Color.rgb(16, 17, 24));

        hubRimPaint.setStyle(Paint.Style.STROKE);
        hubRimPaint.setStrokeWidth(2.0f * d);
        hubRimPaint.setColor(Color.rgb(217, 20, 58));

        dropMainPaint.setStyle(Paint.Style.FILL);
        dropMainPaint.setColor(Color.rgb(217, 20, 58));

        dropHiPaint.setStyle(Paint.Style.FILL);
        dropHiPaint.setColor(Color.rgb(255, 64, 96));

        labelPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        labelPaint.setTextAlign(Paint.Align.CENTER);

        numPaint.setTypeface(Typeface.MONOSPACE);
        numPaint.setTextAlign(Paint.Align.CENTER);
        numPaint.setColor(Color.argb(165, 200, 206, 220));

        titlePaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        titlePaint.setTextAlign(Paint.Align.CENTER);
        titlePaint.setColor(Color.argb(215, 244, 245, 248));
    }

    public void setHapticsEnabled(boolean enabled) {
        this.hapticsEnabled = enabled;
    }

    public void open(String title, Slice[] items, boolean subMenu) {
        this.wheelTitle = title != null ? title : "";
        this.slices = items != null ? items : new Slice[0];
        this.isSubMenu = subMenu;
        this.hoveredIdx = -1;
        setVisibility(VISIBLE);
        setAlpha(0f);
        setScaleX(0.92f);
        setScaleY(0.92f);
        animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(110L).start();
        invalidate();
    }

    public void close() {
        hoveredIdx = -1;
        setVisibility(GONE);
    }

    public boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    /** External drag-tracking entry point so press-hold-flick from the Blood Orb seamlessly highlights & picks a slice! */
    public void trackScreenPoint(float x, float y) {
        updateGeometry();
        int idx = hitWedge(x, y);
        if (idx != hoveredIdx) {
            hoveredIdx = idx;
            if (idx >= 0 && hapticsEnabled) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            invalidate();
        }
    }

    /** Completes a press-hold-flick gesture: triggers hovered slice if any, otherwise keeps wheel open for tap! */
    public boolean commitFlickPoint(float x, float y) {
        updateGeometry();
        int idx = hitWedge(x, y);
        hoveredIdx = -1;
        invalidate();
        if (idx >= 0 && idx < slices.length && slices[idx] != null) {
            if (hapticsEnabled) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            listener.onRadialAction(slices[idx].id);
            return true;
        }
        return false;
    }

    private void updateGeometry() {
        int w = getWidth(), h = getHeight();
        cx = w * 0.5f;
        cy = h * 0.5f;
        float minDim = Math.min(w, h);
        float d = getResources().getDisplayMetrics().density;
        outerR = Math.min(minDim * 0.43f, 168f * d);
        innerR = outerR * 0.24f;
        outerOval.set(cx - outerR, cy - outerR, cx + outerR, cy + outerR);
        innerOval.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR);
    }

    // Exact CS:GO 6-wedge layout: vertical divider at -90 deg (top) and +90 deg (bottom):
    // 0 (label "1"): top-left     [-150 .. -90]
    // 1 (label "2"): top-right    [-90  .. -30]
    // 2 (label "3"): mid-right    [-30  .. +30]
    // 3 (label "4"): bottom-right [+30  .. +90]
    // 4 (label "5"): bottom-left  [+90  .. +150]
    // 5 (label "6"): mid-left     [+150 .. +210]
    private static float wedgeStartDeg(int idx) {
        return -150f + idx * 60f;
    }

    private int hitWedge(float x, float y) {
        float dx = x - cx;
        float dy = y - cy;
        float dist = (float) Math.hypot(dx, dy);
        if (dist <= innerR || dist > outerR * 1.18f) return -1;
        double deg = Math.toDegrees(Math.atan2(dy, dx)); // -180..+180
        // Shift so -150 deg maps to 0
        double shifted = deg + 150.0;
        while (shifted < 0.0) shifted += 360.0;
        while (shifted >= 360.0) shifted -= 360.0;
        int idx = (int) (shifted / 60.0);
        return (idx >= 0 && idx < slices.length) ? idx : -1;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        updateGeometry();
        float d = getResources().getDisplayMetrics().density;

        // Dimmed backdrop
        c.drawRect(0, 0, getWidth(), getHeight(), scrimPaint);

        // Main circular obsidian plate
        c.drawCircle(cx, cy, outerR, wheelBgPaint);

        // Draw active & hovered wedge fills
        for (int i = 0; i < slices.length && i < 6; i++) {
            Slice s = slices[i];
            if (s == null) continue;
            float start = wedgeStartDeg(i);
            boolean isHov = (i == hoveredIdx);
            if (isHov || s.active) {
                wedgePath.reset();
                wedgePath.arcTo(outerOval, start, 60f, true);
                wedgePath.arcTo(innerOval, start + 60f, -60f, false);
                wedgePath.close();
                c.drawPath(wedgePath, isHov ? hoverWedgePaint : activeWedgePaint);
            }
            if (isHov) {
                c.drawArc(outerOval, start + 1f, 58f, false, hoverArcPaint);
            }
        }

        // Crisp 6 radial dividers (CS:GO signature geometry)
        for (int i = 0; i < 6; i++) {
            double rad = Math.toRadians(wedgeStartDeg(i));
            float x0 = cx + (float) Math.cos(rad) * innerR;
            float y0 = cy + (float) Math.sin(rad) * innerR;
            float x1 = cx + (float) Math.cos(rad) * outerR;
            float y1 = cy + (float) Math.sin(rad) * outerR;
            c.drawLine(x0, y0, x1, y1, dividerPaint);
        }

        // Outer rim
        c.drawCircle(cx, cy, outerR, rimPaint);

        // Wedge numbers (1..6 around inner ring) & labels
        labelPaint.setTextSize(12.5f * d);
        numPaint.setTextSize(10.5f * d);
        float numR = innerR + (outerR - innerR) * 0.20f;
        float lblR = innerR + (outerR - innerR) * 0.61f;

        for (int i = 0; i < slices.length && i < 6; i++) {
            Slice s = slices[i];
            if (s == null) continue;
            double midRad = Math.toRadians(wedgeStartDeg(i) + 30f);
            float cos = (float) Math.cos(midRad);
            float sin = (float) Math.sin(midRad);

            boolean isHov = (i == hoveredIdx);
            numPaint.setColor(isHov ? Color.rgb(255, 190, 202) : Color.argb(165, 195, 202, 216));
            c.drawText(String.valueOf(i + 1), cx + cos * numR, cy + sin * numR + 4f * d, numPaint);

            if (s.danger && !isHov) labelPaint.setColor(Color.rgb(255, 128, 148));
            else if (isHov || s.active) labelPaint.setColor(Color.WHITE);
            else labelPaint.setColor(Color.rgb(218, 222, 232));

            c.drawText(s.label, cx + cos * lblR, cy + sin * lblR + 4.5f * d, labelPaint);
        }

        // Center circular BloodDesk emblem hub
        c.drawCircle(cx, cy, innerR, hubFillPaint);
        c.drawCircle(cx, cy, innerR, hubRimPaint);

        if (isSubMenu) {
            titlePaint.setTextSize(18f * d);
            c.drawText("←", cx, cy + 6.5f * d, titlePaint);
        } else {
            // Geometric Blood drop emblem inside hub
            float dr = innerR * 0.44f;
            dropPath.reset();
            dropPath.moveTo(cx, cy - dr * 1.15f);
            dropPath.cubicTo(cx + dr * 1.05f, cy + dr * 0.15f, cx + dr * 0.92f, cy + dr * 1.05f, cx, cy + dr * 1.05f);
            dropPath.cubicTo(cx - dr * 0.92f, cy + dr * 1.05f, cx - dr * 1.05f, cy + dr * 0.15f, cx, cy - dr * 1.15f);
            dropPath.close();
            c.drawPath(dropPath, dropMainPaint);
            c.drawCircle(cx + dr * 0.22f, cy + dr * 0.12f, dr * 0.18f, dropHiPaint);
        }

        if (!wheelTitle.isEmpty()) {
            titlePaint.setTextSize(12f * d);
            c.drawText(wheelTitle, cx, cy - outerR - 12f * d, titlePaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!isOpen()) return false;
        int action = ev.getActionMasked();
        float x = ev.getX(), y = ev.getY();
        updateGeometry();

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            int idx = hitWedge(x, y);
            if (idx != hoveredIdx) {
                hoveredIdx = idx;
                if (idx >= 0 && hapticsEnabled) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                invalidate();
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP) {
            float dist = (float) Math.hypot(x - cx, y - cy);
            int idx = hitWedge(x, y);
            hoveredIdx = -1;
            invalidate();
            if (dist <= innerR) {
                if (hapticsEnabled) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (isSubMenu) listener.onRadialAction("BACK");
                else listener.onRadialDismissed();
            } else if (idx >= 0 && idx < slices.length && slices[idx] != null) {
                if (hapticsEnabled) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                listener.onRadialAction(slices[idx].id);
            } else {
                listener.onRadialDismissed();
            }
            return true;
        }
        if (action == MotionEvent.ACTION_CANCEL) {
            hoveredIdx = -1;
            invalidate();
            return true;
        }
        return true;
    }
}
