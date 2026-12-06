package com.pmdeveloper.qstudy;

import java.util.ArrayList;
import java.util.List;

/**
 * Core data models for QStudy: individual Q&A Flashcards grouped inside subject StudyDecks.
 */
public final class StudyModels {
    private StudyModels() {}

    public static class Flashcard {
        public String id;
        public String front;
        public String back;
        public boolean mastered;
        public int reviewCount;

        public Flashcard() {}

        public Flashcard(String id, String front, String back, boolean mastered, int reviewCount) {
            this.id = id;
            this.front = front;
            this.back = back;
            this.mastered = mastered;
            this.reviewCount = reviewCount;
        }
    }

    public static class StudyDeck {
        public String id;
        public String title;
        public String subject; // Science, Math, History, Language, Exam, General
        public List<String> summaryBullets = new ArrayList<>();
        public String cleanNotes = "";
        public String imagePath = "";
        public long createdAtMs;
        public List<Flashcard> cards = new ArrayList<>();

        public int masteredCount() {
            int n = 0;
            for (Flashcard c : cards) {
                if (c.mastered) n++;
            }
            return n;
        }

        public int unmasteredCount() {
            return Math.max(0, cards.size() - masteredCount());
        }
    }
}
