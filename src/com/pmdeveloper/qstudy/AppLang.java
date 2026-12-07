package com.pmdeveloper.qstudy;

import android.content.Context;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 1-tap EN/TH localization dictionary for QStudy Offline Study Notes & Flashcards.
 */
public final class AppLang {
    private static final String PREFS = "qstudy_lang_prefs";
    private static final String KEY_LANG = "app_lang";
    public static final String EN = "en";
    public static final String TH = "th";

    private static volatile String cachedLang = null;
    private static final Map<String, String> EN_TO_TH;

    static {
        Map<String, String> m = new HashMap<>();
        m.put("Free %d/5 today", "ฟรีวันนี้ %d/5");
        m.put("Pro Active", "Pro พร้อมใช้งาน");
        m.put("Library", "สมุดโน้ต");
        m.put("Scan Note", "สแกนโน้ต");
        m.put("Study", "โหมดทบทวน");
        m.put("Search notes, subjects, or flashcards...", "ค้นหาหัวข้อ วิชา หรือแฟลชการ์ด...");

        m.put("CARDS MASTERED", "จำได้แม่นแล้ว");
        m.put("STUDY STREAK", "สตรีคอ่านหนังสือ");
        m.put("%d Days", "%d วัน");
        m.put("%d due to review", "รอทบทวน %d ใบ");
        m.put("Start Review", "เริ่มทบทวนเลย");
        m.put("Pomodoro", "จับเวลาอ่าน");

        m.put("Reading lecture notes...", "กำลังสกัดสรุปและแฟลชการ์ด...");
        m.put("No study decks yet — tap + Scan Note below", "ยังไม่มีชุดโน้ต — แตะปุ่ม + สแกนโน้ต ด้านล่างได้เลย");
        m.put("No notes match search", "ไม่พบโน้ตที่ค้นหา");
        m.put("%d cards · %d mastered", "%d ใบ · จำได้ %d ใบ");

        m.put("All", "ทั้งหมด");
        m.put("Science", "วิทยาศาสตร์");
        m.put("Math", "คณิตศาสตร์");
        m.put("History", "ประวัติศาสตร์");
        m.put("Language", "ภาษา/คำศัพท์");
        m.put("Exam", "เตรียมสอบ");
        m.put("General", "ทั่วไป");

        m.put("Flashcards", "แฟลชการ์ด");
        m.put("Quiz", "ควิซ 4 ตัวเลือก");
        m.put("Pomodoro 25m", "โฟกัส 25 นาที");
        m.put("Notes", "อ่านสรุป");

        m.put("QUESTION — TAP TO FLIP", "คำถาม — แตะเพื่อเปิดดูเฉลย");
        m.put("ANSWER — TAP TO FLIP", "คำตอบ — แตะเพื่อกลับด้าน");
        m.put("Still Learning", "ยังไม่แม่น");
        m.put("Got It!", "จำได้แล้ว!");
        m.put("No flashcards yet — scan or create a deck first", "ยังไม่มีแฟลชการ์ด — สแกนโน้ตหรือสร้างชุดใหม่ก่อนได้เลย");
        m.put("All %d cards mastered in this deck!", "จำครบทุกใบในชุดนี้แล้ว! (%d ใบ)");
        m.put("Review Again", "ทบทวนอีกรอบ");
        m.put("Deck: %s", "ชุดโน้ต: %s");

        m.put("Need at least 2 flashcards in a deck to start a quiz", "ต้องมีแฟลชการ์ดอย่างน้อย 2 ใบเพื่อเริ่มทำควิซ");
        m.put("Question %d of %d", "ข้อที่ %d จาก %d");
        m.put("Correct!", "ถูกต้อง!");
        m.put("Not quite — Answer: %s", "ยังไม่ใช่ — เฉลย: %s");
        m.put("Quiz Complete: %d / %d", "จบควิซแล้ว: ได้คะแนน %d / %d");
        m.put("Retry Quiz", "ทำควิซอีกครั้ง");

        m.put("FOCUS SESSION", "ช่วงโฟกัสอ่านหนังสือ");
        m.put("SHORT BREAK", "ช่วงพักสมอง");
        m.put("Start", "เริ่มจับเวลา");
        m.put("Pause", "หยุดชั่วคราว");
        m.put("Reset", "รีเซ็ต");
        m.put("Focus 25:00", "โฟกัส 25 นาที");
        m.put("Break 05:00", "พัก 5 นาที");

        m.put("Scan Study Note", "สแกนสมุดจด / ชีทเรียน");
        m.put("Take Note Photo", "ถ่ายรูปสมุดจด / สไลด์");
        m.put("Select Note Photo", "เลือกรูปโน้ตในเครื่อง");
        m.put("Create Blank Deck", "สร้างชุดโน้ตเปล่าเอง");

        m.put("Review & Save Study Deck", "ตรวจสอบและบันทึกชุดโน้ต");
        m.put("Deck Title", "หัวข้อบทเรียน");
        m.put("Subject", "หมวดวิชา");
        m.put("Key Summary Bullets (1 per line)", "สรุปประเด็นสำคัญ (บรรทัดละ 1 ข้อ)");
        m.put("Save Deck", "บันทึกชุดโน้ต");
        m.put("Deck saved", "บันทึกชุดโน้ตเรียบร้อยแล้ว");

        m.put("Key Summary", "สรุปประเด็นสำคัญ");
        m.put("Flashcards (%d)", "แฟลชการ์ด (%d ใบ)");
        m.put("+ Add Card", "+ เพิ่มการ์ดเอง");
        m.put("Front (Question / Term)", "ด้านหน้า (คำถาม / คำศัพท์)");
        m.put("Back (Answer / Definition)", "ด้านหลัง (คำตอบ / ความหมาย)");
        m.put("Add Flashcard", "เพิ่มแฟลชการ์ด");
        m.put("Share Summary PNG", "แชร์ภาพสรุป (LINE)");
        m.put("Markdown (.md)", "ส่งออก .md");
        m.put("Anki (.csv)", "ส่งออก Anki");
        m.put("Attached Note Photo", "รูปสมุดจดต้นฉบับที่แนบ");
        m.put("Tap photo to zoom", "แตะรูปเพื่อขยายเต็มจอ");
        m.put("No photo attached", "ไม่มีรูปต้นฉบับแนบ");
        m.put("Zoom 100%", "ซูม 100%");
        m.put("Fit Screen", "พอดีหน้าจอ");
        m.put("Edit", "แก้ไข");
        m.put("Delete", "ลบ");
        m.put("Close", "ปิด");
        m.put("Cancel", "ยกเลิก");

        m.put("More & Settings", "เมนูเพิ่มเติม & ตั้งค่า");
        m.put("Switch to Night Study Slate", "สลับเป็นธีม Night Study Slate");
        m.put("Switch to Nordic Warm Paper", "สลับเป็นธีม Nordic Warm Paper");
        m.put("Language: English -> ไทย", "Language: English -> ไทย");
        m.put("ภาษา: ไทย -> English", "ภาษา: ไทย -> English");
        m.put("Unlock QStudy Pro (%s Lifetime)", "ปลดล็อก QStudy Pro (%s ตลอดชีพ)");
        m.put("QStudy Pro Active (Unlimited)", "QStudy Pro ใช้งานอยู่ (ไม่จำกัด)");
        m.put("Restore Purchase", "กู้คืนสิทธิ์การซื้อ (Restore Purchase)");
        m.put("Offline Study AI Engine", "ระบบ AI สรุปโน้ตออฟไลน์");
        m.put("Preparing offline Thai/EN study AI...", "กำลังเตรียมระบบ AI อ่านชีทเรียน...");
        m.put("Thai/EN Study AI Ready 100%", "ระบบ AI สรุปโน้ตไทย-อังกฤษ พร้อม 100%");
        m.put("Failed to load AI model: %s", "โหลดโมเดลไม่สำเร็จ: %s");
        m.put("Lecture notes and flashcards stay 100% on-device. Zero cloud uploads.",
                "สมุดโน้ตและแฟลชการ์ดเก็บในเครื่อง 100% ไม่อัปโหลดขึ้นคลาวด์");

        m.put("Daily free limit (5/5) reached — Unlock Pro for unlimited scans", "ใช้ครบโควตาฟรีวันนี้ (5/5) — ปลดล็อก Pro เพื่อสแกนไม่จำกัด");
        m.put("Export failed: %s", "ส่งออกไม่สำเร็จ: %s");
        m.put("Unlock QStudy Pro (%s · One-Time)", "ปลดล็อก QStudy Pro (%s · จ่ายครั้งเดียว)");
        m.put("Study smarter offline — unlimited lecture note scans, auto flashcards, 4-option quiz & Anki/Markdown export.",
                "อัปเกรดการเรียนแบบออฟไลน์ — สแกนชีทไม่จำกัด สร้างแฟลชการ์ด ควิซ 4 ตัวเลือก และส่งออก Anki/Markdown");
        m.put("Unlimited daily note & textbook scans (Thai + English)", "สแกนสมุดจดและหนังสือเรียนได้ไม่จำกัดต่อวัน (ไทย + อังกฤษ)");
        m.put("1-tap Share Summary PNG for LINE, Markdown (.md) & Anki (.csv)", "แชร์ภาพสรุปส่งเข้า LINE และส่งออกไฟล์ Markdown (.md) / Anki (.csv)");
        m.put("Ad-free forever — 100% private offline exam prep", "เตรียมสอบออฟไลน์เป็นส่วนตัว 100% ไร้โฆษณาถาวร");
        m.put("Unlock Forever (%s)", "ปลดล็อกถาวร (%s)");
        m.put("Checking Play Store...", "กำลังเชื่อมต่อ Google Play...");
        m.put("Purchase completed — QStudy Pro is active!", "ชำระเงินสำเร็จ — เปิดใช้งาน QStudy Pro แล้ว!");
        m.put("Purchase restored — QStudy Pro is active!", "กู้คืนสิทธิ์สำเร็จ — QStudy Pro พร้อมใช้งาน!");
        m.put("No previous QStudy Pro purchase found on this Google account", "ไม่พบประวัติการซื้อ QStudy Pro ในบัญชี Google นี้");
        m.put("Play Store unavailable offline — check connection to buy or restore", "ไม่สามารถเชื่อมต่อ Google Play — ตรวจสอบอินเทอร์เน็ตเมื่อซื้อหรือกู้คืนสิทธิ์");
        m.put("Watch Ad for +2 Free Credits", "ดูโฆษณาสั้น รับเพิ่ม +2 ครั้งฟรี");
        m.put("Earned +2 free credits!", "รับสิทธิ์เพิ่มฟรี +2 ครั้งแล้ว!");
        m.put("Ad loading... please try again in a moment", "กำลังโหลดโฆษณา กรุณาลองอีกครั้งสักครู่");
        m.put("Camera permission is required to scan a study note", "ต้องอนุญาตใช้กล้องก่อนถ่ายรูปสมุดจด");
        m.put("Could not read note image", "ไม่สามารถอ่านรูปโน้ตได้");
        m.put("Ready to study today?", "พร้อมทบทวนวันนี้หรือยัง?");
        m.put("Continue Study", "เริ่มทบทวนต่อ");
        m.put("Featured Decks", "ชุดโน้ตแนะนำ (ปัดซ้าย-ขวา)");
        m.put("All Notes", "สมุดโน้ตทั้งหมด");
        m.put("Mastery", "ความแม่นยำ");
        m.put("%dd streak", "สตรีค %d วัน");
        m.put("%d / %d mastered", "จำได้แล้ว %d / %d ใบ");
        m.put("Tap any cover to open", "แตะปกวิชาเพื่อเริ่มเรียน");
        m.put("FOCUS", "โฟกัส");
        m.put("BREAK", "พักเบรก");
        EN_TO_TH = Collections.unmodifiableMap(m);
    }

    private AppLang() {}

    public static String getLang(Context ctx) {
        if (cachedLang != null) return cachedLang;
        if (ctx == null) return EN;
        String saved = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANG, null);
        if (EN.equals(saved) || TH.equals(saved)) {
            cachedLang = saved;
            return saved;
        }
        cachedLang = "th".equalsIgnoreCase(Locale.getDefault().getLanguage()) ? TH : EN;
        return cachedLang;
    }

    public static boolean isThai(Context ctx) {
        return TH.equals(getLang(ctx));
    }

    public static void toggle(Context ctx) {
        String next = isThai(ctx) ? EN : TH;
        cachedLang = next;
        if (ctx != null) {
            ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putString(KEY_LANG, next).apply();
        }
    }

    public static String t(Context ctx, String enKey) {
        if (!isThai(ctx)) return enKey;
        String th = EN_TO_TH.get(enKey);
        return th != null ? th : enKey;
    }

    public static String tf(Context ctx, String enKey, Object... args) {
        return String.format(isThai(ctx) ? Locale.forLanguageTag("th") : Locale.US, t(ctx, enKey), args);
    }
}
