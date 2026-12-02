#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/src/android/graphics" "$TMP/src/com/rioagent/app" "$TMP/classes"
cat > "$TMP/src/android/graphics/Rect.java" <<'JAVA'
package android.graphics; public class Rect { public int left,top,right,bottom; public Rect(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;} }
JAVA
cp "$ROOT/app/src/main/java/com/rioagent/app/AgentConfig.java" "$TMP/src/com/rioagent/app/"
cp "$ROOT/app/src/main/java/com/rioagent/app/FarmVisualServo.java" "$TMP/src/com/rioagent/app/"
cat > "$TMP/src/com/rioagent/app/Test.java" <<'JAVA'
package com.rioagent.app;
public class Test {
 public static void main(String[] a){
  FarmVisualServo.Command right=FarmVisualServo.compute(new int[]{800,200,840,240},.9f,1000,600,.5f,.7f);
  if(!right.valid||right.arrived||right.steering<=0||right.throttle<=0)throw new AssertionError("right steering");
  FarmVisualServo.Command left=FarmVisualServo.compute(new int[]{160,200,200,240},.9f,1000,600,.5f,.7f);
  if(left.steering>=0)throw new AssertionError("left steering");
  FarmVisualServo.Command arrived=FarmVisualServo.compute(new int[]{490,400,510,420},.9f,1000,600,.5f,.7f);
  if(!arrived.arrived||arrived.throttle!=0)throw new AssertionError("arrival stop");
  FarmVisualServo.Command behind=FarmVisualServo.compute(new int[]{490,500,510,520},.9f,1000,600,.5f,.7f);
  if(!behind.markerBehind||behind.throttle!=0)throw new AssertionError("behind stop");
  FarmVisualServo.Command weak=FarmVisualServo.compute(new int[]{800,200,840,240},.4f,1000,600,.5f,.7f);
  if(weak.valid)throw new AssertionError("weak marker must reject");
  System.out.println("PASS: visual servo left/right, arrival stop, behind stop, low-confidence rejection");
 }
}
JAVA
javac -d "$TMP/classes" $(find "$TMP/src" -name '*.java')
java -cp "$TMP/classes" com.rioagent.app.Test
