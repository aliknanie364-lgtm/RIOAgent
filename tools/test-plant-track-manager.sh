#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/android/graphics" "$TMP/com/rioagent/app"
cat > "$TMP/android/graphics/Rect.java" <<'JAVA'
package android.graphics;
public class Rect { public int left,top,right,bottom; public Rect(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;} public Rect(Rect x){this(x.left,x.top,x.right,x.bottom);} public int width(){return right-left;} public int height(){return bottom-top;} public int centerX(){return (left+right)/2;} public int centerY(){return (top+bottom)/2;} }
JAVA
cat > "$TMP/com/rioagent/app/FarmVision.java" <<'JAVA'
package com.rioagent.app;
public final class FarmVision { public enum VisualState { GREEN_DOMINANT, YELLOWING, BROWN_OR_DRY, MIXED_UNKNOWN } }
JAVA
cat > "$TMP/TestTracks.java" <<'JAVA'
import com.rioagent.app.*; import java.util.*;
public class TestTracks {
 static int[] frame(int x,int state){return new int[]{x,100,x+40,150,70,20,5,state,85};}
 public static void main(String[] a){
  PlantTrackManager m=new PlantTrackManager(); int[] f=frame(100,0);
  if(m.update(f,1000,600).get(0).stable) throw new AssertionError("stable too early");
  int id=m.update(frame(102,0),1000,600).get(0).id;
  PlantTrackManager.Observation third=m.update(frame(104,0),1000,600).get(0);
  if(!third.stable || third.id!=id || third.state!=FarmVision.VisualState.GREEN_DOMINANT) throw new AssertionError("three-frame association failed");
  PlantTrackManager.Observation changed=m.update(frame(105,1),1000,600).get(0);
  if(changed.stable) throw new AssertionError("state change must be re-confirmed");
  m.update(frame(106,1),1000,600); PlantTrackManager.Observation confirmed=m.update(frame(107,1),1000,600).get(0);
  if(!confirmed.stable || confirmed.id!=id || confirmed.state!=FarmVision.VisualState.YELLOWING) throw new AssertionError("state transition confirmation failed");
  m.update(null,1000,600); m.update(null,1000,600); if(m.update(null,1000,600).size()!=0) throw new AssertionError("stale track was not removed");
  PlantTrackManager moving=new PlantTrackManager();
  moving.update(frame(100,0),1000,600); int movingId=moving.update(frame(155,0),1000,600).get(0).id;
  PlantTrackManager.Observation predicted=moving.update(frame(210,0),1000,600).get(0);
  if(predicted.id!=movingId) throw new AssertionError("moving target identity was not preserved");
  System.out.println("PASS: tracking, 3-frame stability, state transition, stale removal, motion prediction");
 }
}
JAVA
javac -d "$TMP/classes" "$TMP/android/graphics/Rect.java" "$TMP/com/rioagent/app/FarmVision.java" "$ROOT/app/src/main/java/com/rioagent/app/PlantTrackManager.java" "$TMP/TestTracks.java"
java -cp "$TMP/classes" TestTracks
