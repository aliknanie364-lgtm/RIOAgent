package com.rioagent.app;

import android.graphics.Rect;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Temporal association of visual candidates. A stable track is NOT proof of a game plot. */
public final class PlantTrackManager {
    private static final int REQUIRED_HITS = 3;
    private static final int REQUIRED_STATE_HITS = 3;
    private static final int MAX_MISSES = 2;
    private static final float MIN_IOU = 0.12f;
    private static final float MAX_CENTER_DISTANCE = 0.075f;
    private static final int MAX_TRACKS = 12;
    private final ArrayList<Track> tracks = new ArrayList<>();
    private int nextId = 1;

    public static final class Observation {
        public final int id;
        public final Rect bounds;
        public final FarmVision.VisualState state;
        public final int stableFrames;
        public final float confidence;
        public final boolean stable;
        private Observation(Track t) {
            id=t.id; bounds=new Rect(t.bounds); state=t.stableState;
            stableFrames=t.stateHits; confidence=t.confidence;
            stable=t.hits>=REQUIRED_HITS && t.stateHits>=REQUIRED_STATE_HITS
                    && t.misses==0 && t.stableState!=FarmVision.VisualState.MIXED_UNKNOWN;
        }
    }

    private static final class Track {
        int id, hits, misses, stateHits;
        Rect bounds, previousBounds;
        float velocityX, velocityY;
        FarmVision.VisualState candidateState, stableState = FarmVision.VisualState.MIXED_UNKNOWN;
        float confidence;
    }

    /** Input format: nine integers per candidate, as emitted by CaptureService. */
    public synchronized List<Observation> update(int[] data, int frameWidth, int frameHeight) {
        if (frameWidth <= 0 || frameHeight <= 0) return snapshot();
        ArrayList<Detection> detections = new ArrayList<>();
        if (data != null) for (int i=0; i+8<data.length; i+=9) {
            Rect r=new Rect(data[i],data[i+1],data[i+2],data[i+3]);
            if (r.width()<8 || r.height()<8 || r.left<0 || r.top<0
                    || r.right>frameWidth || r.bottom>frameHeight) continue;
            FarmVision.VisualState[] states=FarmVision.VisualState.values();
            int code=data[i+7];
            if(code<0 || code>=states.length) continue;
            detections.add(new Detection(r,states[code],clamp(data[i+8]/100f)));
        }
        // Greedy global edge ordering avoids a weak early match stealing a better detection.
        ArrayList<Edge> edges=new ArrayList<>();
        for(int ti=0;ti<tracks.size();ti++) for(int di=0;di<detections.size();di++) {
            Track t=tracks.get(ti); Detection d=detections.get(di);
            Rect predicted = predict(t);
            float iou=iou(predicted,d.bounds);
            float distance=centerDistance(predicted,d.bounds,frameWidth,frameHeight);
            if(iou>=MIN_IOU || distance<=MAX_CENTER_DISTANCE)
                edges.add(new Edge(ti,di,iou + Math.max(0f,MAX_CENTER_DISTANCE-distance)*2f));
        }
        edges.sort((a,b)->Float.compare(b.score,a.score));
        boolean[] usedTracks=new boolean[tracks.size()], usedDetections=new boolean[detections.size()];
        for(Edge e:edges) {
            if(usedTracks[e.track] || usedDetections[e.detection]) continue;
            Track t=tracks.get(e.track); Detection d=detections.get(e.detection);
            usedTracks[e.track]=true; usedDetections[e.detection]=true;
            Rect old = new Rect(t.bounds);
            Rect updated = blend(t.bounds,d.bounds,0.65f);
            t.previousBounds = old;
            t.velocityX = t.velocityX * 0.35f + (updated.centerX()-old.centerX()) * 0.65f;
            t.velocityY = t.velocityY * 0.35f + (updated.centerY()-old.centerY()) * 0.65f;
            t.bounds=updated; t.misses=0; t.hits++;
            t.confidence=t.confidence*0.6f+d.confidence*0.4f;
            if(t.candidateState==d.state) t.stateHits++;
            else { t.candidateState=d.state; t.stateHits=1; t.stableState=FarmVision.VisualState.MIXED_UNKNOWN; }
            if(t.stateHits>=REQUIRED_STATE_HITS) t.stableState=d.state;
        }
        for(int i=0;i<tracks.size();i++) if(!usedTracks[i]) {
            Track t=tracks.get(i); t.misses++; t.hits=0; t.stateHits=0;
            t.stableState=FarmVision.VisualState.MIXED_UNKNOWN;
        }
        tracks.removeIf(t->t.misses>MAX_MISSES);
        for(int i=0;i<detections.size();i++) if(!usedDetections[i] && tracks.size()<MAX_TRACKS) {
            Detection d=detections.get(i); Track t=new Track(); t.id=nextId++;
            t.bounds=new Rect(d.bounds); t.previousBounds=new Rect(d.bounds);
            t.candidateState=d.state; t.confidence=d.confidence;
            t.hits=1; t.stateHits=1; tracks.add(t);
        }
        tracks.sort(Comparator.comparingInt(t->t.id));
        return snapshot();
    }

    private List<Observation> snapshot() {
        ArrayList<Observation> out=new ArrayList<>();
        for(Track t:tracks) out.add(new Observation(t));
        return Collections.unmodifiableList(out);
    }
    public synchronized void reset(){tracks.clear(); nextId=1;}
    private static final class Detection {
        final Rect bounds; final FarmVision.VisualState state; final float confidence;
        Detection(Rect b,FarmVision.VisualState s,float c){bounds=b;state=s;confidence=c;}
    }
    private static final class Edge {
        final int track,detection; final float score;
        Edge(int t,int d,float s){track=t;detection=d;score=s;}
    }
    /** One-frame constant-velocity prediction; bounded to avoid runaway drift after occlusion. */
    private static Rect predict(Track t) {
        int dx=Math.round(Math.max(-80f,Math.min(80f,t.velocityX)));
        int dy=Math.round(Math.max(-80f,Math.min(80f,t.velocityY)));
        return new Rect(t.bounds.left+dx,t.bounds.top+dy,t.bounds.right+dx,t.bounds.bottom+dy);
    }
    private static float iou(Rect a,Rect b){
        int l=Math.max(a.left,b.left),t=Math.max(a.top,b.top),r=Math.min(a.right,b.right),bt=Math.min(a.bottom,b.bottom);
        int inter=Math.max(0,r-l)*Math.max(0,bt-t); int union=a.width()*a.height()+b.width()*b.height()-inter;
        return union<=0?0f:inter/(float)union;
    }
    private static float centerDistance(Rect a,Rect b,int w,int h){
        float dx=(a.centerX()-b.centerX())/Math.max(1f,w), dy=(a.centerY()-b.centerY())/Math.max(1f,h);
        return (float)Math.sqrt(dx*dx+dy*dy);
    }
    private static Rect blend(Rect a,Rect b,float weight){
        return new Rect(Math.round(a.left*(1-weight)+b.left*weight),Math.round(a.top*(1-weight)+b.top*weight),
                Math.round(a.right*(1-weight)+b.right*weight),Math.round(a.bottom*(1-weight)+b.bottom*weight));
    }
    private static float clamp(float v){return Math.max(0f,Math.min(1f,v));}
}
