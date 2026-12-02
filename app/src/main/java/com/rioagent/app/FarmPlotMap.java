package com.rioagent.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Five-point field map. It only promotes stable visual tracks; it never guesses missing plots. */
public final class FarmPlotMap {
    public static final int PLOT_COUNT = 5;
    private static final String PREF = "rio_farm_plot_map_291";
    private static final String KEY_PREFIX = "plot_";
    public static final class Plot {
        public final int slot, trackId;
        public final float x, y;
        public final FarmVision.VisualState visualState;
        Plot(int slot, int trackId, float x, float y, FarmVision.VisualState state) {
            this.slot=slot; this.trackId=trackId; this.x=x; this.y=y; this.visualState=state;
        }
    }
    private final ArrayList<Plot> plots = new ArrayList<>();
    private boolean verifiedByGame;

    /** Build a map only when exactly five stable, distinct candidates are available. */
    public synchronized boolean rebuild(List<PlantTrackManager.Observation> observations, int width, int height) {
        if (observations == null || width <= 0 || height <= 0) return false;
        ArrayList<PlantTrackManager.Observation> stable = new ArrayList<>();
        for (PlantTrackManager.Observation o : observations) if (o.stable && o.confidence >= .55f) stable.add(o);
        if (stable.size() != PLOT_COUNT) return false;
        if (plots.size() == PLOT_COUNT) return reconcile(stable, width, height);
        stable.sort(Comparator.comparingInt(o -> o.bounds.centerY() * width + o.bounds.centerX()));
        ArrayList<Plot> next = new ArrayList<>();
        for (int i=0;i<PLOT_COUNT;i++) {
            PlantTrackManager.Observation o=stable.get(i);
            float x=o.bounds.centerX()/(float)width, y=o.bounds.centerY()/(float)height;
            if (x<.02f || x>.99f || y<.02f || y>.98f) return false;
            next.add(new Plot(i+1,o.id,x,y,o.state));
        }
        // Reject implausible duplicate detections whose centers nearly coincide.
        for(int i=0;i<next.size();i++) for(int j=i+1;j<next.size();j++) {
            float dx=next.get(i).x-next.get(j).x, dy=next.get(i).y-next.get(j).y;
            if(dx*dx+dy*dy<.0016f) return false;
        }
        plots.clear(); plots.addAll(next); verifiedByGame=false; return true;
    }
    /**
     * Re-identifies the five slots after camera translation/rotation/zoom using a
     * least-squares 2-D similarity transform. It rejects ambiguous or perspective-
     * distorted matches instead of silently swapping plot identities.
     */
    private boolean reconcile(List<PlantTrackManager.Observation> stable, int width, int height) {
        if (stable.size()!=PLOT_COUNT || plots.size()!=PLOT_COUNT) return false;
        ArrayList<PlantTrackManager.Observation> candidates=new ArrayList<>(stable);
        ArrayList<PlantTrackManager.Observation> best=null;
        float bestError=Float.POSITIVE_INFINITY;
        int[] permutation={0,1,2,3,4};
        do {
            float[] fit=fitSimilarity(plots,candidates,permutation,width,height);
            if (fit==null) continue;
            float scale=fit[0], error=fit[1];
            if (scale<.45f || scale>2.2f || error>0.035f) continue;
            if (error<bestError) { bestError=error; best=new ArrayList<>();
                for(int index:permutation) best.add(candidates.get(index)); }
        } while(nextPermutation(permutation));
        if(best==null) return false;
        ArrayList<Plot> updated=new ArrayList<>();
        for(int i=0;i<PLOT_COUNT;i++) {
            PlantTrackManager.Observation o=best.get(i);
            float x=o.bounds.centerX()/(float)width, y=o.bounds.centerY()/(float)height;
            if(x<0f||x>1f||y<0f||y>1f)return false;
            updated.add(new Plot(i+1,o.id,x,y,o.state));
        }
        plots.clear(); plots.addAll(updated);
        // A visual match preserves slot identity, but does not constitute game verification.
        return true;
    }

    private float[] fitSimilarity(List<Plot> old, List<PlantTrackManager.Observation> now,
                                  int[] perm, int width, int height) {
        float ox=0,oy=0,nx=0,ny=0;
        for(int i=0;i<PLOT_COUNT;i++) { ox+=old.get(i).x; oy+=old.get(i).y;
            nx+=now.get(perm[i]).bounds.centerX()/(float)width;
            ny+=now.get(perm[i]).bounds.centerY()/(float)height; }
        ox/=PLOT_COUNT; oy/=PLOT_COUNT; nx/=PLOT_COUNT; ny/=PLOT_COUNT;
        double a=0,b=0,den=0;
        for(int i=0;i<PLOT_COUNT;i++) {
            double x=old.get(i).x-ox,y=old.get(i).y-oy;
            double X=now.get(perm[i]).bounds.centerX()/(double)width-nx;
            double Y=now.get(perm[i]).bounds.centerY()/(double)height-ny;
            a+=x*X+y*Y; b+=x*Y-y*X; den+=x*x+y*y;
        }
        if(den<1e-6)return null;
        float scale=(float)(Math.sqrt(a*a+b*b)/den);
        double c=a/Math.max(1e-9,Math.sqrt(a*a+b*b));
        double sn=b/Math.max(1e-9,Math.sqrt(a*a+b*b));
        double sum=0;
        for(int i=0;i<PLOT_COUNT;i++) {
            double x=old.get(i).x-ox,y=old.get(i).y-oy;
            double px=nx+scale*(c*x-sn*y), py=ny+scale*(sn*x+c*y);
            double tx=now.get(perm[i]).bounds.centerX()/(double)width;
            double ty=now.get(perm[i]).bounds.centerY()/(double)height;
            sum+=(px-tx)*(px-tx)+(py-ty)*(py-ty);
        }
        return new float[]{scale,(float)Math.sqrt(sum/PLOT_COUNT)};
    }

    private static boolean nextPermutation(int[] a) {
        int i=a.length-2; while(i>=0&&a[i]>=a[i+1])i--; if(i<0)return false;
        int j=a.length-1; while(a[j]<=a[i])j--; int t=a[i];a[i]=a[j];a[j]=t;
        for(int l=i+1,r=a.length-1;l<r;l++,r--){t=a[l];a[l]=a[r];a[r]=t;} return true;
    }

    public synchronized boolean isComplete(){return plots.size()==PLOT_COUNT;}
    public synchronized boolean isVerified(){return isComplete() && verifiedByGame;}
    /** Call only after an independent in-game plot identity check, never from color detection alone. */
    public synchronized boolean confirmFromGame(boolean fiveDistinctGamePrompts){
        if(!isComplete() || !fiveDistinctGamePrompts)return false; verifiedByGame=true; return true;
    }
    public synchronized List<Plot> snapshot(){return Collections.unmodifiableList(new ArrayList<>(plots));}
    public synchronized void clear(){plots.clear();verifiedByGame=false;}
    public synchronized boolean save(Context c) {
        if(!isVerified()) return false;
        SharedPreferences.Editor e=c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit();
        for(Plot p:plots)e.putString(KEY_PREFIX+p.slot,p.trackId+","+p.x+","+p.y+","+p.visualState.name());
        return e.commit();
    }
    public synchronized boolean load(Context c) {
        SharedPreferences p=c.getSharedPreferences(PREF,Context.MODE_PRIVATE); ArrayList<Plot> loaded=new ArrayList<>();
        for(int i=1;i<=PLOT_COUNT;i++) {
            String v=p.getString(KEY_PREFIX+i,null); if(v==null)return false;
            try {String[] a=v.split(","); if(a.length!=4)return false;
                int id=Integer.parseInt(a[0]); float x=Float.parseFloat(a[1]),y=Float.parseFloat(a[2]);
                FarmVision.VisualState s=FarmVision.VisualState.valueOf(a[3]);
                if(id<=0||x<0||x>1||y<0||y>1)return false; loaded.add(new Plot(i,id,x,y,s));
            } catch(Exception ex){return false;}
        }
        // Loading a saved visual map is never proof that the same field/camera is active.
        // Require fresh observations and a fresh in-game confirmation after process restart.
        plots.clear();plots.addAll(loaded);verifiedByGame=false;return true;
    }
}
