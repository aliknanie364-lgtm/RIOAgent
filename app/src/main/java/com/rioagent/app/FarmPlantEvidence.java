package com.rioagent.app;

import android.graphics.Rect;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * Associates explicit game text with the nearest visual plant candidate.
 * Crop identity comes from the game's selected crop, NOT from foliage color.
 * Unknown or distant evidence never authorizes an action.
 */
public final class FarmPlantEvidence {
    public enum Crop { WHEAT, AVOCADO, POTATO, UNKNOWN }
    public enum State { PLANTED, NEEDS_WATER, NEEDS_FERTILIZER, MATURE, DISEASED, HEALTHY, UNKNOWN }

    public static final class Result {
        public final Crop crop;
        public final State state;
        public final int evidenceIndex;
        public final float distance;
        public final boolean actionable;
        private Result(Crop crop, State state, int index, float distance) {
            this.crop=crop; this.state=state; this.evidenceIndex=index; this.distance=distance;
            this.actionable=(state==State.NEEDS_WATER || state==State.NEEDS_FERTILIZER || state==State.MATURE) && index>=0;
        }
    }

    private FarmPlantEvidence() {}

    public static Crop selectedCrop(int cropIndex) {
        switch (cropIndex) {
            case 0: return Crop.WHEAT;
            case 1: return Crop.AVOCADO;
            case 2: return Crop.POTATO;
            default: return Crop.UNKNOWN;
        }
    }

    /** Requires high-confidence OCR spatially close to the candidate plant. */
    public static Result classify(int cropIndex, Rect plant, List<String> lines, int[] boxes,
                                   int[] confidence, int frameWidth, int frameHeight,
                                   float maxDistance) {
        Crop crop=selectedCrop(cropIndex);
        if (crop==Crop.UNKNOWN || plant==null || lines==null || boxes==null
                || confidence==null || frameWidth<=0 || frameHeight<=0
                || Float.isNaN(maxDistance) || Float.isInfinite(maxDistance)
                || maxDistance<=0f || maxDistance>.5f) {
            return new Result(crop,State.UNKNOWN,-1,Float.POSITIVE_INFINITY);
        }
        int count=Math.min(lines.size(),Math.min(confidence.length,boxes.length/4));
        int best=-1; float bestDistance=Float.POSITIVE_INFINITY; State bestState=State.UNKNOWN;
        Crop explicitCrop=Crop.UNKNOWN;
        boolean cropConflict=false;
        for(int i=0;i<count;i++) {
            if(confidence[i]<82 || lines.get(i)==null) continue;
            Rect label=new Rect(boxes[i*4],boxes[i*4+1],boxes[i*4+2],boxes[i*4+3]);
            if(label.width()<=0 || label.height()<=0) continue;
            float dx=(label.centerX()-plant.centerX())/(float)frameWidth;
            float dy=(label.centerY()-plant.centerY())/(float)frameHeight;
            float d=(float)Math.sqrt(dx*dx+dy*dy);
            if(d>maxDistance) continue;
            String text=normalize(lines.get(i));
            Crop foundCrop=cropFromText(text);
            if(foundCrop!=Crop.UNKNOWN) {
                if(explicitCrop!=Crop.UNKNOWN && explicitCrop!=foundCrop) cropConflict=true;
                explicitCrop=foundCrop;
            }
            if(d>=bestDistance) continue;
            State state=stateFromText(text);
            if(state!=State.UNKNOWN) { best=i; bestDistance=d; bestState=state; }
        }
        // A nearby explicit crop label overrides the selected-crop assumption. Conflicting
        // crop labels are rejected rather than assigning a state to the wrong plant.
        if(cropConflict || (explicitCrop!=Crop.UNKNOWN && explicitCrop!=crop))
            return new Result(Crop.UNKNOWN,State.UNKNOWN,-1,Float.POSITIVE_INFINITY);
        return new Result(crop,bestState,best,bestDistance);
    }

    private static Crop cropFromText(String t) {
        if(has(t,"قمح","القمح","wheat","trigo")) return Crop.WHEAT;
        if(has(t,"افوكادو","الأفوكادو","avocado","abacate")) return Crop.AVOCADO;
        if(has(t,"بطاطا","البطاطا","بطاطس","potato","batata")) return Crop.POTATO;
        return Crop.UNKNOWN;
    }

    private static State stateFromText(String t) {
        // Negated needs must be checked before positive needs.
        if (has(t,"لا يحتاج الى الماء","لا يحتاج للماء","لا حاجة للماء","does not need water","no water needed")) return State.HEALTHY;
        if (has(t,"لا يحتاج الى السماد","لا يحتاج للتسميد","لا حاجة للسماد","does not need fertilizer","no fertilizer needed")) return State.HEALTHY;
        if (has(t,"مصاب","مرض","متعفن","مريض","diseased","infected","rotten","sick")) return State.DISEASED;
        if (has(t,"يحتاج الى الماء","يحتاج للماء","بحاجة الى الماء","بحاجه للماء","ري النباتات","اسق النبات","needs water","water required","regar")) return State.NEEDS_WATER;
        if (has(t,"يحتاج الى السماد","يحتاج للتسميد","بحاجة الى السماد","تسميد النباتات","needs fertilizer","fertilizer required","fertilizar")) return State.NEEDS_FERTILIZER;
        if (has(t,"جاهز للحصاد","جاهز للحصاد الآن","ناضج","اكتمل النمو","اكتمل نمو","ready to harvest","fully grown","mature")) return State.MATURE;
        if (has(t,"تمت الزراعة","تم غرس","تم زرع","مزروع","planted","seed planted","plantado")) return State.PLANTED;
        if (has(t,"سليم","بصحة جيدة","healthy","in good condition","saudavel")) return State.HEALTHY;
        return State.UNKNOWN;
    }

    private static String normalize(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT),Normalizer.Form.NFD)
                .replaceAll("\\p{M}+","").replaceAll("[^\\p{L}\\p{N}\\s]"," ")
                .replaceAll("\\s+"," ").trim();
    }
    private static boolean has(String text,String... terms) {
        for(String term:terms) {
            String n=normalize(term);
            if((" "+text+" ").contains(" "+n+" ")) return true;
        }
        return false;
    }
}
