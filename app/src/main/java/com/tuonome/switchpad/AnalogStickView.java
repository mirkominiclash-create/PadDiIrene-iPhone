package com.tuonome.switchpad;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.View;

public class AnalogStickView extends View {

    public interface OnStickMoveListener {
        void onMove(byte x, byte y);
        void onStickClick(boolean pressed);
    }

    private OnStickMoveListener listener;
    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Vibrator vibrator;

    private float defaultX, defaultY;
    private float centerX, centerY;
    private float knobX, knobY;
    private float maxRadius = 150f;
    private float knobRadius = 60f;
    private boolean isTouching = false;
    private boolean wasAtEdge = false;
    private int activePointerId = MotionEvent.INVALID_POINTER_ID;
    private String stickSymbol = "♟";

    private long lastTapTime = 0;
    private boolean isStickClicked = false;
    private boolean autoSprintOnEdge = false;
    private boolean isEdgeSprinting = false;

    private float expoCurve = 1.6f;
    private float deadzone = 0.08f;

    public AnalogStickView(Context context) {
        super(context);
        vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);

        basePaint.setColor(Color.parseColor("#2AFFFFFF"));
        basePaint.setStyle(Paint.Style.FILL);

        knobPaint.setColor(Color.parseColor("#CC00E5FF"));
        knobPaint.setStyle(Paint.Style.FILL);

        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(68f);
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setOnStickMoveListener(OnStickMoveListener listener) {
        this.listener = listener;
    }

    public void setStickStyle(int color, String symbol) {
        knobPaint.setColor(color);
        this.stickSymbol = symbol;
        invalidate();
    }

    public void setAutoSprintOnEdge(boolean enabled) {
        this.autoSprintOnEdge = enabled;
    }

    public void setResponseTuning(float expoCurve, float deadzone, float maxRadius) {
        this.expoCurve = expoCurve;
        this.deadzone = deadzone;
        this.maxRadius = maxRadius;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        defaultX = w / 2f;
        defaultY = h / 2f;
        centerX = defaultX;
        centerY = defaultY;
        knobX = centerX;
        knobY = centerY;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawCircle(centerX, centerY, maxRadius, basePaint);
        canvas.drawCircle(knobX, knobY, knobRadius, knobPaint);

        float textY = knobY - ((textPaint.descent() + textPaint.ascent()) / 2f);
        canvas.drawText(stickSymbol, knobX, textY, textPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                activePointerId = event.getPointerId(0);
                long now = System.currentTimeMillis();
                if (now - lastTapTime < 260) {
                    isStickClicked = true;
                    triggerHaptic(18, 130);
                    if (listener != null) listener.onStickClick(true);
                }
                lastTapTime = now;

                isTouching = true;
                centerX = event.getX();
                centerY = event.getY();
                knobX = centerX;
                knobY = centerY;
                wasAtEdge = false;
                invalidate();
                return true;

            case MotionEvent.ACTION_MOVE:
                if (!isTouching || activePointerId == MotionEvent.INVALID_POINTER_ID) return false;
                int pointerIndex = event.findPointerIndex(activePointerId);
                if (pointerIndex < 0) return false;

                float dx = event.getX(pointerIndex) - centerX;
                float dy = event.getY(pointerIndex) - centerY;
                float distance = (float) Math.hypot(dx, dy);

                if (distance > maxRadius) {
                    float ratio = maxRadius / distance;
                    dx *= ratio;
                    dy *= ratio;
                    distance = maxRadius;

                    if (!wasAtEdge) {
                        triggerHaptic(10, 80);
                        wasAtEdge = true;
                    }
                } else if (distance < maxRadius * 0.9f) {
                    wasAtEdge = false;
                }

                knobX = centerX + dx;
                knobY = centerY + dy;

                if (autoSprintOnEdge) {
                    boolean shouldSprint = (dy < -maxRadius * 0.85f);
                    if (shouldSprint && !isEdgeSprinting) {
                        isEdgeSprinting = true;
                        triggerHaptic(14, 110);
                        if (listener != null) listener.onStickClick(true);
                    } else if (!shouldSprint && isEdgeSprinting) {
                        isEdgeSprinting = false;
                        if (!isStickClicked && listener != null) listener.onStickClick(false);
                    }
                }

                byte hidX = applyCurveAndConvert(dx / maxRadius);
                byte hidY = applyCurveAndConvert(dy / maxRadius);

                if (listener != null) listener.onMove(hidX, hidY);
                invalidate();
                return true;

            case MotionEvent.ACTION_POINTER_UP:
                int upIndex = event.getActionIndex();
                if (event.getPointerId(upIndex) == activePointerId) {
                    resetStick();
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                resetStick();
                return true;
        }
        return super.onTouchEvent(event);
    }

    private void resetStick() {
        isTouching = false;
        activePointerId = MotionEvent.INVALID_POINTER_ID;
        centerX = defaultX;
        centerY = defaultY;
        knobX = centerX;
        knobY = centerY;
        wasAtEdge = false;

        if (isStickClicked || isEdgeSprinting) {
            isStickClicked = false;
            isEdgeSprinting = false;
            if (listener != null) listener.onStickClick(false);
        }
        if (listener != null) listener.onMove((byte) 0, (byte) 0);
        invalidate();
    }

    private byte applyCurveAndConvert(float value) {
        float absVal = Math.abs(value);
        if (absVal < deadzone) return 0;
        float scaled = (absVal - deadzone) / (1f - deadzone);
        float curved = (float) Math.pow(scaled, expoCurve);
        int result = Math.round(Math.signum(value) * curved * 127f);
        return (byte) Math.max(-127, Math.min(127, result));
    }

    private void triggerHaptic(int ms, int amp) {
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, amp));
            } else {
                vibrator.vibrate(ms);
            }
        }
    }
}


