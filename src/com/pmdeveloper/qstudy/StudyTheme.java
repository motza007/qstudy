package com.pmdeveloper.qstudy;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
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

    /** Frosted translucent Liquid Glass card with luminous specular rim border. */
    public static GradientDrawable surface(Context ctx, int radiusDp, boolean light, boolean bordered) {
        int[] fills = light
                ? new int[]{ Color.parseColor("#CEFFFFFF"), Color.parseColor("#94FFFFFF") }
                : new int[]{ Color.parseColor("#32FFFFFF"), Color.parseColor("#18FFFFFF") };
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR, fills);
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(Math.max(2, dp(ctx, 1)), border(light));
        return gd;
    }

    /** High-opacity frosted modal surface so background screen text NEVER bleeds through Dialogs (KAIZEN-019). */
    public static GradientDrawable modalSurface(Context ctx, int radiusDp, boolean light) {
        int[] fills = light
                ? new int[]{ Color.parseColor("#FAFFFFFF"), Color.parseColor("#F2F4F7FE") }
                : new int[]{ Color.parseColor("#F50F172A"), Color.parseColor("#F2172038") };
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR, fills);
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(Math.max(2, dp(ctx, 1)), light ? Color.parseColor("#D8E2F3") : Color.parseColor("#55FFFFFF"));
        return gd;
    }

    /** Clean high-contrast input surface inside modal dialogs. */
    public static GradientDrawable modalInput(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(light ? Color.parseColor("#F1F5F9") : Color.parseColor("#E61E293B"));
        gd.setStroke(Math.max(1, dp(ctx, 1)), light ? Color.parseColor("#CBD5E1") : Color.parseColor("#48FFFFFF"));
        return gd;
    }

    /** Multi-stop luminous Liquid Glass gradient pill for FABs, active Calendar day & primary CTAs. */
    public static GradientDrawable luminousPill(Context ctx, int radiusDp) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{ Color.parseColor("#4F46E5"), Color.parseColor("#2563EB"), Color.parseColor("#06B6D4") });
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(Math.max(1, dp(ctx, 1)), Color.parseColor("#66FFFFFF"));
        return gd;
    }

    public static GradientDrawable cobaltHero(Context ctx, int radiusDp) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{ Color.parseColor("#312E81"), Color.parseColor("#2563EB"), Color.parseColor("#0EA5E9") });
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(dp(ctx, 1), Color.parseColor("#88FFFFFF"));
        return gd;
    }

    public static GradientDrawable amberBento(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                light
                        ? new int[]{ Color.parseColor("#C8FEF3C7"), Color.parseColor("#A8FDE68A") }
                        : new int[]{ Color.parseColor("#4CF59E0B"), Color.parseColor("#2CD97706") });
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(Math.max(2, dp(ctx, 1)), light ? LIGHT_AMBER_BD : DARK_AMBER_BD);
        return gd;
    }

    public static GradientDrawable solidPill(Context ctx, int radiusDp, int fillColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(fillColor);
        gd.setStroke(Math.max(1, dp(ctx, 1)), Color.parseColor("#44FFFFFF"));
        return gd;
    }

    public static GradientDrawable mutedPill(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(mutedPillColor(light));
        gd.setStroke(Math.max(1, dp(ctx, 1)), light ? Color.parseColor("#CCFFFFFF") : Color.parseColor("#33FFFFFF"));
        return gd;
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

    public static GradientDrawable floatingDockBg(Context ctx, boolean light) {
        int[] fills = light
                ? new int[]{ Color.parseColor("#DCFFFFFF"), Color.parseColor("#AEFFFFFF") }
                : new int[]{ Color.parseColor("#481E293B"), Color.parseColor("#320F172A") };
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, fills);
        gd.setCornerRadius(dp(ctx, 28));
        gd.setStroke(Math.max(2, dp(ctx, 1)), light ? Color.parseColor("#F5FFFFFF") : Color.parseColor("#55FFFFFF"));
        return gd;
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
