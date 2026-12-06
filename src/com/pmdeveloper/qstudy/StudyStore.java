package com.pmdeveloper.qstudy;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.media.ExifInterface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Persists StudyDecks, Flashcard mastery progress, daily study streak, note images, and PNG summary cards.
 */
public final class StudyStore {
    private static final String PREFS = "qstudy_decks_prefs";
    private static final String KEY_LIST = "decks_json";
    private static final String KEY_STREAK_DAYS = "study_streak_days";
    private static final String KEY_LAST_STUDY_DATE = "last_study_date";

    private StudyStore() {}

    public static List<StudyModels.StudyDeck> list(Context ctx) {
        List<StudyModels.StudyDeck> out = new ArrayList<>();
        if (ctx == null) return out;
        String raw = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LIST, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(fromJson(o, String.valueOf(i)));
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static void saveAll(Context ctx, List<StudyModels.StudyDeck> items) {
        if (ctx == null) return;
        JSONArray arr = new JSONArray();
        for (StudyModels.StudyDeck d : items) arr.put(toJson(d));
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_LIST, arr.toString()).apply();
    }

    public static void upsert(Context ctx, StudyModels.StudyDeck deck) {
        List<StudyModels.StudyDeck> all = list(ctx);
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (deck.id != null && deck.id.equals(all.get(i).id)) {
                all.set(i, deck);
                found = true;
                break;
            }
        }
        if (!found) all.add(0, deck);
        saveAll(ctx, all);
    }

    public static void deleteById(Context ctx, String id) {
        List<StudyModels.StudyDeck> all = list(ctx);
        for (StudyModels.StudyDeck d : all) {
            if (id != null && id.equals(d.id)) deleteImageQuietly(d.imagePath);
        }
        all.removeIf(x -> id != null && id.equals(x.id));
        saveAll(ctx, all);
    }

    public static void clear(Context ctx) {
        for (StudyModels.StudyDeck d : list(ctx)) deleteImageQuietly(d.imagePath);
        saveAll(ctx, new ArrayList<>());
    }

    public static List<StudyModels.StudyDeck> filter(List<StudyModels.StudyDeck> all, String subject, String query) {
        List<StudyModels.StudyDeck> out = new ArrayList<>();
        String q = query != null ? query.trim().toLowerCase(Locale.US) : "";
        for (StudyModels.StudyDeck d : all) {
            if (subject != null && !"ALL".equals(subject) && !subject.equals(d.subject)) continue;
            if (!q.isEmpty()) {
                StringBuilder hay = new StringBuilder();
                hay.append(safe(d.title)).append(' ').append(safe(d.subject)).append(' ').append(safe(d.cleanNotes));
                for (StudyModels.Flashcard c : d.cards) {
                    hay.append(' ').append(safe(c.front)).append(' ').append(safe(c.back));
                }
                if (!hay.toString().toLowerCase(Locale.US).contains(q)) continue;
            }
            out.add(d);
        }
        return out;
    }

    public static int totalMasteredCards(List<StudyModels.StudyDeck> all) {
        int n = 0;
        for (StudyModels.StudyDeck d : all) n += d.masteredCount();
        return n;
    }

    public static int totalCards(List<StudyModels.StudyDeck> all) {
        int n = 0;
        for (StudyModels.StudyDeck d : all) n += d.cards.size();
        return n;
    }

    public static int totalUnmasteredCards(List<StudyModels.StudyDeck> all) {
        int n = 0;
        for (StudyModels.StudyDeck d : all) n += d.unmasteredCount();
        return n;
    }

    public static int getStreakDays(Context ctx) {
        if (ctx == null) return 0;
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return Math.max(0, sp.getInt(KEY_STREAK_DAYS, 0));
    }

    public static void recordStudyActivity(Context ctx) {
        if (ctx == null) return;
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        String last = sp.getString(KEY_LAST_STUDY_DATE, "");
        if (today.equals(last)) return;
        String yesterday = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(System.currentTimeMillis() - 86400000L));
        int streak = sp.getInt(KEY_STREAK_DAYS, 0);
        int next = yesterday.equals(last) ? streak + 1 : 1;
        sp.edit().putString(KEY_LAST_STUDY_DATE, today).putInt(KEY_STREAK_DAYS, next).apply();
    }

    public static String saveNoteImage(Context ctx, File srcFile, String deckId) {
        if (ctx == null || srcFile == null || !srcFile.exists()) return "";
        String safeId = (deckId != null && !deckId.trim().isEmpty())
                ? deckId.trim().replaceAll("[^A-Za-z0-9_-]", "")
                : String.valueOf(System.currentTimeMillis());
        File dir = new File(ctx.getApplicationContext().getFilesDir(), "notes");
        if (!dir.exists()) dir.mkdirs();
        File dst = new File(dir, "note_" + safeId + ".jpg");

        Bitmap bmp = null;
        try {
            BitmapFactory.Options b = new BitmapFactory.Options();
            b.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(srcFile.getAbsolutePath(), b);
            if (b.outWidth <= 0 || b.outHeight <= 0) return "";
            int sample = 1;
            int maxDim = Math.max(b.outWidth, b.outHeight);
            while (maxDim / sample > 1600) sample *= 2;
            BitmapFactory.Options dec = new BitmapFactory.Options();
            dec.inSampleSize = sample;
            bmp = BitmapFactory.decodeFile(srcFile.getAbsolutePath(), dec);
            if (bmp == null) return "";
            int rot = readExifRotation(srcFile.getAbsolutePath());
            if (rot != 0) {
                Matrix m = new Matrix();
                m.postRotate(rot);
                Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
                if (rotated != bmp) { bmp.recycle(); bmp = rotated; }
            }
            if (Math.max(bmp.getWidth(), bmp.getHeight()) > 1600) {
                float sc = 1600f / Math.max(bmp.getWidth(), bmp.getHeight());
                Bitmap scaled = Bitmap.createScaledBitmap(bmp,
                        Math.max(1, Math.round(bmp.getWidth() * sc)),
                        Math.max(1, Math.round(bmp.getHeight() * sc)), true);
                if (scaled != bmp) { bmp.recycle(); bmp = scaled; }
            }
            try (FileOutputStream fos = new FileOutputStream(dst)) {
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, fos);
                fos.flush();
            }
            return dst.getAbsolutePath();
        } catch (Throwable ignored) {
            return "";
        } finally {
            if (bmp != null && !bmp.isRecycled()) bmp.recycle();
        }
    }

    /**
     * Renders a crisp 1080x1350 Nordic Paper cheat-sheet PNG card for LINE/WhatsApp sharing.
     */
    public static Bitmap renderStudySummaryPng(StudyModels.StudyDeck d) {
        final int W = 1080;
        final int H = 1350;
        Bitmap out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);

        Paint bg = new Paint();
        bg.setColor(Color.parseColor("#F7F6F2"));
        cv.drawRect(0, 0, W, H, bg);

        Paint cardBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardBg.setColor(Color.WHITE);
        cv.drawRoundRect(new RectF(44, 44, W - 44, H - 44), 36f, 36f, cardBg);

        Paint cardBd = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardBd.setStyle(Paint.Style.STROKE);
        cardBd.setStrokeWidth(3f);
        cardBd.setColor(Color.parseColor("#E5E2D9"));
        cv.drawRoundRect(new RectF(44, 44, W - 44, H - 44), 36f, 36f, cardBd);

        // Cobalt top ribbon
        Paint ribbon = new Paint(Paint.ANTI_ALIAS_FLAG);
        ribbon.setColor(Color.parseColor("#1E40AF"));
        cv.drawRoundRect(new RectF(88, 92, W - 88, 290), 28f, 28f, ribbon);

        TextPaint kicker = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        kicker.setColor(Color.parseColor("#BFDBFE"));
        kicker.setTypeface(Typeface.DEFAULT_BOLD);
        kicker.setTextSize(26f);
        String subj = (d != null && d.subject != null) ? d.subject.toUpperCase(Locale.US) : "STUDY NOTE";
        cv.drawText("QSTUDY  ·  " + subj, 128f, 152f, kicker);

        TextPaint titleP = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        titleP.setColor(Color.WHITE);
        titleP.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        titleP.setTextSize(42f);
        String title = (d != null && d.title != null && !d.title.isEmpty()) ? d.title : "Study Summary";
        StaticLayout titleLayout = StaticLayout.Builder.obtain(title, 0, title.length(), titleP, W - 260)
                .setMaxLines(2).setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
        cv.save();
        cv.translate(128f, 174f);
        titleLayout.draw(cv);
        cv.restore();

        // Key bullets & flashcards
        StringBuilder body = new StringBuilder();
        if (d != null) {
            for (int i = 0; i < Math.min(6, d.summaryBullets.size()); i++) {
                body.append("•  ").append(d.summaryBullets.get(i)).append("\n\n");
            }
            if (!d.cards.isEmpty()) {
                body.append("KEY Q&A FLASHCARDS\n\n");
                for (int i = 0; i < Math.min(3, d.cards.size()); i++) {
                    StudyModels.Flashcard fc = d.cards.get(i);
                    body.append("Q: ").append(fc.front).append("\nA: ").append(fc.back).append("\n\n");
                }
            }
        }
        TextPaint bodyP = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        bodyP.setColor(Color.parseColor("#18181B"));
        bodyP.setTextSize(28f);
        String bodyStr = body.toString().trim();
        if (!bodyStr.isEmpty()) {
            StaticLayout bl = StaticLayout.Builder.obtain(bodyStr, 0, bodyStr.length(), bodyP, W - 180)
                    .setMaxLines(24).setLineSpacing(6f, 1.0f).build();
            cv.save();
            cv.translate(90f, 340f);
            bl.draw(cv);
            cv.restore();
        }

        Paint footP = new Paint(Paint.ANTI_ALIAS_FLAG);
        footP.setColor(Color.parseColor("#6B7280"));
        footP.setTextSize(23f);
        cv.drawText("100% Offline AI Summary  ·  QStudy", 90f, H - 84f, footP);
        return out;
    }

    private static int readExifRotation(String path) {
        try {
            ExifInterface exif = new ExifInterface(path);
            int o = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            if (o == ExifInterface.ORIENTATION_ROTATE_90) return 90;
            if (o == ExifInterface.ORIENTATION_ROTATE_180) return 180;
            if (o == ExifInterface.ORIENTATION_ROTATE_270) return 270;
        } catch (Throwable ignored) {}
        return 0;
    }

    private static void deleteImageQuietly(String imagePath) {
        if (imagePath == null || imagePath.isEmpty()) return;
        try {
            File f = new File(imagePath);
            if (f.exists()) f.delete();
        } catch (Throwable ignored) {}
    }

    private static String safe(String s) { return s != null ? s : ""; }

    private static StudyModels.StudyDeck fromJson(JSONObject o, String fallbackId) {
        StudyModels.StudyDeck d = new StudyModels.StudyDeck();
        d.id = o.optString("id", fallbackId);
        d.title = o.optString("title", "Study Note");
        d.subject = o.optString("subject", "General");
        d.cleanNotes = StudyNoteAnalyzer.sanitizeStoredText(o.optString("cleanNotes", ""));
        d.imagePath = o.optString("imagePath", "");
        d.createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis());

        JSONArray bs = o.optJSONArray("summaryBullets");
        if (bs != null) {
            for (int i = 0; i < bs.length(); i++) {
                String item = bs.optString(i, "").trim();
                if (!item.isEmpty()) d.summaryBullets.add(item);
            }
        }
        JSONArray cs = o.optJSONArray("cards");
        if (cs != null) {
            for (int i = 0; i < cs.length(); i++) {
                JSONObject co = cs.optJSONObject(i);
                if (co == null) continue;
                d.cards.add(new StudyModels.Flashcard(
                        co.optString("id", d.id + "_" + i),
                        co.optString("front", ""),
                        co.optString("back", ""),
                        co.optBoolean("mastered", false),
                        co.optInt("reviewCount", 0)
                ));
            }
        }
        return d;
    }

    private static JSONObject toJson(StudyModels.StudyDeck d) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", safe(d.id));
            o.put("title", safe(d.title));
            o.put("subject", safe(d.subject));
            o.put("cleanNotes", StudyNoteAnalyzer.sanitizeStoredText(d.cleanNotes));
            o.put("imagePath", safe(d.imagePath));
            o.put("createdAtMs", d.createdAtMs);
            JSONArray bs = new JSONArray();
            for (String b : d.summaryBullets) bs.put(b);
            o.put("summaryBullets", bs);
            JSONArray cs = new JSONArray();
            for (StudyModels.Flashcard c : d.cards) {
                JSONObject co = new JSONObject();
                co.put("id", safe(c.id));
                co.put("front", safe(c.front));
                co.put("back", safe(c.back));
                co.put("mastered", c.mastered);
                co.put("reviewCount", c.reviewCount);
                cs.put(co);
            }
            o.put("cards", cs);
        } catch (Exception ignored) {}
        return o;
    }
}
