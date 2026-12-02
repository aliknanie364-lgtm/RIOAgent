package com.rioagent.app;

/**
 * Conservative, image-only candidate detector for the circular movement pad.
 * It detects a visible ring; it does NOT claim to identify the player, action button,
 * or world coordinates. A candidate must persist across several frames before use.
 */
public final class FarmControlDetector {
    public static final class Candidate {
        public final float x, y, radius, confidence;
        Candidate(float x,float y,float radius,float confidence) {
            this.x=x; this.y=y; this.radius=radius; this.confidence=confidence;
        }
    }
    public static final class StableCandidate {
        public final float x,y,radius,confidence;
        public final boolean stable;
        StableCandidate(float x,float y,float r,float c,boolean s){this.x=x;this.y=y;radius=r;confidence=c;stable=s;}
    }
    private static final float[] COS=new float[32], SIN=new float[32];
    static { for(int k=0;k<32;k++){double a=2.0*Math.PI*k/32.0;COS[k]=(float)Math.cos(a);SIN[k]=(float)Math.sin(a);} }
    private FarmControlDetector() {}

    public static Candidate detect(int[] pixels,int width,int height) {
        if(pixels==null||width<320||height<180||(long)width*height>pixels.length||height>width)return null;
        Candidate best=null; float bestScore=0f;
        int minX=Math.max(2,(int)(width*.035f)),maxX=(int)(width*.34f);
        int minY=(int)(height*.48f),maxY=(int)(height*.97f);
        int minR=Math.max(12,(int)(width*.025f)),maxR=Math.max(minR+1,(int)(width*.105f));
        for(int cy=minY;cy<=maxY;cy+=8) for(int cx=minX;cx<=maxX;cx+=8) {
            for(int radius=minR;radius<=maxR;radius+=4) {
                float edge=0f; int support=0;
                for(int k=0;k<32;k++) {
                    float cs=COS[k],sn=SIN[k];
                    int x=cx+(int)Math.round(cs*radius);
                    int y=cy+(int)Math.round(sn*radius);
                    int ix=cx+(int)Math.round(cs*radius*.72f);
                    int iy=cy+(int)Math.round(sn*radius*.72f);
                    int ox=cx+(int)Math.round(cs*radius*1.28f);
                    int oy=cy+(int)Math.round(sn*radius*1.28f);
                    if(!inside(x,y,width,height)||!inside(ix,iy,width,height)||!inside(ox,oy,width,height)) continue;
                    int ring=luma(pixels[y*width+x]),inner=luma(pixels[iy*width+ix]),outer=luma(pixels[oy*width+ox]);
                    float contrast=Math.abs(ring-(inner+outer)*.5f);
                    edge+=Math.min(100f,contrast);
                    if(contrast>=13f)support++;
                }
                float supportRatio=support/32f;
                float mean=edge/32f;
                float score=supportRatio*(float)Math.min(1.0,mean/38.0);
                if(score>bestScore){bestScore=score;best=new Candidate(cx/(float)width,cy/(float)height,radius/(float)width,Math.min(.95f,score));}
            }
        }
        return best!=null&&best.confidence>=.52f?best:null;
    }

    public static final class Stabilizer {
        private Candidate previous;
        private int hits;
        public synchronized StableCandidate update(Candidate c) {
            if(c==null){previous=null;hits=0;return null;}
            if(previous!=null&&Math.abs(previous.x-c.x)<.025f&&Math.abs(previous.y-c.y)<.025f
                    &&Math.abs(previous.radius-c.radius)<.018f) hits++;
            else hits=1;
            previous=c;
            return new StableCandidate(c.x,c.y,c.radius,c.confidence,hits>=3);
        }
        public synchronized void reset(){previous=null;hits=0;}
    }
    private static boolean inside(int x,int y,int w,int h){return x>=0&&x<w&&y>=0&&y<h;}
    private static int luma(int c){int r=(c>>>16)&255,g=(c>>>8)&255,b=c&255;return (r*30+g*59+b*11)/100;}
}
