#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/classes" "$TMP/src/com/rioagent/app"
cat > "$TMP/src/com/rioagent/app/Test.java" <<'JAVA'
package com.rioagent.app;
public class Test { public static void main(String[] a) {
 FarmWatchdog w=new FarmWatchdog(); w.reset(1000);
 for(int i=0;i<3;i++) if(w.onConfirmTimeout()!=FarmWatchdog.Verdict.RETRY) throw new AssertionError("retry "+i);
 if(w.onConfirmTimeout()!=FarmWatchdog.Verdict.PAUSE) throw new AssertionError("pause after budget");
 w.onProgress(5000); if(w.onConfirmTimeout()!=FarmWatchdog.Verdict.RETRY) throw new AssertionError("progress resets budget");
 FarmWatchdog n=new FarmWatchdog(); n.reset(0);
 if(n.onNavigation(true,1000)!=FarmWatchdog.Verdict.OK) throw new AssertionError("nav start");
 if(n.onNavigation(true,1000+FarmWatchdog.NAVIGATION_TIMEOUT_MS+1)!=FarmWatchdog.Verdict.RETRY) throw new AssertionError("nav timeout retry");
 n.onNavigation(false,0); if(n.onNavigation(true,5)!=FarmWatchdog.Verdict.OK) throw new AssertionError("nav timer reset");
 FarmWatchdog i=new FarmWatchdog(); i.reset(1);
 if(i.onIdle(false,1+FarmWatchdog.IDLE_TIMEOUT_MS-1)!=FarmWatchdog.Verdict.OK) throw new AssertionError("idle early");
 if(i.onIdle(false,1+FarmWatchdog.IDLE_TIMEOUT_MS+1)!=FarmWatchdog.Verdict.PAUSE) throw new AssertionError("idle pause");
 if(i.onIdle(true,1+FarmWatchdog.IDLE_TIMEOUT_MS+1)!=FarmWatchdog.Verdict.OK) throw new AssertionError("maturity wait allowed");
 System.out.println("PASS: bounded retries, progress reset, navigation timeout, idle pause, maturity allowance");
} }
JAVA
javac -d "$TMP/classes" "$ROOT/app/src/main/java/com/rioagent/app/FarmWatchdog.java" "$TMP/src/com/rioagent/app/Test.java"
java -cp "$TMP/classes" com.rioagent.app.Test
