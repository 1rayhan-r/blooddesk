package com.blooddesk.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/**
 * RustDesk-inspired translucent Floating Virtual Mouse (`floating_mouse.dart`) in native Android:
 * - Drag anywhere on its body to aim the pointer tip cleanly over any PC target
 * - Tap left button (`L`) = Left Click, right button (`R`) = Right Click
 * - Slide up/down on the crimson center scroll wheel = smooth Mouse Wheel scrolling
 */
public final class FloatingMouseView extends View {
    public interface Callback {
        void onFloatingAim(float viewX, float viewY);
        void onFloatingButton(int button, boolean down);
        void onFloatingWheel(int deltaY);
    }

    private final Callback cb;
    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wheelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bodyRect = new RectF();
    private final RectF wheelRect = new RectF();
    private final Path tipPath = new Path();

    private float downRawX, downRawY, startX, startY, lastRawY;
    private boolean dragging;
    private int pressedZone = 0; // 1=L, 2=R, 3=Wheel, 4=Body

    public FloatingMouseView(Context ctx, Callback cb) {
        super(ctx);
        this.cb = cb;
        float d = getResources().getDisplayMetrics().density;

        bodyPaint.setColor(Color.argb(188, 22, 24, 32));
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(1.5f * d);
        borderPaint.setColor(Color.argb(165, 255, 255, 255));
        activePaint.setColor(Color.argb(185, 217, 20, 58));
        wheelPaint.setColor(Color.rgb(217, 20, 58));
        textPaint.setColor(Color.argb(235, 245, 246, 248));
        textPaint.setTextSize(12f * d);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
        tipPaint.setColor(Color.WHITE);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        float d = getResources().getDisplayMetrics().density;
        float padTop = 14f * d;

        // Sharp pointer tip at top-left (exact aiming hotspot)
        tipPath.reset();
        tipPath.moveTo(2f * d, 2f * d);
        tipPath.lineTo(14f * d, 10f * d);
        tipPath.lineTo(7f * d, 15f * d);
        tipPath.close();
        c.drawPath(tipPath, tipPaint);

        // Mouse body
        bodyRect.set(4f * d, padTop, w - 4f * d, h - 4f * d);
        float rad = 22f * d;
        c.drawRoundRect(bodyRect, rad, rad, bodyPaint);

        float splitY = padTop + (bodyRect.height() * 0.48f);
        float midX = w * 0.5f;

        if (pressedZone == 1) {
            c.save();
            c.clipRect(bodyRect.left, bodyRect.top, midX, splitY);
            c.drawRoundRect(bodyRect, rad, rad, activePaint);
            c.restore();
        } else if (pressedZone == 2) {
            c.save();
            c.clipRect(midX, bodyRect.top, bodyRect.right, splitY);
            c.drawRoundRect(bodyRect, rad, rad, activePaint);
            c.restore();
        }

        // Divider lines
        c.drawLine(bodyRect.left, splitY, bodyRect.right, splitY, borderPaint);
        c.drawLine(midX, bodyRect.top, midX, splitY, borderPaint);
        c.drawRoundRect(bodyRect, rad, rad, borderPaint);

        // Center crimson scroll wheel pill
        float ww = 12f * d;
        float wh = 26f * d;
        wheelRect.set(midX - ww * 0.5f, padTop + 10f * d, midX + ww * 0.5f, padTop + 10f * d + wh);
        c.drawRoundRect(wheelRect, ww, ww, wheelPaint);

        // Labels L / R + subtle grip dots
        float lblY = padTop + 26f * d;
        c.drawText("L", bodyRect.left + bodyRect.width() * 0.24f, lblY, textPaint);
        c.drawText("R", bodyRect.left + bodyRect.width() * 0.76f, lblY, textPaint);
        c.drawText("⋮⋮", midX, splitY + bodyRect.height() * 0.30f, textPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        float d = getResources().getDisplayMetrics().density;
        float x = ev.getX();
        float y = ev.getY();

        if (action == MotionEvent.ACTION_DOWN) {
            downRawX = ev.getRawX();
            downRawY = ev.getRawY();
            lastRawY = downRawY;
            startX = getX();
            startY = getY();
            dragging = false;

            float splitY = 14f * d + (bodyRect.height() * 0.48f);
            if (wheelRect.contains(x, y) || (Math.abs(x - getWidth() * 0.5f) < 12f * d && y < splitY)) {
                pressedZone = 3;
            } else if (y < splitY) {
                pressedZone = x < getWidth() * 0.5f ? 1 : 2;
            } else {
                pressedZone = 4;
            }
            invalidate();
            return true;
        } else if (action == MotionEvent.ACTION_MOVE) {
            float dx = ev.getRawX() - downRawX;
            float dy = ev.getRawY() - downRawY;
            if (pressedZone == 3) {
                float step = ev.getRawY() - lastRawY;
                if (Math.abs(step) >= 8f * d) {
                    lastRawY = ev.getRawY();
                    cb.onFloatingWheel(step > 0 ? -120 : 120);
                }
                return true;
            }
            if (!dragging && Math.hypot(dx, dy) > 6f * d) dragging = true;
            if (dragging) {
                View parent = (View) getParent();
                float nx = Math.max(0f, Math.min(parent.getWidth() - getWidth(), startX + dx));
                float ny = Math.max(0f, Math.min(parent.getHeight() - getHeight(), startY + dy));
                setX(nx);
                setY(ny);
                cb.onFloatingAim(nx + 2f * d, ny + 2f * d);
            }
            return true;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (action == MotionEvent.ACTION_UP && !dragging && (pressedZone == 1 || pressedZone == 2)) {
                cb.onFloatingAim(getX() + 2f * d, getY() + 2f * d);
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                int btn = pressedZone == 1 ? 0 : 1;
                cb.onFloatingButton(btn, true);
                cb.onFloatingButton(btn, false);
            }
            pressedZone = 0;
            invalidate();
            return true;
        }
        return true;
    }
}
