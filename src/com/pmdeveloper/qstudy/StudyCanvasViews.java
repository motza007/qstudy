package com.pmdeveloper.qstudy;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import java.util.Locale;

/**
 * Custom Canvas circular visualizations for QStudy EdTech UI (KAIZEN-018):
 * 1. MasteryRingView: smooth rounded arc progress ring with bold percentage.
 * 2. PomodoroDialView: live circular countdown dial for 25:00 Focus / 05:00 Break sessions.
 */
public final class StudyCanvasViews {
    private StudyCanvasViews() {}

    public static class MasteryRingView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pctPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();

        private float ratio = 0f;
        private String subLabel = "Mastery";

        public MasteryRingView(Context ctx) {
            super(ctx);
            float d = ctx.getResources().getDisplayMetrics().density;
            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(9f * d);
            trackPaint.setStrokeCap(Paint.Cap.ROUND);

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
            trackPaint.setColor(trackColor);
            arcPaint.setColor(accentColor);
            pctPaint.setColor(textColor);
            subPaint.setColor(textColor);
            subPaint.setAlpha(185);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float d = getResources().getDisplayMetrics().density;
            float pad = 8f * d;
            float size = Math.min(getWidth(), getHeight());
            float left = (getWidth() - size) / 2f + pad;
            float top = (getHeight() - size) / 2f + pad;
            oval.set(left, top, left + size - 2f * pad, top + size - 2f * pad);

            canvas.drawArc(oval, 0f, 360f, false, trackPaint);
            float sweep = Math.max(this.ratio > 0f ? 8f : 0f, 360f * this.ratio);
            canvas.drawArc(oval, -90f, sweep, false, arcPaint);

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            int pct = Math.round(this.ratio * 100f);
            canvas.drawText(pct + "%", cx, cy + 3f * d, pctPaint);
            canvas.drawText(subLabel, cx, cy + 18f * d, subPaint);
        }
    }

    public static class PomodoroDialView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint clockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint modePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval = new RectF();

        private int remainingSec = 25 * 60;
        private int totalSec = 25 * 60;
        private String modeLabel = "FOCUS";

        public PomodoroDialView(Context ctx) {
            super(ctx);
            float d = ctx.getResources().getDisplayMetrics().density;
            trackPaint.setStyle(Paint.Style.STROKE);
            trackPaint.setStrokeWidth(12f * d);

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
            trackPaint.setColor(trackColor);
            arcPaint.setColor(accentColor);
            clockPaint.setColor(textColor);
            modePaint.setColor(accentColor);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float d = getResources().getDisplayMetrics().density;
            float pad = 12f * d;
            float size = Math.min(getWidth(), getHeight());
            float left = (getWidth() - size) / 2f + pad;
            float top = (getHeight() - size) / 2f + pad;
            oval.set(left, top, left + size - 2f * pad, top + size - 2f * pad);

            canvas.drawArc(oval, 0f, 360f, false, trackPaint);
            float frac = Math.max(0f, Math.min(1f, (float) remainingSec / (float) totalSec));
            canvas.drawArc(oval, -90f, 360f * frac, false, arcPaint);

            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            canvas.drawText(modeLabel, cx, cy - 26f * d, modePaint);
            String clock = String.format(Locale.US, "%02d:%02d", remainingSec / 60, remainingSec % 60);
            canvas.drawText(clock, cx, cy + 16f * d, clockPaint);
        }
    }
}
