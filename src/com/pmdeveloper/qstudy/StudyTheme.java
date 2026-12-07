package com.pmdeveloper.qstudy;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

/**
 * True Liquid Glass (iPhone 18 / Samsung S26) Pastel Aurora Design Tokens for QStudy (KAIZEN-019).
 */
public final class StudyTheme {
    // Light: Pastel Aurora + Frosted Pearl Glass
    public static final int LIGHT_BG = Color.parseColor("#EEF2FF");
    public static final int LIGHT_CARD = Color.parseColor("#B8FFFFFF");
    public static final int LIGHT_BORDER = Color.parseColor("#E8FFFFFF");
    public static final int LIGHT_MUTED_PILL = Color.parseColor("#88FFFFFF");
    public static final int LIGHT_TEXT = Color.parseColor("#0F172A");
    public static final int LIGHT_MUTED = Color.parseColor("#475569");
    public static final int LIGHT_COBALT = Color.parseColor("#2563EB");
    public static final int LIGHT_SAGE = Color.parseColor("#0D9488");
    public static final int LIGHT_AMBER_BG = Color.parseColor("#A8FEF3C7");
    public static final int LIGHT_AMBER_BD = Color.parseColor("#E6FFFFFF");
    public static final int LIGHT_AMBER_TXT = Color.parseColor("#B45309");

    // Dark: Cosmic Indigo Aurora + Frosted Dark Glass
    public static final int DARK_BG = Color.parseColor("#070B16");
    public static final int DARK_CARD = Color.parseColor("#2AFFFFFF");
    public static final int DARK_BORDER = Color.parseColor("#48FFFFFF");
    public static final int DARK_MUTED_PILL = Color.parseColor("#1EFFFFFF");
    public static final int DARK_TEXT = Color.parseColor("#F8FAFC");
    public static final int DARK_MUTED = Color.parseColor("#CBD5E1");
    public static final int DARK_COBALT = Color.parseColor("#60A5FA");
    public static final int DARK_SAGE = Color.parseColor("#2DD4BF");
    public static final int DARK_AMBER_BG = Color.parseColor("#44F59E0B");
    public static final int DARK_AMBER_BD = Color.parseColor("#66FBBF24");
    public static final int DARK_AMBER_TXT = Color.parseColor("#FDE68A");

    public static final int INK_NAVY = Color.parseColor("#1E3A8A");

    private StudyTheme() {}

    public static int dp(Context ctx, int value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }

    public static int bg(boolean light) { return light ? LIGHT_BG : DARK_BG; }
    public static int card(boolean light) { return light ? LIGHT_CARD : DARK_CARD; }
    public static int border(boolean light) { return light ? LIGHT_BORDER : DARK_BORDER; }
    public static int mutedPillColor(boolean light) { return light ? LIGHT_MUTED_PILL : DARK_MUTED_PILL; }
    public static int textPrimary(boolean light) { return light ? LIGHT_TEXT : DARK_TEXT; }
    public static int textMuted(boolean light) { return light ? LIGHT_MUTED : DARK_MUTED; }
    public static int primary(boolean light) { return light ? LIGHT_COBALT : DARK_COBALT; }
    public static int sage(boolean light) { return light ? LIGHT_SAGE : DARK_SAGE; }
    public static int amberTxt(boolean light) { return light ? LIGHT_AMBER_TXT : DARK_AMBER_TXT; }

    public static int subjectColor(String subject) {
        if ("Science".equals(subject)) return Color.parseColor("#0D9488");
        if ("Math".equals(subject)) return Color.parseColor("#2563EB");
        if ("History".equals(subject)) return Color.parseColor("#EA580C");
        if ("Language".equals(subject)) return Color.parseColor("#9333EA");
        if ("Exam".equals(subject)) return Color.parseColor("#E11D48");
        return Color.parseColor("#4F46E5");
    }

    /** Smooth Figma borderless layered frosted surface (no hard stroke border). */
    private static Drawable smoothLayered(Context ctx, int radiusDp, GradientDrawable.Orientation orient, int[] fills, int topSheen) {
        int r = dp(ctx, radiusDp);
        GradientDrawable body = new GradientDrawable(orient, fills);
        body.setCornerRadius(r);
        GradientDrawable sheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{ topSheen, Color.TRANSPARENT, Color.TRANSPARENT });
        sheen.setCornerRadius(r);
        return new LayerDrawable(new Drawable[]{ body, sheen });
    }

    /** Frosted translucent 3D Liquid Glass card (borderless). */
    public static Drawable surface(Context ctx, int radiusDp, boolean light, boolean bordered) {
        int[] fills = light
                ? new int[]{ Color.parseColor("#ECFFFFFF"), Color.parseColor("#CCF3F2FF"), Color.parseColor("#BBE6EAFF") }
                : new int[]{ Color.parseColor("#38FFFFFF"), Color.parseColor("#24FFFFFF"), Color.parseColor("#18FFFFFF") };
        return smoothLayered(ctx, Math.max(radiusDp, 16), GradientDrawable.Orientation.TOP_BOTTOM,
                fills, light ? Color.parseColor("#6EFFFFFF") : Color.parseColor("#28FFFFFF"));
    }

    /** High-opacity frosted modal surface so background screen text NEVER bleeds through Dialogs (KAIZEN-019). */
    public static Drawable modalSurface(Context ctx, int radiusDp, boolean light) {
        int[] fills = light
                ? new int[]{ Color.parseColor("#FAFFFFFF"), Color.parseColor("#F5F4F2FF"), Color.parseColor("#F2ECEBFF") }
                : new int[]{ Color.parseColor("#F811182D"), Color.parseColor("#F6172038"), Color.parseColor("#F4131B30") };
        return smoothLayered(ctx, Math.max(radiusDp, 24), GradientDrawable.Orientation.TOP_BOTTOM,
                fills, light ? Color.parseColor("#58FFFFFF") : Color.parseColor("#22FFFFFF"));
    }

    /** Clean high-contrast input surface inside modal dialogs (borderless). */
    public static GradientDrawable modalInput(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{ Color.parseColor("#EEF1FA"), Color.parseColor("#F7F9FF") }
                        : new int[]{ Color.parseColor("#EE1E293B"), Color.parseColor("#EE26334A") });
        gd.setCornerRadius(dp(ctx, radiusDp));
        return gd;
    }

    /** Multi-stop luminous 3D Liquid Glass pill for FABs, active Calendar day & primary CTAs. */
    public static Drawable luminousPill(Context ctx, int radiusDp) {
        int[] fills = new int[]{ Color.parseColor("#818CF8"), Color.parseColor("#4F46E5"), Color.parseColor("#2563EB") };
        return smoothLayered(ctx, Math.max(radiusDp, 22), GradientDrawable.Orientation.TL_BR,
                fills, Color.parseColor("#48FFFFFF"));
    }

    public static Drawable cobaltHero(Context ctx, int radiusDp) {
        int[] fills = new int[]{ Color.parseColor("#4338CA"), Color.parseColor("#2563EB"), Color.parseColor("#0EA5E9") };
        return smoothLayered(ctx, Math.max(radiusDp, 16), GradientDrawable.Orientation.TL_BR,
                fills, Color.parseColor("#38FFFFFF"));
    }

    public static GradientDrawable amberBento(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                light
                        ? new int[]{ Color.parseColor("#E6FEF3C7"), Color.parseColor("#D8FDE68A") }
                        : new int[]{ Color.parseColor("#58F59E0B"), Color.parseColor("#36D97706") });
        gd.setCornerRadius(dp(ctx, radiusDp));
        return gd;
    }

    public static Drawable solidPill(Context ctx, int radiusDp, int fillColor) {
        int[] fills = new int[]{ fillColor, fillColor, Color.argb(245,
                Math.max(0, Color.red(fillColor) - 22),
                Math.max(0, Color.green(fillColor) - 22),
                Math.max(0, Color.blue(fillColor) - 16)) };
        return smoothLayered(ctx, Math.max(radiusDp, 22), GradientDrawable.Orientation.TOP_BOTTOM,
                fills, Color.parseColor("#38FFFFFF"));
    }

    public static Drawable mutedPill(Context ctx, int radiusDp, boolean light) {
        int[] fills = light
                ? new int[]{ Color.parseColor("#F2FFFFFF"), Color.parseColor("#DCEEF2FF"), Color.parseColor("#CCE5E9FE") }
                : new int[]{ Color.parseColor("#32FFFFFF"), Color.parseColor("#22FFFFFF"), Color.parseColor("#18FFFFFF") };
        return smoothLayered(ctx, Math.max(radiusDp, 22), GradientDrawable.Orientation.TOP_BOTTOM,
                fills, light ? Color.parseColor("#64FFFFFF") : Color.parseColor("#22FFFFFF"));
    }

    public static void applyButtonDepth(View v, boolean primary, boolean light) {
        v.setElevation(dp(v.getContext(), primary ? 11 : 8));
        if (Build.VERSION.SDK_INT >= 28) {
            int sc = primary
                    ? Color.parseColor("#664F46E5")
                    : (light ? Color.parseColor("#4294A3B8") : Color.parseColor("#66000010"));
            v.setOutlineAmbientShadowColor(sc);
            v.setOutlineSpotShadowColor(sc);
        }
    }

    public static void attachPressScale(View v) {
        v.setOnTouchListener((view, ev) -> {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.975f).scaleY(0.975f).setDuration(100).start();
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
            }
            return false;
        });
    }

    public static GradientDrawable tintBadge(Context ctx, int radiusDp, boolean light, int baseColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        int alpha = light ? 34 : 58;
        gd.setColor(Color.argb(alpha, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor)));
        return gd;
    }

    public static GradientDrawable stripeDrawable(Context ctx, int color) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, 4));
        gd.setColor(color);
        return gd;
    }

    public static Drawable floatingDockBg(Context ctx, boolean light) {
        int[] fills = light
                ? new int[]{ Color.parseColor("#EDFFFFFF"), Color.parseColor("#DCEEF2FF"), Color.parseColor("#CCE5E9FE") }
                : new int[]{ Color.parseColor("#EC1E293B"), Color.parseColor("#E8172038"), Color.parseColor("#E5111827") };
        return smoothLayered(ctx, 30, GradientDrawable.Orientation.TOP_BOTTOM,
                fills, light ? Color.parseColor("#60FFFFFF") : Color.parseColor("#24FFFFFF"));
    }

    public static ImageView vectorIcon(Context ctx, int resId, int sizeDp, int tintColor) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(resId);
        iv.setColorFilter(tintColor, PorterDuff.Mode.SRC_IN);
        int px = dp(ctx, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return iv;
    }
}
