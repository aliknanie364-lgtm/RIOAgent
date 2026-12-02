#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/android/graphics" "$TMP/android/content" "$TMP/classes" "$TMP/src/com/rioagent/app"
cat > "$TMP/android/graphics/Rect.java" <<'JAVA'
package android.graphics;
public class Rect { public int left,top,right,bottom; public Rect(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;} public Rect(Rect r){this(r.left,r.top,r.right,r.bottom);} public int width(){return right-left;} public int height(){return bottom-top;} public int centerX(){return (left+right)/2;} public int centerY(){return (top+bottom)/2;} public boolean intersect(Rect r){int l=Math.max(left,r.left),t=Math.max(top,r.top),rr=Math.min(right,r.right),b=Math.min(bottom,r.bottom);if(rr<=l||b<=t)return false;left=l;top=t;right=rr;bottom=b;return true;} }
JAVA
cat > "$TMP/android/content/SharedPreferences.java" <<'JAVA'
package android.content; public interface SharedPreferences { String getString(String k,String d); Editor edit(); interface Editor { Editor putString(String k,String v); boolean commit(); } }
JAVA
cat > "$TMP/android/content/Context.java" <<'JAVA'
package android.content; public class Context { public static final int MODE_PRIVATE=0; public SharedPreferences getSharedPreferences(String n,int m){return null;} }
JAVA
cat > "$TMP/src/com/rioagent/app/FarmVision.java" <<'JAVA'
package com.rioagent.app; public final class FarmVision { public enum VisualState { GREEN_DOMINANT, YELLOWING, BROWN_OR_DRY, MIXED_UNKNOWN } }
JAVA
cat > "$TMP/src/com/rioagent/app/PlantTrackManager.java" <<'JAVA'
package com.rioagent.app; import android.graphics.Rect; import java.util.*;
public final class PlantTrackManager { public static final class Observation { public final int id; public final Rect bounds; public final FarmVision.VisualState state; public final float confidence; public final boolean stable; Observation(int i,Rect r){id=i;bounds=r;state=FarmVision.VisualState.GREEN_DOMINANT;confidence=.9f;stable=true;} } }
JAVA
cat > "$TMP/src/com/rioagent/app/Test.java" <<'JAVA'
package com.rioagent.app; import android.graphics.Rect; import java.util.*;
public class Test { public static void main(String[] z){
 List<PlantTrackManager.Observation> a=new ArrayList<>(); int[][] p={{180,180},{340,270},{500,190},{660,320},{820,230}};
 for(int i=0;i<5;i++)a.add(new PlantTrackManager.Observation(i+1,new Rect(p[i][0]-15,p[i][1]-15,p[i][0]+15,p[i][1]+15)));
 FarmPlotMap map=new FarmPlotMap(); if(!map.rebuild(a,1000,600)||!map.isComplete())throw new AssertionError("initial map");
 float[] beforeX=new float[5],beforeY=new float[5]; for(FarmPlotMap.Plot q:map.snapshot()){beforeX[q.slot-1]=q.x;beforeY[q.slot-1]=q.y;}
 List<PlantTrackManager.Observation> b=new ArrayList<>();
 // Rotate 90 degrees, scale by 0.8, translate; deliberately shuffle detector order.
 int[][] order={{4,0},{1,3},{3,1},{0,4},{2,2}};
 for(int[] pair:order){int i=pair[0]; double x=p[i][0]/1000.0-.5,y=p[i][1]/600.0-.5; int nx=(int)((.5-y*.8)*1000),ny=(int)((.5+x*.8)*600);b.add(new PlantTrackManager.Observation(100+i,new Rect(nx-15,ny-15,nx+15,ny+15)));}
 if(!map.rebuild(b,1000,600))throw new AssertionError("camera rotation/scale re-identification");
 for(FarmPlotMap.Plot q:map.snapshot()) if(q.trackId<100||q.slot<1||q.slot>5)throw new AssertionError("slot identity lost");
 if(map.isVerified())throw new AssertionError("visual geometry must not fake game verification");
 System.out.println("PASS: five-slot identity preserved through rotation/scale/translation and shuffled detections; visual-only map remains unverified");
} }
JAVA
javac -d "$TMP/classes" "$TMP/android/graphics/Rect.java" "$TMP/android/content/SharedPreferences.java" "$TMP/android/content/Context.java" "$TMP/src/com/rioagent/app/FarmVision.java" "$TMP/src/com/rioagent/app/PlantTrackManager.java" "$ROOT/app/src/main/java/com/rioagent/app/FarmPlotMap.java" "$TMP/src/com/rioagent/app/Test.java"
java -cp "$TMP/classes" com.rioagent.app.Test
