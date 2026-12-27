package com.tuonome.switchpad;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import java.util.List;

public class MainActivity extends AppCompatActivity implements SensorEventListener {

    private HidGamepadHelper gamepadHelper;
    private PadEffectsView effectsView;
    private TextView statusText;
    private SensorManager sensorManager;
    private Sensor gyroscopeSensor;
    private long lastWeaponFlickTime = 0;
    private static final float FLICK_THRESHOLD = 3.5f;
    private static final long FLICK_COOLDOWN_MS = 450;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Vibrator vibrator;
    private int screenW, screenH;
    private boolean isAimLocked = false;

    @SuppressLint("ClickableViewAccessibility")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[] {
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_ADVERTISE
                }, 101);
            }
        }

        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            gyroscopeSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        }

        DisplayMetrics dm = getResources().getDisplayMetrics();
        screenW = dm.widthPixels;
        screenH = dm.heightPixels;
        int W = screenW;
        int H = screenH;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#111118"));

        AnalogStickView leftStick = new AnalogStickView(this);
        leftStick.setStickStyle(Color.parseColor("#CC00E5FF"), "\u265F");
        leftStick.setAutoSprintOnEdge(false);
        leftStick.setResponseTuning(1.5f, 0.14f, 150f);
        FrameLayout.LayoutParams leftStickParams = new FrameLayout.LayoutParams((int)(W * 0.30), (int)(H * 0.44), Gravity.TOP | Gravity.START);
        leftStickParams.setMargins((int)(W * 0.15), (int)(H * 0.22), 0, 0);
        root.addView(leftStick, leftStickParams);

        AnalogStickView rightStick = new AnalogStickView(this);
        rightStick.setStickStyle(Color.parseColor("#CCFF2A85"), "\u2659");
        rightStick.setResponseTuning(1.25f, 0.09f, 175f);
        FrameLayout.LayoutParams rightStickParams = new FrameLayout.LayoutParams((int)(W * 0.30), (int)(H * 0.44), Gravity.BOTTOM | Gravity.END);
        rightStickParams.setMargins(0, 0, (int)(W * 0.22), (int)(H * 0.04));
        root.addView(rightStick, rightStickParams);

        statusText = new TextView(this);
        statusText.setText("Tocca qui per connettere il Tablet");
        statusText.setTextColor(Color.WHITE);
        statusText.setTextSize(11f);
        statusText.setPadding(24, 10, 24, 10);

        GradientDrawable statusBg = new GradientDrawable();
        statusBg.setColor(Color.parseColor("#33FFFFFF"));
        statusBg.setCornerRadius(30f);
        statusBg.setStroke(2, Color.parseColor("#6600E5FF"));
        statusText.setBackground(statusBg);

        FrameLayout.LayoutParams statusParams = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP | Gravity.CENTER_HORIZONTAL
        );
        statusParams.topMargin = (int)(H * 0.16);
        root.addView(statusText, statusParams);

        statusText.setOnClickListener(v -> showDevicePickerDialog());

        gamepadHelper = new HidGamepadHelper(this, (status, connected) -> runOnUiThread(() -> {
            statusText.setText(status);
            statusText.setTextColor(connected ? Color.parseColor("#00E676") : Color.WHITE);
            statusBg.setStroke(2, connected ? Color.parseColor("#00E676") : Color.parseColor("#6600E5FF"));
            if (connected && effectsView != null) {
                effectsView.triggerEffect(W / 2f, H / 2f, PadEffectsView.EffectType.QUEEN);
            }
        }));

        leftStick.setOnStickMoveListener(new AnalogStickView.OnStickMoveListener() {
            @Override public void onMove(byte x, byte y) { gamepadHelper.setLeftStick(x, y); }
            @Override public void onStickClick(boolean pressed) { gamepadHelper.setButton(HidGamepadHelper.BTN_L3, pressed); }
        });

        rightStick.setOnStickMoveListener(new AnalogStickView.OnStickMoveListener() {
            @Override public void onMove(byte x, byte y) { gamepadHelper.setRightStick(x, y); }
            @Override public void onStickClick(boolean pressed) { gamepadHelper.setButton(HidGamepadHelper.BTN_R3, pressed); }
        });

        int trigW = (int)(W * 0.16);
        int trigH = (int)(H * 0.18);
        addPadButton(root, "6", trigW, trigH, Gravity.TOP | Gravity.START, 16, 14, 0, 0, "#3800E5FF", false, HidGamepadHelper.BTN_6_MIRA, PadEffectsView.EffectType.FIRE);
        addPadButton(root, "\u265E", trigW, trigH, Gravity.TOP | Gravity.START, 26 + trigW, 14, 0, 0, "#44FFD700", false, HidGamepadHelper.BTN_CAVALLO_L, PadEffectsView.EffectType.HORSE);
        addPadButton(root, "7", trigW, trigH, Gravity.TOP | Gravity.END, 0, 14, 16, 0, "#38FF2A85", false, HidGamepadHelper.BTN_7_SPARA, PadEffectsView.EffectType.FIRE);
        addPadButton(root, "\u265B", trigW, trigH, Gravity.TOP | Gravity.END, 0, 14, 26 + trigW, 0, "#44E040FB", false, HidGamepadHelper.BTN_REGINA_R, PadEffectsView.EffectType.QUEEN);

        int l3Size = (int)(H * 0.14);
        addPadButton(root, "L3", l3Size, l3Size, Gravity.CENTER_VERTICAL | Gravity.START, (int)(W * 0.03), (int)(H * 0.04), 0, 0, "#4400E5FF", true, HidGamepadHelper.BTN_L3, PadEffectsView.EffectType.RAINBOW);

        int sysW = (int)(W * 0.075);
        int sysH = (int)(H * 0.095);
        addPadButton(root, "\uD83D\uDDFA\uFE0F", sysW, sysH, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, 14, (int)(W * 0.05), 0, "#25FFFFFF", true, HidGamepadHelper.BTN_MAPPA, null);
        addPadButton(root, "\u2630", sysW, sysH, Gravity.TOP | Gravity.CENTER_HORIZONTAL, (int)(W * 0.05), 14, 0, 0, "#25FFFFFF", true, HidGamepadHelper.BTN_MENU, null);

        int dSize = (int)(H * 0.12);
        int dBaseX = (int)(W * 0.15);
        int dBaseY = (int)(H * 0.04);
        addPadButton(root, "\u25B2", dSize, dSize, Gravity.BOTTOM | Gravity.START, dBaseX + dSize, 0, 0, dBaseY + dSize * 2, "#28FFFFFF", true, HidGamepadHelper.BTN_DPAD_UP, null);
        addPadButton(root, "\u25BC", dSize, dSize, Gravity.BOTTOM | Gravity.START, dBaseX + dSize, 0, 0, dBaseY, "#28FFFFFF", true, HidGamepadHelper.BTN_DPAD_DOWN, null);
        addPadButton(root, "\u25C0", dSize, dSize, Gravity.BOTTOM | Gravity.START, dBaseX, 0, 0, dBaseY + dSize, "#28FFFFFF", true, HidGamepadHelper.BTN_DPAD_LEFT, null);
        addPadButton(root, "\u25B6", dSize, dSize, Gravity.BOTTOM | Gravity.START, dBaseX + dSize * 2, 0, 0, dBaseY + dSize, "#28FFFFFF", true, HidGamepadHelper.BTN_DPAD_RIGHT, null);

        int bSize = (int)(H * 0.13);
        addPadButton(root, "G", bSize, bSize, Gravity.BOTTOM | Gravity.END, 0, 0, (int)(W * 0.075), (int)(H * 0.44), "#55FFD600", true, HidGamepadHelper.BTN_G_PICCONE, PadEffectsView.EffectType.RAINBOW);
        addPadButton(root, "A", bSize, bSize, Gravity.BOTTOM | Gravity.END, 0, 0, (int)(W * 0.015), (int)(H * 0.28), "#55FF3D00", true, HidGamepadHelper.BTN_A_ABBASSA, PadEffectsView.EffectType.RAINBOW);
        addPadButton(root, "Y", bSize, bSize, Gravity.BOTTOM | Gravity.END, 0, 0, (int)(W * 0.075), (int)(H * 0.12), "#5500E676", true, HidGamepadHelper.BTN_Y_SALTA, PadEffectsView.EffectType.RAINBOW);
        addPadButton(root, "\uD83D\uDD95\uD83C\uDFFB", bSize, bSize, Gravity.BOTTOM | Gravity.END, 0, 0, (int)(W * 0.135), (int)(H * 0.28), "#55AA00FF", true, HidGamepadHelper.BTN_DITO_RIC, PadEffectsView.EffectType.RAINBOW);

        effectsView = new PadEffectsView(this);
        effectsView.setClickable(false);
        root.addView(effectsView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        setContentView(root);
    }



    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event.getRepeatCount() == 0) {
                isAimLocked = !isAimLocked;
                gamepadHelper.setButton(HidGamepadHelper.BTN_6_MIRA, isAimLocked);
                pulseHaptic(isAimLocked ? 20 : 10, isAimLocked ? 140 : 70);
            }
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            if (event.getRepeatCount() == 0) {
                gamepadHelper.setButton(HidGamepadHelper.BTN_7_SPARA, true);
                pulseHaptic(15, 130);
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            gamepadHelper.setButton(HidGamepadHelper.BTN_7_SPARA, false);
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_GYROSCOPE) return;

        float rotationRate = event.values[0];
        long now = System.currentTimeMillis();

        if (now - lastWeaponFlickTime > FLICK_COOLDOWN_MS) {
            if (rotationRate > FLICK_THRESHOLD) {
                lastWeaponFlickTime = now;
                triggerWeaponSwitch(HidGamepadHelper.BTN_REGINA_R, PadEffectsView.EffectType.QUEEN);
            } else if (rotationRate < -FLICK_THRESHOLD) {
                lastWeaponFlickTime = now;
                triggerWeaponSwitch(HidGamepadHelper.BTN_CAVALLO_L, PadEffectsView.EffectType.HORSE);
            }
        }
    }

    private void triggerWeaponSwitch(int buttonMask, PadEffectsView.EffectType effect) {
        gamepadHelper.setButton(buttonMask, true);
        pulseHaptic(20, 150);
        if (effectsView != null) {
            effectsView.triggerEffect(screenW / 2f, screenH * 0.15f, effect);
        }
        mainHandler.postDelayed(() -> gamepadHelper.setButton(buttonMask, false), 90);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void pulseHaptic(int ms, int amp) {
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, amp));
            } else {
                vibrator.vibrate(ms);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sensorManager != null && gyroscopeSensor != null) {
            sensorManager.registerListener(this, gyroscopeSensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @SuppressLint("MissingPermission")
    private void showDevicePickerDialog() {
        List<BluetoothDevice> devices = gamepadHelper.getBondedDevices();
        if (devices.isEmpty()) {
            Toast.makeText(this, "Nessun dispositivo associato! Abbina prima il tablet nelle Impostazioni Bluetooth.", Toast.LENGTH_LONG).show();
            try {
                Intent discoverableIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
                discoverableIntent.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120);
                startActivity(discoverableIntent);
            } catch (Exception ignored) {}
            return;
        }

        String[] names = new String[devices.size()];
        for (int i = 0; i < devices.size(); i++) {
            String name = devices.get(i).getName();
            names[i] = (name != null ? name : "Dispositivo") + " (" + devices.get(i).getAddress() + ")";
        }

        new AlertDialog.Builder(this)
            .setTitle("Scegli il Tablet da controllare")
            .setItems(names, (dialog, which) -> {
                BluetoothDevice selected = devices.get(which);
                statusText.setText("Connessione a " + selected.getName() + "...");
                gamepadHelper.connectToDevice(selected);
            })
            .setNegativeButton("Rendi telefono visibile", (dialog, which) -> {
                try {
                    Intent discoverableIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
                    discoverableIntent.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120);
                    startActivity(discoverableIntent);
                } catch (Exception ignored) {}
            })
            .show();
    }

    @SuppressLint("ClickableViewAccessibility")
    private void addPadButton(FrameLayout parent, String label, int w, int h, int gravity,
                              int left, int top, int right, int bottom, String bgColor,
                              boolean isRound, int hidMask, PadEffectsView.EffectType effect) {
        TextView btn = new TextView(this);
        btn.setText(label);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(22f);
        btn.setGravity(Gravity.CENTER);

        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.parseColor(bgColor));
        shape.setCornerRadius(isRound ? w / 2f : 28f);
        shape.setStroke(2, Color.parseColor("#44FFFFFF"));
        btn.setBackground(shape);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(w, h, gravity);
        params.setMargins(left, top, right, bottom);
        parent.addView(btn, params);

        btn.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    v.setAlpha(0.55f);
                    gamepadHelper.setButton(hidMask, true);
                    if (effect != null && effectsView != null) {
                        int[] loc = new int[2];
                        v.getLocationOnScreen(loc);
                        effectsView.triggerEffect(loc[0] + v.getWidth() / 2f, loc[1] + v.getHeight() / 2f, effect);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.setAlpha(1.0f);
                    gamepadHelper.setButton(hidMask, false);
                    return true;
            }
            return false;
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (gamepadHelper != null) gamepadHelper.cleanup();
    }
}

