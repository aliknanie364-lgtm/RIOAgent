#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/classes" "$TMP/src/com/rioagent/app"
cat > "$TMP/src/com/rioagent/app/Test.java" <<'JAVA'
package com.rioagent.app;
public class Test { public static void main(String[] args){
 int w=640,h=360; int[] p=new int[w*h]; java.util.Arrays.fill(p,0xff202020);
 int cx=88,cy=286,r=38;
 for(int y=0;y<h;y++)for(int x=0;x<w;x++){double d=Math.hypot(x-cx,y-cy);if(d<r-8)p[y*w+x]=0xff505050;else if(Math.abs(d-r)<5)p[y*w+x]=0xffe0e0e0;}
 FarmControlDetector.Candidate c=FarmControlDetector.detect(p,w,h); if(c==null)throw new AssertionError("joystick ring not found");
 if(Math.abs(c.x-cx/(float)w)>.04f||Math.abs(c.y-cy/(float)h)>.04f)throw new AssertionError("wrong ring center");
 FarmControlDetector.Stabilizer s=new FarmControlDetector.Stabilizer(); if(s.update(c).stable||s.update(c).stable||!s.update(c).stable)throw new AssertionError("three-frame stability gate");
 if(FarmControlDetector.detect(new int[w*h],w,h)!=null)throw new AssertionError("blank frame false positive");
 System.out.println("PASS: joystick ring candidate, location tolerance, three-frame stability and blank-frame rejection");
} }
JAVA
javac -d "$TMP/classes" "$ROOT/app/src/main/java/com/rioagent/app/FarmControlDetector.java" "$TMP/src/com/rioagent/app/Test.java"
java -cp "$TMP/classes" com.rioagent.app.Test
