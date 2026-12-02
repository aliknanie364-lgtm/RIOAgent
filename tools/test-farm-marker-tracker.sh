#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/classes" "$TMP/src/com/rioagent/app"
cat > "$TMP/src/com/rioagent/app/Test.java" <<'JAVA'
package com.rioagent.app;
public class Test { public static void main(String[] a) {
 FarmMarkerTracker t=new FarmMarkerTracker(); int[] b={450,180,490,220};
 if(t.update(b,.91f,1000,600).stable) throw new AssertionError("first frame accepted");
 if(t.update(b,.92f,1000,600).stable) throw new AssertionError("second frame accepted");
 FarmMarkerTracker.Result r=t.update(b,.90f,1000,600);
 if(!r.stable||r.bounds==null||r.confidence<.89f) throw new AssertionError("third stable frame rejected");
 if(t.update(new int[]{900,500,940,540},.95f,1000,600).stable) throw new AssertionError("jump accepted");
 if(t.update(null,0,1000,600).stable) throw new AssertionError("missing marker accepted");
 System.out.println("PASS: 3-frame marker confirmation, confidence aggregation, jump rejection and missing-marker reset");
} }
JAVA
javac -d "$TMP/classes" "$ROOT/app/src/main/java/com/rioagent/app/FarmMarkerTracker.java" "$TMP/src/com/rioagent/app/Test.java"
java -cp "$TMP/classes" com.rioagent.app.Test
