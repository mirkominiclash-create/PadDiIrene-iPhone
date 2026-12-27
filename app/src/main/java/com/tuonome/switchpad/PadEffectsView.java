package com.tuonome.switchpad;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class PadEffectsView extends View {

    public enum EffectType {
        FIRE,
        HORSE,
        QUEEN,
        RAINBOW
    }

    private static class Particle {
        float x, y, vx, vy, size, alpha;
        int color;
        String emoji;
    }

    private final List<Particle> particles = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();

    private static final int[] RAINBOW_COLORS = {
        Color.parseColor("#FF0018"),
        Color.parseColor("#FFA52C"),
        Color.parseColor("#FFFF41"),
        Color.parseColor("#008018"),
        Color.parseColor("#0000F9"),
        Color.parseColor("#86007D")
    };

    public PadEffectsView(Context context) {
        super(context);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    public void triggerEffect(float x, float y, EffectType type) {
        switch (type) {
            case FIRE:
                spawnFire(x, y);
                break;
            case HORSE:
                spawnHorse(x, y);
                break;
            case QUEEN:
                spawnQueen(x, y);
                break;
            case RAINBOW:
                spawnRainbow(x, y);
                break;
        }
        invalidate();
    }

    private void spawnFire(float x, float y) {
        int[] fireColors = {Color.RED, Color.rgb(255, 100, 0), Color.YELLOW};
        for (int i = 0; i < 18; i++) {
            Particle p = new Particle();
            p.x = x + (random.nextFloat() - 0.5f) * 90f;
            p.y = y + (random.nextFloat() - 0.5f) * 40f;
            p.vx = (random.nextFloat() - 0.5f) * 4f;
            p.vy = -4f - random.nextFloat() * 7f;
            p.size = 14f + random.nextFloat() * 16f;
            p.alpha = 255f;
            p.color = fireColors[random.nextInt(fireColors.length)];
            p.emoji = (i % 5 == 0) ? "🔥" : null;
            particles.add(p);
        }
    }

    private void spawnHorse(float x, float y) {
        Particle horse = new Particle();
        horse.x = x;
        horse.y = y;
        horse.vx = 5f;
        horse.vy = -6f;
        horse.size = 55f;
        horse.alpha = 255f;
        horse.emoji = "🐎";
        particles.add(horse);

        for (int i = 0; i < 12; i++) {
            Particle p = new Particle();
            p.x = x;
            p.y = y;
            p.vx = (random.nextFloat() - 0.8f) * 8f;
            p.vy = (random.nextFloat() - 0.5f) * 6f;
            p.size = 10f + random.nextFloat() * 10f;
            p.alpha = 255f;
            p.color = Color.parseColor("#FFD700");
            particles.add(p);
        }
    }

    private void spawnQueen(float x, float y) {
        for (int i = 0; i < 16; i++) {
            Particle p = new Particle();
            double angle = (2 * Math.PI / 16) * i;
            float speed = 4f + random.nextFloat() * 5f;
            p.x = x;
            p.y = y;
            p.vx = (float) Math.cos(angle) * speed;
            p.vy = (float) Math.sin(angle) * speed;
            p.size = (i % 3 == 0) ? 42f : 14f;
            p.alpha = 255f;
            p.color = (i % 2 == 0) ? Color.parseColor("#FFD700") : Color.parseColor("#E040FB");
            p.emoji = (i % 3 == 0) ? "👑" : "✨";
            particles.add(p);
        }
    }

    private void spawnRainbow(float x, float y) {
        for (int i = 0; i < 24; i++) {
            Particle p = new Particle();
            double angle = random.nextDouble() * 2 * Math.PI;
            float speed = 3f + random.nextFloat() * 8f;
            p.x = x;
            p.y = y;
            p.vx = (float) Math.cos(angle) * speed;
            p.vy = (float) Math.sin(angle) * speed;
            p.size = 14f + random.nextFloat() * 12f;
            p.alpha = 255f;
            p.color = RAINBOW_COLORS[i % RAINBOW_COLORS.length];
            p.emoji = (i == 0) ? "🏳️‍🌈" : null;
            particles.add(p);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (particles.isEmpty()) return;

        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            p.x += p.vx;
            p.y += p.vy;
            p.alpha -= 10f;

            if (p.alpha <= 0) {
                it.remove();
            } else {
                paint.setAlpha((int) p.alpha);
                if (p.emoji != null) {
                    paint.setTextSize(p.size);
                    canvas.drawText(p.emoji, p.x, p.y, paint);
                } else {
                    paint.setColor(p.color);
                    paint.setAlpha((int) p.alpha);
                    canvas.drawCircle(p.x, p.y, p.size / 2f, paint);
                }
            }
        }

        if (!particles.isEmpty()) {
            postInvalidateOnAnimation();
        }
    }
}
