package com.pmdeveloper.qstudy;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.view.View;
import android.graphics.Typeface;

import java.util.Locale;

/**
 * Custom Canvas Liquid Glass & Pastel Aurora visuals for QStudy (KAIZEN-018 / KAIZEN-019):
 * 1. AuroraBackdropView: 4-orb RadialGradient Pastel Mesh background.
 * 2. MasteryRingView: SweepGradient progress ring with soft glow halo.
 * 3. PomodoroDialView: SweepGradient countdown dial with soft glow halo.
 */
public final class StudyCanvasViews {
    private StudyCanvasViews() {}

    public static class AuroraBackdropView extends View {
        private final boolean lightMode;
        private final Paint orbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int lastW = -1;
        private int lastH = -1;
        private Shader[] orbShaders;
        private float[] orbCx, orbCy, orbR;

        public AuroraBackdropView(Context ctx, boolean light) {
            super(ctx);
            this.lightMode = light;
        }

        private void prepareOrbs(int w, int h) {
            if (w <= 0 || h <= 0) return;
            lastW = w;
            lastH = h;
            if (lightMode) {
                orbCx = new float[]{ w * 0.16f, w * 0.88f, w * 0.18f, w * 0.84f };
                orbCy = new float[]{ h * 0.12f, h * 0.30f, h * 0.66f, h * 0.86f };
                orbR  = new float[]{ w * 0.82f, w * 0.78f, w * 0.75f, w * 0.82f };
                int[] cols = {
                        Color.argb(145, 56, 189, 248),  // Sky Cyan
                        Color.argb(135, 192, 132, 252), // Pastel Lavender
                        Color.argb(125, 253, 164, 175), // Rose Peach
                        Color.argb(130, 94, 234, 212)   // Aqua Mint
                };
                orbShaders = new Shader[4];
                for (int i = 0; i < 4; i++) {
                    orbShaders[i] = new RadialGradient(orbCx[i], orbCy[i], orbR[i],
                            new int[]{ cols[i], Color.argb(0, Color.red(cols[i]), Color.green(cols[i]), Color.blue(cols[i])) },
                            new float[]{ 0f, 1f }, Shader.TileMode.CLAMP);
                }
            } else {
                orbCx = new float[]{ w * 0.14f, w * 0.86f, w * 0.22f, w * 0.84f };
                orbCy = new float[]{ h * 0.14f, h * 0.32f, h * 0.68f, h * 0.86f };
                orbR  = new float[]{ w * 0.84f, w * 0.80f, w * 0.78f, w * 0.82f };
                int[] cols = {
                        Color.argb(120, 59, 130, 246),  // Electric Cobalt
                        Color.argb(105, 168, 85, 247),  // Neon Violet
                        Color.argb(90, 45, 212, 191),   // Aqua Teal
                        Color.argb(80, 244, 63, 94)     // Soft Rose Glow
                };
                orbShaders = new Shader[4];
                for (int i = 0; i < 4; i++) {
                    orbShaders[i] = new RadialGradient(orbCx[i], orbCy[i], orbR[i],
                            new int[]{ cols[i], Color.argb(0, Color.red(cols[i]), Color.green(cols[i]), Color.blue(cols[i])) },
                            new float[]{ 0f, 1f }, Shader.TileMode.CLAMP);
                }
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            canvas.drawColor(lightMode ? Color.parseColor("#F1F5FE") : Color.parseColor("#070B16"));
            if (w != lastW || h != lastH || orbShaders == null) {
                prepareOrbs(w, h);
            }
            if (orbShaders != null) {
                for (int i = 0; i < 4; i++) {
                    orbPaint.setShader(orbShaders[i]);
                    canvas.drawCircle(orbCx[i], orbCy[i], orbR[i], orbPaint);
                }
                orbPaint.setShader(null);
            }
        }
    }

    public static class MasteryRingView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pctPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();

        private float ratio = 0f;
        private String subLabel = "Mastery";
        private int accentCol = Color.parseColor("#2563EB");

        public MasteryRingView(Context ctx) {
            super(ctx);
            float d = ctx.getResources().getDisplayMetrics().density;
            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(9f * d);
            trackPaint.setStrokeCap(Paint.Cap.ROUND);

            glowPaint.setStyle(Paint.Style.STROKE);
            glowPaint.setStrokeWidth(15f * d);
            glowPaint.setStrokeCap(Paint.Cap.ROUND);

            arcPaint.setStyle(Paint.Style.STROKE);
            arcPaint.setStrokeWidth(9f * d);
            arcPaint.setStrokeCap(Paint.Cap.ROUND);

            pctPaint.setTextAlign(Paint.Align.CENTER);
            pctPaint.setTypeface(Typeface.DEFAULT_BOLD);
            pctPaint.setTextSize(20f * d);

            subPaint.setTextAlign(Paint.Align.CENTER);
            subPaint.setTextSize(10.5f * d);
        }

        public void setProgress(float ratioVal, String label, int accentColor, int trackColor, int textColor) {
            this.ratio = Math.max(0f, Math.min(1f, ratioVal));
            this.subLabel = label != null ? label : "Mastery";
            this.accentCol = accentColor;
            trackPaint.setColor(trackColor);
            glowPaint.setColor(Color.argb(56, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
            arcPaint.setColor(accentColor);
            pctPaint.setColor(textColor);
            subPaint.setColor(textColor);
            subPaint.setAlpha(190);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float d = getResources().getDisplayMetrics().density;
            float pad = 10f * d;
            float size = Math.min(getWidth(), getHeight());
            float left = (getWidth() - size) / 2f + pad;
            float top = (getHeight() - size) / 2f + pad;
            oval.set(left, top, left + size - 2f * pad, top + size - 2f * pad);

            canvas.drawArc(oval, 0f, 360f, false, trackPaint);
            float sweep = Math.max(this.ratio > 0f ? 10f : 0f, 360f * this.ratio);
            if (sweep > 0f) {
                float cx = oval.centerX(), cy = oval.centerY();
                arcPaint.setShader(new SweepGradient(cx, cy,
                        new int[]{ Color.parseColor("#4F46E5"), accentCol, Color.parseColor("#06B6D4"), Color.parseColor("#4F46E5") },
                        null));
                canvas.drawArc(oval, -90f, sweep, false, glowPaint);
                canvas.drawArc(oval, -90f, sweep, false, arcPaint);
                arcPaint.setShader(null);
            }

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            int pct = Math.round(this.ratio * 100f);
            canvas.drawText(pct + "%", cx, cy + 3f * d, pctPaint);
            canvas.drawText(subLabel, cx, cy + 18f * d, subPaint);
        }
    }

    public static class PomodoroDialView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint clockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint modePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();

        private int remainingSec = 25 * 60;
        private int totalSec = 25 * 60;
        private String modeLabel = "FOCUS";
        private int accentCol = Color.parseColor("#2563EB");

        public PomodoroDialView(Context ctx) {
            super(ctx);
            float d = ctx.getResources().getDisplayMetrics().density;
            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(12f * d);

            glowPaint.setStyle(Paint.Style.STROKE);
            glowPaint.setStrokeWidth(20f * d);
            glowPaint.setStrokeCap(Paint.Cap.ROUND);

            arcPaint.setStyle(Paint.Style.STROKE);
            arcPaint.setStrokeWidth(12f * d);
            arcPaint.setStrokeCap(Paint.Cap.ROUND);

            clockPaint.setTextAlign(Paint.Align.CENTER);
            clockPaint.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
            clockPaint.setTextSize(42f * d);

            modePaint.setTextAlign(Paint.Align.CENTER);
            modePaint.setTypeface(Typeface.DEFAULT_BOLD);
            modePaint.setTextSize(11.5f * d);
            modePaint.setLetterSpacing(0.10f);
        }

        public void setState(int remaining, int total, String label, int accentColor, int trackColor, int textColor) {
            this.remainingSec = Math.max(0, remaining);
            this.totalSec = Math.max(1, total);
            this.modeLabel = label != null ? label : "FOCUS";
            this.accentCol = accentColor;
            trackPaint.setColor(trackColor);
            glowPaint.setColor(Color.argb(56, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)));
            arcPaint.setColor(accentColor);
            clockPaint.setColor(textColor);
            modePaint.setColor(accentColor);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float d = getResources().getDisplayMetrics().density;
            float pad = 14f * d;
            float size = Math.min(getWidth(), getHeight());
            float left = (getWidth() - size) / 2f + pad;
            float top = (getHeight() - size) / 2f + pad;
            oval.set(left, top, left + size - 2f * pad, top + size - 2f * pad);

            canvas.drawArc(oval, 0f, 360f, false, trackPaint);
            float frac = Math.max(0f, Math.min(1f, (float) remainingSec / (float) totalSec));
            float sweep = 360f * frac;
            if (sweep > 0f) {
                arcPaint.setShader(new SweepGradient(oval.centerX(), oval.centerY(),
                        new int[]{ Color.parseColor("#4F46E5"), accentCol, Color.parseColor("#06B6D4"), Color.parseColor("#4F46E5") },
                        null));
                canvas.drawArc(oval, -90f, sweep, false, glowPaint);
                canvas.drawArc(oval, -90f, sweep, false, arcPaint);
                arcPaint.setShader(null);
            }

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            canvas.drawText(modeLabel, cx, cy - 26f * d, modePaint);
            String clock = String.format(Locale.US, "%02d:%02d", remainingSec / 60, remainingSec % 60);
            canvas.drawText(clock, cx, cy + 16f * d, clockPaint);
        }
    }
}
