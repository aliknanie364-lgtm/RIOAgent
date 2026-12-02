#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/com/rioagent/app"
cat > "$TMP/com/rioagent/app/FarmPlotMap.java" <<'JAVA'
package com.rioagent.app; public final class FarmPlotMap { public static final int PLOT_COUNT=5; public static final class Plot { public final float x,y; public final int slot; public Plot(int s,float x,float y){slot=s;this.x=x;this.y=y;} } }
JAVA
cat > "$TMP/com/rioagent/app/FarmStateClassifier.java" <<'JAVA'
package com.rioagent.app; public final class FarmStateClassifier { public enum Cue { NEEDS_WATER,NEEDS_FERTILIZER,READY_TO_HARVEST,PLANTING,DELIVER_HARVEST,SHIFT_OR_JOB,UNKNOWN } }
JAVA
cat > "$TMP/com/rioagent/app/AgentConfig.java" <<'JAVA'
package com.rioagent.app; public final class AgentConfig { public static float arrivalRadius=.045f; public static float clamp(float v,float a,float b){return Math.max(a,Math.min(b,v));} }
JAVA
cat > "$TMP/TestPlanner.java" <<'JAVA'
import com.rioagent.app.*; import java.util.*;
public class TestPlanner { public static void main(String[] z){
 if(FarmActionPlanner.fromCue(FarmStateClassifier.Cue.NEEDS_WATER)!=FarmActionPlanner.Action.WATER)throw new AssertionError();
 if(FarmActionPlanner.fromCue(FarmStateClassifier.Cue.UNKNOWN)!=FarmActionPlanner.Action.NONE)throw new AssertionError();
 if(FarmActionPlanner.mayAct(FarmActionPlanner.Action.HARVEST,true,true,true,true)!=true)throw new AssertionError();
 if(FarmActionPlanner.mayAct(FarmActionPlanner.Action.HARVEST,false,true,true,true))throw new AssertionError();
 if(FarmActionPlanner.mayAct(FarmActionPlanner.Action.WATER,true,true,false,true))throw new AssertionError();
 List<FarmPlotMap.Plot> p=new ArrayList<>();for(int i=1;i<=5;i++)p.add(new FarmPlotMap.Plot(i,.1f*i,.5f));
 FarmRoutePlanner.Command c=FarmRoutePlanner.next(p,3,.29f,.5f);if(c==null||!c.arrived||c.targetSlot!=3)throw new AssertionError();
 if(FarmRoutePlanner.nextSlot(5)!=1||FarmRoutePlanner.nextSlot(2)!=3)throw new AssertionError();
 
 for(int i=0;i<4;i++) if(FarmCyclePlanner.afterConfirmedHarvest(i)!=FarmCyclePlanner.Next.PLANT_NEXT_PLOT)throw new AssertionError("next plot");
 if(FarmCyclePlanner.afterConfirmedHarvest(4)!=FarmCyclePlanner.Next.DELIVER_HARVEST)throw new AssertionError("deliver after five");
 if(FarmCyclePlanner.restartAtSamePlotsAfterPayment(false)||!FarmCyclePlanner.restartAtSamePlotsAfterPayment(true))throw new AssertionError("payment gate");
 System.out.println("PASS: action gating, cue mapping, waypoint vector and continuous five-plot crop cycle");
} }
JAVA
javac -d "$TMP/classes" "$TMP/com/rioagent/app/AgentConfig.java" "$TMP/com/rioagent/app/FarmPlotMap.java" "$TMP/com/rioagent/app/FarmStateClassifier.java" "$ROOT/app/src/main/java/com/rioagent/app/FarmRoutePlanner.java" "$ROOT/app/src/main/java/com/rioagent/app/FarmActionPlanner.java" "$ROOT/app/src/main/java/com/rioagent/app/FarmCyclePlanner.java" "$TMP/TestPlanner.java"
java -cp "$TMP/classes" TestPlanner
