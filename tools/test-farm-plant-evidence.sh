#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/android/graphics" "$TMP/classes"
cat > "$TMP/android/graphics/Rect.java" <<'JAVA'
package android.graphics;
public class Rect { public int left,top,right,bottom; public Rect(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;} public int width(){return right-left;} public int height(){return bottom-top;} public int centerX(){return (left+right)/2;} public int centerY(){return (top+bottom)/2;} }
JAVA
cat > "$TMP/Test.java" <<'JAVA'
import com.rioagent.app.FarmPlantEvidence;
import android.graphics.Rect;
import java.util.*;
public class Test {
 public static void main(String[] x) {
  Rect plant=new Rect(400,250,500,360);
  List<String> lines=Arrays.asList("يحتاج الى الماء","جاهز للحصاد","مصاب");
  int[] boxes={410,280,490,310, 900,30,990,60, 420,300,480,330};
  int[] conf={95,99,91};
  FarmPlantEvidence.Result r=FarmPlantEvidence.classify(0,plant,lines,boxes,conf,1000,600,.18f);
  if(r.crop!=FarmPlantEvidence.Crop.WHEAT || r.state!=FarmPlantEvidence.State.NEEDS_WATER || !r.actionable) throw new AssertionError("nearest local cue");
  if(FarmPlantEvidence.classify(1,plant,lines,boxes,conf,1000,600,.18f).crop!=FarmPlantEvidence.Crop.AVOCADO) throw new AssertionError("crop selection");
  if(FarmPlantEvidence.classify(2,plant,lines,boxes,conf,1000,600,.18f).crop!=FarmPlantEvidence.Crop.POTATO) throw new AssertionError("potato selection");
  if(FarmPlantEvidence.classify(0,plant,lines,boxes,conf,1000,600,.01f).actionable) throw new AssertionError("distant cue accepted");
  if(FarmPlantEvidence.classify(0,plant,lines,boxes,new int[]{40,40,40},1000,600,.18f).actionable) throw new AssertionError("low confidence cue accepted");
  if(FarmPlantEvidence.classify(9,plant,lines,boxes,conf,1000,600,.18f).crop!=FarmPlantEvidence.Crop.UNKNOWN) throw new AssertionError("unknown crop accepted");
  List<String> named=Arrays.asList("قمح", "لا يحتاج الى الماء");
  int[] namedBoxes={410,280,490,310, 410,280,490,310};
  int[] namedConf={96,96};
  FarmPlantEvidence.Result namedResult=FarmPlantEvidence.classify(0,plant,named,namedBoxes,namedConf,1000,600,.18f);
  if(namedResult.crop!=FarmPlantEvidence.Crop.WHEAT || namedResult.state!=FarmPlantEvidence.State.HEALTHY || namedResult.actionable) throw new AssertionError("explicit crop and negated water cue");
  List<String> conflict=Arrays.asList("قمح", "بطاطا", "يحتاج الى الماء");
  int[] conflictBoxes={410,280,490,310, 410,280,490,310, 410,280,490,310};
  if(FarmPlantEvidence.classify(0,plant,conflict,conflictBoxes,new int[]{96,96,96},1000,600,.18f).actionable) throw new AssertionError("conflicting crop labels accepted");
  System.out.println("PASS: crop selection, local OCR association, disease/water/harvest evidence, distance and confidence gates");
 }
}
JAVA
javac -d "$TMP/classes" "$TMP/android/graphics/Rect.java" "$ROOT/app/src/main/java/com/rioagent/app/FarmPlantEvidence.java" "$TMP/Test.java"
java -cp "$TMP/classes" Test
