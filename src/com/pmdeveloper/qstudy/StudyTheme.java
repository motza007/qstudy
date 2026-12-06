package com.pmdeveloper.qstudy;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;
import android.widget.LinearLayout;

/**
 * Nordic Paper & Cobalt Ink design tokens for QStudy (KAIZEN-009).
 */
public final class StudyTheme {
    // Light: Warm Paper Desk
    public static final int LIGHT_BG = Color.parseColor("#F7F6F2");
    public static final int LIGHT_CARD = Color.parseColor("#FFFFFF");
    public static final int LIGHT_BORDER = Color.parseColor("#E5E2D9");
    public static final int LIGHT_MUTED_PILL = Color.parseColor("#EEEDE7");
    public static final int LIGHT_TEXT = Color.parseColor("#18181B");
    public static final int LIGHT_MUTED = Color.parseColor("#6B7280");
    public static final int LIGHT_COBALT = Color.parseColor("#1E40AF");
    public static final int LIGHT_SAGE = Color.parseColor("#0F766E");
    public static final int LIGHT_AMBER_BG = Color.parseColor("#FEF3C7");
    public static final int LIGHT_AMBER_BD = Color.parseColor("#FDE68A");
    public static final int LIGHT_AMBER_TXT = Color.parseColor("#B45309");

    // Dark: Night Study Slate
    public static final int DARK_BG = Color.parseColor("#0D1117");
    public static final int DARK_CARD = Color.parseColor("#161B22");
    public static final int DARK_BORDER = Color.parseColor("#262D38");
    public static final int DARK_MUTED_PILL = Color.parseColor("#21262D");
    public static final int DARK_TEXT = Color.parseColor("#F8FAFC");
    public static final int DARK_MUTED = Color.parseColor("#94A3B8");
    public static final int DARK_COBALT = Color.parseColor("#60A5FA");
    public static final int DARK_SAGE = Color.parseColor("#2DD4BF");
    public static final int DARK_AMBER_BG = Color.parseColor("#292014");
    public static final int DARK_AMBER_BD = Color.parseColor("#574018");
    public static final int DARK_AMBER_TXT = Color.parseColor("#FBBF24");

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
        if ("Science".equals(subject)) return Color.parseColor("#0F766E");
        if ("Math".equals(subject)) return Color.parseColor("#1D4ED8");
        if ("History".equals(subject)) return Color.parseColor("#B45309");
        if ("Language".equals(subject)) return Color.parseColor("#7C3AED");
        if ("Exam".equals(subject)) return Color.parseColor("#BE123C");
        return Color.parseColor("#1E40AF");
    }

    public static GradientDrawable surface(Context ctx, int radiusDp, boolean light, boolean bordered) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(card(light));
        if (bordered) gd.setStroke(dp(ctx, 1), border(light));
        return gd;
    }

    public static GradientDrawable cobaltHero(Context ctx, int radiusDp) {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{ Color.parseColor("#1E3A8A"), Color.parseColor("#1D4ED8") });
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(dp(ctx, 1), Color.parseColor("#3B82F6"));
        return gd;
    }

    public static GradientDrawable amberBento(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(light ? LIGHT_AMBER_BG : DARK_AMBER_BG);
        gd.setStroke(dp(ctx, 1), light ? LIGHT_AMBER_BD : DARK_AMBER_BD);
        return gd;
    }

    public static GradientDrawable solidPill(Context ctx, int radiusDp, int fillColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(fillColor);
        return gd;
    }

    public static GradientDrawable mutedPill(Context ctx, int radiusDp, boolean light) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(mutedPillColor(light));
        return gd;
    }

    public static GradientDrawable tintBadge(Context ctx, int radiusDp, boolean light, int baseColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, radiusDp));
        int alpha = light ? 28 : 48;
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
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(ctx, 28));
        gd.setColor(light ? Color.parseColor("#FFFFFF") : Color.parseColor("#161B22"));
        gd.setStroke(dp(ctx, 1), border(light));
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
