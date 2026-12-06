package com.pmdeveloper.qstudy;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java offline Thai/English Study Note Analyzer (KAIZEN-016 strict plain-text output).
 * Extracts deck title, subject category, key summary bullets, auto Q&A flashcards, Markdown & Anki CSV.
 */
public final class StudyNoteAnalyzer {
    private static final Pattern BBOX_COMMENT_PATTERN = Pattern.compile("<!--[\\s\\S]*?-->");
    private static final Pattern JSON_TEXT_FALLBACK = Pattern.compile("\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern DEF_COLON_EQ = Pattern.compile("^([^:=]{2,64})\\s*(?::|=|->|→)\\s*(.{4,})$");
    private static final Pattern DEF_THAI_KHU = Pattern.compile("^(.{2,64}?)\\s+คือ\\s+(.{4,})$");
    private static final Pattern DEF_THAI_MEANS = Pattern.compile("^(.{2,64}?)\\s+(?:หมายถึง|ได้แก่)\\s+(.{4,})$");

    private StudyNoteAnalyzer() {}

    public static StudyModels.StudyDeck analyze(String rawOcr, String nlpJson, String imagePath) {
        String cleanText = extractCleanOcrText(rawOcr);
        List<String> lines = splitCleanLines(cleanText);
        List<String> entities = parseNlpEntities(nlpJson);

        StudyModels.StudyDeck deck = new StudyModels.StudyDeck();
        long now = System.currentTimeMillis();
        deck.id = String.valueOf(now);
        deck.createdAtMs = now;
        deck.imagePath = imagePath != null ? imagePath : "";
        deck.cleanNotes = cleanText;
        deck.title = detectTitle(lines, entities);
        deck.subject = detectSubject(cleanText, deck.title);
        deck.summaryBullets = extractSummaryBullets(lines, deck.title);
        deck.cards = extractFlashcards(lines, entities, deck.title, now);
        return deck;
    }

    public static String extractCleanOcrText(String rawOutput) {
        if (rawOutput == null) return "";
        String trimmed = rawOutput.trim();
        if (trimmed.isEmpty()) return "";

        String extracted = trimmed;
        if (trimmed.startsWith("{")) {
            boolean parsedOk = false;
            try {
                JSONObject obj = new JSONObject(trimmed);
                String t = obj.optString("text", "").trim();
                if (t.isEmpty()) t = obj.optString("markdown", "").trim();
                if (!t.isEmpty()) {
                    extracted = t;
                    parsedOk = true;
                }
            } catch (Throwable ignored) {}
            if (!parsedOk) {
                Matcher m = JSON_TEXT_FALLBACK.matcher(trimmed);
                if (m.find()) {
                    extracted = unescapeJsonString(m.group(1));
                }
            }
        }
        return stripMarkupAndControl(extracted);
    }

    public static String sanitizeStoredText(String stored) {
        if (stored == null) return "";
        String s = stored.trim();
        if (s.isEmpty()) return "";
        int nlpIdx = s.indexOf("\nNLP:");
        if (nlpIdx >= 0) s = s.substring(0, nlpIdx).trim();
        if (s.startsWith("NLP:")) s = "";
        return extractCleanOcrText(s);
    }

    private static String stripMarkupAndControl(String s) {
        if (s == null) return "";
        String cleaned = BBOX_COMMENT_PATTERN.matcher(s).replaceAll("");
        cleaned = cleaned.replace("\\r\\n", "\n").replace("\\n", "\n");
        StringBuilder out = new StringBuilder();
        for (String line : cleaned.split("\\r?\\n")) {
            String ln = line.trim();
            if (ln.isEmpty()) continue;
            if (ln.startsWith("{") && (ln.contains("\"ok\"") || ln.contains("\"markdown\"") || ln.contains("\"entities\""))) {
                continue;
            }
            if (ln.startsWith("NLP:")) continue;
            ln = ln.replace("**", "").replace("__", "").replace("`", "");
            ln = ln.replaceFirst("^#{1,6}\\s*", "");
            if (ln.startsWith("|") && ln.endsWith("|")) {
                ln = ln.replace("|", " ").replaceAll("\\s{2,}", " ").trim();
                if (ln.matches("[-: ]+")) continue;
            }
            if (!ln.isEmpty()) {
                if (out.length() > 0) out.append('\n');
                out.append(ln);
            }
        }
        return out.toString();
    }

    private static String unescapeJsonString(String raw) {
        return raw.replace("\\n", "\n").replace("\\r", "").replace("\\\"", "\"").replace("\\\\", "\\");
    }

    private static List<String> splitCleanLines(String cleanText) {
        List<String> out = new ArrayList<>();
        if (cleanText == null || cleanText.isEmpty()) return out;
        for (String raw : cleanText.split("\\r?\\n")) {
            String ln = raw.trim().replaceAll("\\s{2,}", " ");
            if (ln.length() >= 2) out.add(ln);
        }
        return out;
    }

    private static List<String> parseNlpEntities(String nlpJson) {
        List<String> out = new ArrayList<>();
        if (nlpJson == null || nlpJson.trim().isEmpty()) return out;
        try {
            JSONObject obj = new JSONObject(nlpJson);
            JSONArray arr = obj.optJSONArray("entities");
            if (arr != null) {
                Set<String> seen = new LinkedHashSet<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject e = arr.optJSONObject(i);
                    if (e == null) continue;
                    String text = e.optString("text", "").trim();
                    if (text.length() >= 2 && text.length() <= 60) seen.add(text);
                }
                out.addAll(seen);
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private static String detectTitle(List<String> lines, List<String> entities) {
        for (String ln : lines) {
            String clean = ln.replaceFirst("^(?:[-*•]|\\d+[.)])\\s*", "").trim();
            if (clean.length() >= 4 && clean.length() <= 64 && !clean.toLowerCase(Locale.US).startsWith("q:")
                    && !clean.toLowerCase(Locale.US).startsWith("a:")) {
                int cut = clean.indexOf(':');
                if (cut > 3 && cut < 44) return clean.substring(0, cut).trim();
                return clean;
            }
        }
        if (!entities.isEmpty()) return entities.get(0);
        return "Study Note";
    }

    private static String detectSubject(String text, String title) {
        String hay = ((text != null ? text : "") + " " + (title != null ? title : "")).toLowerCase(Locale.US);
        if (hay.contains("biology") || hay.contains("physics") || hay.contains("chemistry") || hay.contains("cell")
                || hay.contains("newton") || hay.contains("atom") || hay.contains("ชีว") || hay.contains("ฟิสิกส์")
                || hay.contains("เคมี") || hay.contains("เซลล์") || hay.contains("วิทย์")) {
            return "Science";
        }
        if (hay.contains("equation") || hay.contains("theorem") || hay.contains("integral") || hay.contains("matrix")
                || hay.contains("algebra") || hay.contains("คณิต") || hay.contains("สมการ") || hay.contains("พหุนาม")
                || hay.contains("แคลคูลัส")) {
            return "Math";
        }
        if (hay.contains("history") || hay.contains("century") || hay.contains("treaty") || hay.contains("war")
                || hay.contains("ประวัติศาสตร์") || hay.contains("สมัย") || hay.contains("รัชกาล") || hay.contains("พ.ศ.")) {
            return "History";
        }
        if (hay.contains("vocab") || hay.contains("grammar") || hay.contains("tense") || hay.contains("คำศัพท์")
                || hay.contains("ไวยากรณ์") || hay.contains("แปลว่า") || hay.contains("english")) {
            return "Language";
        }
        if (hay.contains("exam") || hay.contains("quiz") || hay.contains("ข้อสอบ") || hay.contains("แนวข้อสอบ")
                || hay.contains("tcas") || hay.contains("a-level")) {
            return "Exam";
        }
        return "General";
    }

    private static List<String> extractSummaryBullets(List<String> lines, String title) {
        List<String> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String ln : lines) {
            String s = ln.replaceFirst("^(?:[-*•]|\\d+[.)])\\s*", "").trim();
            if (s.equalsIgnoreCase(title) || s.length() < 6) continue;
            if (seen.add(s)) {
                out.add(s);
                if (out.size() >= 8) break;
            }
        }
        if (out.isEmpty() && !title.isEmpty()) out.add(title);
        return out;
    }

    private static List<StudyModels.Flashcard> extractFlashcards(
            List<String> lines, List<String> entities, String title, long seed) {
        List<StudyModels.Flashcard> cards = new ArrayList<>();
        Set<String> seenFronts = new LinkedHashSet<>();
        String pendingQ = null;

        for (String raw : lines) {
            String ln = raw.replaceFirst("^(?:[-*•]|\\d+[.)])\\s*", "").trim();
            if (ln.isEmpty()) continue;

            // Explicit Q: / A: pair
            String lower = ln.toLowerCase(Locale.US);
            if (lower.startsWith("q:") || ln.startsWith("ถาม:") || ln.startsWith("คำถาม:")) {
                pendingQ = ln.replaceFirst("^(?:[Qq]:|ถาม:|คำถาม:)\\s*", "").trim();
                continue;
            }
            if ((lower.startsWith("a:") || ln.startsWith("ตอบ:") || ln.startsWith("คำตอบ:")) && pendingQ != null) {
                String ans = ln.replaceFirst("^(?:[Aa]:|ตอบ:|คำตอบ:)\\s*", "").trim();
                addCard(cards, seenFronts, seed, pendingQ, ans);
                pendingQ = null;
                continue;
            }

            // "Term คือ Definition" or "Term = Definition" or "Term: Definition"
            Matcher mk = DEF_THAI_KHU.matcher(ln);
            if (mk.matches()) {
                addCard(cards, seenFronts, seed, mk.group(1).trim() + " คืออะไร?", mk.group(2).trim());
                continue;
            }
            Matcher mm = DEF_THAI_MEANS.matcher(ln);
            if (mm.matches()) {
                addCard(cards, seenFronts, seed, mm.group(1).trim() + " หมายถึงอะไร?", mm.group(2).trim());
                continue;
            }
            Matcher mc = DEF_COLON_EQ.matcher(ln);
            if (mc.matches()) {
                String term = mc.group(1).trim();
                String def = mc.group(2).trim();
                if (!term.equalsIgnoreCase("http") && !term.equalsIgnoreCase("https")) {
                    addCard(cards, seenFronts, seed, term, def);
                }
            }
        }

        // Fallback: turn key factual lines into Key-Concept cards when structured definitions are scarce
        if (cards.size() < 3) {
            int idx = 1;
            for (String raw : lines) {
                String ln = raw.replaceFirst("^(?:[-*•]|\\d+[.)])\\s*", "").trim();
                if (ln.length() < 12 || ln.equalsIgnoreCase(title)) continue;
                int split = findNaturalSplit(ln);
                if (split > 4) {
                    addCard(cards, seenFronts, seed, ln.substring(0, split).trim(), ln.substring(split).trim());
                } else {
                    addCard(cards, seenFronts, seed, title + " — Key Point #" + idx, ln);
                }
                idx++;
                if (cards.size() >= 6) break;
            }
        }

        if (cards.isEmpty() && !entities.isEmpty()) {
            addCard(cards, seenFronts, seed, title, String.join(", ", entities));
        }
        return cards;
    }

    private static int findNaturalSplit(String s) {
        int dash = s.indexOf(" - ");
        if (dash > 4 && dash < 48) return dash + 3;
        int dash2 = s.indexOf(" – ");
        if (dash2 > 4 && dash2 < 48) return dash2 + 3;
        return -1;
    }

    private static void addCard(List<StudyModels.Flashcard> out, Set<String> seen, long seed, String front, String back) {
        if (front == null || back == null) return;
        String f = front.trim();
        String b = back.trim();
        if (f.length() < 2 || b.length() < 2) return;
        if (seen.add(f.toLowerCase(Locale.US))) {
            out.add(new StudyModels.Flashcard(seed + "_" + (out.size() + 1), f, b, false, 0));
        }
    }

    public static String toMarkdown(StudyModels.StudyDeck d) {
        if (d == null) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(d.title != null && !d.title.isEmpty() ? d.title : "Study Note").append("\n");
        sb.append("- **Subject:** ").append(d.subject != null ? d.subject : "General").append("\n\n");
        sb.append("## Key Summary\n");
        for (String b : d.summaryBullets) {
            sb.append("- ").append(b).append("\n");
        }
        sb.append("\n## Flashcards (").append(d.cards.size()).append(")\n");
        for (StudyModels.Flashcard c : d.cards) {
            sb.append("- **Q:** ").append(c.front).append("\n  - **A:** ").append(c.back).append("\n");
        }
        return sb.toString();
    }

    public static String toAnkiCsv(StudyModels.StudyDeck d) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("Front,Back,Subject\r\n");
        if (d != null) {
            String sub = csvCell(d.subject != null ? d.subject : "General");
            for (StudyModels.Flashcard c : d.cards) {
                sb.append(csvCell(c.front)).append(',').append(csvCell(c.back)).append(',').append(sub).append("\r\n");
            }
        }
        return sb.toString();
    }

    private static String csvCell(String s) {
        String v = s != null ? s.replace("\r", " ").replace("\n", " ").trim() : "";
        if (v.contains(",") || v.contains("\"")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
