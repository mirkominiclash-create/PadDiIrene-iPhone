package com.tuonome.switchpad;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;

public class PadAccessibilityService extends AccessibilityService {

    public static PadAccessibilityService instance;
    private int screenW = 1920;
    private int screenH = 1080;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean isFiring = false;
    private boolean isAiming = false;

    private final Runnable rapidFireLoop = new Runnable() {
        @Override
        public void run() {
            if (isFiring) {
                tapScreen(screenW * 0.88f, screenH * 0.55f, 55);
                handler.postDelayed(this, 85);
            }
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        screenW = Math.max(dm.widthPixels, dm.heightPixels);
        screenH = Math.min(dm.widthPixels, dm.heightPixels);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override
    public void onInterrupt() {
        instance = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        isFiring = false;
        instance = null;
    }

    public void handleButton(String key, boolean pressed) {
        if ("SPARA".equals(key)) {
            if (pressed && !isFiring) {
                isFiring = true;
                handler.post(rapidFireLoop);
            } else if (!pressed) {
                isFiring = false;
                handler.removeCallbacks(rapidFireLoop);
            }
            return;
        }

        if ("MIRA".equals(key)) {
            if (pressed && !isAiming) {
                isAiming = true;
                tapScreen(screenW * 0.92f, screenH * 0.35f, 50);
            } else if (!pressed && isAiming) {
                isAiming = false;
                tapScreen(screenW * 0.92f, screenH * 0.35f, 50);
            }
            return;
        }

        if (!pressed) return;

        float xPct = 0.5f;
        float yPct = 0.5f;

        switch (key) {
            case "SALTA":    xPct = 0.93f; yPct = 0.72f; break;
            case "ABBASSA":  xPct = 0.82f; yPct = 0.84f; break;
            case "RICARICA": xPct = 0.76f; yPct = 0.65f; break;
            case "PICCONE":  xPct = 0.60f; yPct = 0.90f; break;
            case "ARMA_L":   xPct = 0.66f; yPct = 0.90f; break;
            case "ARMA_R":   xPct = 0.72f; yPct = 0.90f; break;
            case "CORRI":    xPct = 0.14f; yPct = 0.42f; break;
            case "DPAD_UP":  xPct = 0.78f; yPct = 0.12f; break; // Inventario / Zaino
            case "DPAD_DN":  xPct = 0.70f; yPct = 0.12f; break; // Emote
            case "DPAD_LF":  xPct = 0.62f; yPct = 0.12f; break; // Ping
            case "DPAD_RT":  xPct = 0.54f; yPct = 0.12f; break; // Squadra / Extra
            case "MAPPA":    xPct = 0.86f; yPct = 0.12f; break; // Mappa
            case "MENU":     xPct = 0.94f; yPct = 0.08f; break; // Menu
            default: return;
        }

        tapScreen(screenW * xPct, screenH * yPct, 45);
    }

    public void handleStick(boolean isLeft, float nx, float ny) {
        if (nx == 0f && ny == 0f) return;

        float baseX = isLeft ? (screenW * 0.14f) : (screenW * 0.72f);
        float baseY = isLeft ? (screenH * 0.72f) : (screenH * 0.48f);
        float radius = isLeft ? 115f : 155f;

        Path path = new Path();
        path.moveTo(baseX, baseY);
        path.lineTo(baseX + (nx * radius), baseY + (ny * radius));

        GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(path, 0, 30);
        dispatchGesture(new GestureDescription.Builder().addStroke(stroke).build(), null, null);
    }

    private void tapScreen(float x, float y, long durationMs) {
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(path, 0, durationMs);
        dispatchGesture(new GestureDescription.Builder().addStroke(stroke).build(), null, null);
    }
}


