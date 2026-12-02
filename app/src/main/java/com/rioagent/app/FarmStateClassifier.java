package com.rioagent.app;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * Reads explicit game text cues. A cue describes the visible screen prompt only;
 * it is not attributed to a specific plant unless the game itself exposes a per-plant label.
 */
public final class FarmStateClassifier {
    private FarmStateClassifier() {}

    public enum Cue {
        NEEDS_WATER, NEEDS_FERTILIZER, READY_TO_HARVEST, PLANTING,
        DELIVER_HARVEST, SHIFT_OR_JOB, UNKNOWN
    }

    public static Cue classify(List<String> lines, int[] confidence) {
        if (lines == null) return Cue.UNKNOWN;
        boolean water = false, fertilizer = false, harvest = false, planting = false;
        boolean delivery = false, shift = false;
        for (int i = 0; i < lines.size(); i++) {
            if (confidence != null && (i >= confidence.length || confidence[i] < 82)) continue;
            String t = normalize(lines.get(i));
            if (contains(t, "جاهز للحصاد", "ناضج", "اكتمل النمو", "اكتمال النمو", "ready to harvest", "fully grown", "mature")) harvest = true;
            if (contains(t, "ري النباتات", "اسق النباتات", "سقي النباتات", "يحتاج الى الماء", "needs water", "water plants")) water = true;
            if (contains(t, "تسميد النباتات", "سم د النباتات", "يحتاج الى السماد", "needs fertilizer", "fertilize plants")) fertilizer = true;
            if (contains(t, "ازرع", "غرس", "زراعة النباتات", "plant seed", "plant crop")) planting = true;
            if (contains(t, "تسليم المحصول", "ايداع المحصول", "deliver harvest", "deposit harvest")) delivery = true;
            if (contains(t, "بدء الدوام", "ابدأ الدوام", "بدء الوردية", "start shift", "begin shift")) shift = true;
        }
        // Prefer the most consequential explicit prompt; never infer from foliage color.
        if (harvest) return Cue.READY_TO_HARVEST;
        if (water) return Cue.NEEDS_WATER;
        if (fertilizer) return Cue.NEEDS_FERTILIZER;
        if (delivery) return Cue.DELIVER_HARVEST;
        if (planting) return Cue.PLANTING;
        if (shift) return Cue.SHIFT_OR_JOB;
        return Cue.UNKNOWN;
    }

    private static String normalize(String value) {
        if (value == null) return "";
        String s = Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return s.replaceAll("[^\\p{L}\\p{N}\\s]", " ").replaceAll("\\s+", " ").trim();
    }

    private static boolean contains(String text, String... terms) {
        for (String term : terms) {
            String normalized = normalize(term);
            if ((" " + text + " ").contains(" " + normalized + " ")) return true;
        }
        return false;
    }
}
