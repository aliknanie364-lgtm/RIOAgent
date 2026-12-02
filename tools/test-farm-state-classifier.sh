#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cat > "$TMP/TestClassifier.java" <<'JAVA'
import java.util.*;
import com.rioagent.app.FarmStateClassifier;
public final class TestClassifier {
  public static void main(String[] args) {
    String[][] samples = {{"ري النباتات"},{"تسميد النباتات"},{"جاهز للحصاد"},
      {"تسليم المحصول"},{"بدء الدوام"},{"نص غير متعلق"}};
    FarmStateClassifier.Cue[] expected = {FarmStateClassifier.Cue.NEEDS_WATER,
      FarmStateClassifier.Cue.NEEDS_FERTILIZER,FarmStateClassifier.Cue.READY_TO_HARVEST,
      FarmStateClassifier.Cue.DELIVER_HARVEST,FarmStateClassifier.Cue.SHIFT_OR_JOB,
      FarmStateClassifier.Cue.UNKNOWN};
    for (int i=0;i<samples.length;i++) {
      FarmStateClassifier.Cue got=FarmStateClassifier.classify(Arrays.asList(samples[i]),new int[]{95});
      if(got!=expected[i]) throw new AssertionError(Arrays.toString(samples[i])+": "+got);
    }
    if(FarmStateClassifier.classify(Arrays.asList("ري النباتات"),new int[]{40})!=FarmStateClassifier.Cue.UNKNOWN)
      throw new AssertionError("low-confidence OCR was accepted");
    System.out.println("PASS: 7 OCR cue checks");
  }
}
JAVA
javac -d "$TMP" "$ROOT/app/src/main/java/com/rioagent/app/FarmStateClassifier.java" "$TMP/TestClassifier.java"
java -cp "$TMP" TestClassifier
