package com.tuonome.switchpad;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;

public class PadAccessibilityService extends AccessibilityService {

    public static PadAccessibilityService instance;
    private int screenW = 1920;
    private int screenH = 1080;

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
        instance = null;
    }

    // Simula il tocco sui pulsanti di Fortnite Mobile in base a percentuali dello schermo
    public void handleButton(String key, boolean pressed) {
        if (!pressed) return;

        float xPct = 0.5f;
        float yPct = 0.5f;

        switch (key) {
            case "SPARA":    xPct = 0.88f; yPct = 0.55f; break; // Tasto sparo destro Fortnite
            case "MIRA":     xPct = 0.92f; yPct = 0.35f; break; // Tasto mira
            case "SALTA":    xPct = 0.93f; yPct = 0.72f; break; // Salto
            case "ABBASSA":  xPct = 0.82f; yPct = 0.84f; break; // Abbassati
            case "RICARICA": xPct = 0.76f; yPct = 0.65f; break; // Ricarica / Interagisci
            case "PICCONE":  xPct = 0.60f; yPct = 0.90f; break; // Slot 1 (Piccone)
            case "ARMA_L":   xPct = 0.66f; yPct = 0.90f; break; // Slot Arma 2
            case "ARMA_R":   xPct = 0.72f; yPct = 0.90f; break; // Slot Arma 3
            case "CORRI":    xPct = 0.14f; yPct = 0.42f; break; // Scatto sopra stick sinistro
            default: return;
        }

        tapScreen(screenW * xPct, screenH * yPct, 45);
    }

    // Simula il movimento degli stick sinistro (camminata) e destro (visuale)
    public void handleStick(boolean isLeft, float nx, float ny) {
        if (nx == 0f && ny == 0f) return;

        float baseX = isLeft ? (screenW * 0.14f) : (screenW * 0.75f);
        float baseY = isLeft ? (screenH * 0.72f) : (screenH * 0.48f);
        float radius = isLeft ? 110f : 140f;

        Path path = new Path();
        path.moveTo(baseX, baseY);
        path.lineTo(baseX + (nx * radius), baseY + (ny * radius));

        GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(path, 0, 35);
        dispatchGesture(new GestureDescription.Builder().addStroke(stroke).build(), null, null);
    }

    private void tapScreen(float x, float y, long durationMs) {
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(path, 0, durationMs);
        dispatchGesture(new GestureDescription.Builder().addStroke(stroke).build(), null, null);
    }
}

