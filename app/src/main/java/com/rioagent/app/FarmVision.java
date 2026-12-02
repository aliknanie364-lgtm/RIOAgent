package com.rioagent.app;

import android.graphics.Bitmap;
import android.graphics.Rect;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Frame-level visual analysis for possible foliage regions and the red interaction marker.
 * Color cues are not treated as proof of crop identity, needs, maturity, or action success.
 */
public final class FarmVision {
    private FarmVision() {}

    public static final class Marker {
        public final Rect bounds;
        public final int pixels;
        public final float confidence;
        Marker(Rect bounds, int pixels, float confidence) {
            this.bounds = bounds; this.pixels = pixels; this.confidence = confidence;
        }
    }

    public enum VisualState { GREEN_DOMINANT, YELLOWING, BROWN_OR_DRY, MIXED_UNKNOWN }

    /** A visual plant-like region. State is a color cue, not a confirmed game action/state. */
    public static final class PlantCandidate {
        public final Rect bounds;
        public final int greenPercent, yellowPercent, brownPercent;
        public final VisualState state;
        public final float confidence;
        PlantCandidate(Rect bounds, int green, int yellow, int brown, VisualState state, float confidence) {
            this.bounds = bounds; this.greenPercent = green; this.yellowPercent = yellow;
            this.brownPercent = brown; this.state = state; this.confidence = confidence;
        }
    }

    /**
     * Finds up to five separated plant-like color components in the gameplay area.
     * Green, yellow and brown vegetation-like pixels are included so a yellow/brown
     * candidate is not lost merely because it no longer contains green pixels.
     * This remains a heuristic detector: soil, trees, UI art and shadows can be false positives.
     */
    public static List<PlantCandidate> findPlantCandidates(Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled()) return Collections.emptyList();
        final int w = bitmap.getWidth(), h = bitmap.getHeight(), step = 3;
        if (w < 320 || h < 180) return Collections.emptyList();
        final int x0 = (int)(w * 0.24f), x1 = (int)(w * 0.97f);
        final int y0 = (int)(h * 0.18f), y1 = (int)(h * 0.88f);
        final int gw = Math.max(1, (x1 - x0) / step), gh = Math.max(1, (y1 - y0) / step);
        boolean[] plantMask = new boolean[gw * gh];
        int[] row = new int[x1 - x0];
        for (int gy = 0; gy < gh; gy++) {
            int y = Math.min(h - 1, y0 + gy * step);
            bitmap.getPixels(row, 0, row.length, x0, y, row.length, 1);
            for (int gx = 0; gx < gw; gx++) {
                int c = row[Math.min(row.length - 1, gx * step)];
                int r = (c >>> 16) & 255, g = (c >>> 8) & 255, b = c & 255;
                plantMask[gy * gw + gx] = isPlantLikeColor(r, g, b);
            }
        }
        boolean[] seen = new boolean[plantMask.length];
        int[] queue = new int[plantMask.length];
        ArrayList<PlantCandidate> found = new ArrayList<>();
        for (int seed = 0; seed < plantMask.length; seed++) {
            if (!plantMask[seed] || seen[seed]) continue;
            int head = 0, tail = 0, minX = gw, minY = gh, maxX = -1, maxY = -1;
            queue[tail++] = seed; seen[seed] = true;
            while (head < tail) {
                int at = queue[head++], x = at % gw, y = at / gw;
                minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dy == 0) continue;
                    int nx = x + dx, ny = y + dy;
                    if (nx < 0 || nx >= gw || ny < 0 || ny >= gh) continue;
                    int ni = ny * gw + nx;
                    if (plantMask[ni] && !seen[ni]) { seen[ni] = true; queue[tail++] = ni; }
                }
            }
            int bw = maxX - minX + 1, bh = maxY - minY + 1;
            float aspect = bw / (float)Math.max(1, bh);
            if (tail < 9 || bw < 4 || bh < 4 || bw > gw * 0.30f || bh > gh * 0.42f
                    || aspect < 0.28f || aspect > 2.8f) continue;
            int px0 = Math.max(0, x0 + minX * step), py0 = Math.max(0, y0 + minY * step);
            int px1 = Math.min(w, x0 + (maxX + 1) * step), py1 = Math.min(h, y0 + (maxY + 1) * step);
            int green = 0, yellow = 0, brown = 0, sampled = 0;
            int[] patch = new int[Math.max(1, px1 - px0)];
            for (int yy = py0; yy < py1; yy += step) {
                bitmap.getPixels(patch, 0, patch.length, px0, yy, patch.length, 1);
                for (int xx = 0; xx < patch.length; xx += step) {
                    int c = patch[xx], r = (c >>> 16) & 255, g = (c >>> 8) & 255, b = c & 255;
                    sampled++;
                    if (isGreen(r, g, b)) green++;
                    else if (isYellow(r, g, b)) yellow++;
                    else if (isBrown(r, g, b)) brown++;
                }
            }
            if (sampled == 0) continue;
            int gp = green * 100 / sampled, yp = yellow * 100 / sampled, bp = brown * 100 / sampled;
            VisualState state = gp >= 38 ? VisualState.GREEN_DOMINANT
                    : yp >= 22 ? VisualState.YELLOWING
                    : bp >= 22 ? VisualState.BROWN_OR_DRY : VisualState.MIXED_UNKNOWN;
            // Heuristic quality score, not a calibrated probability.
            float fill = tail / (float)Math.max(1, bw * bh);
            float dominant = Math.max(gp, Math.max(yp, bp));
            float confidence = Math.min(0.88f, 0.25f + fill * 0.30f + dominant / 300f
                    + Math.min(0.10f, Math.min(bw, bh) / 180f));
            found.add(new PlantCandidate(new Rect(px0, py0, px1, py1), gp, yp, bp, state, confidence));
        }
        found.sort((a, b) -> Integer.compare(b.bounds.width() * b.bounds.height(), a.bounds.width() * a.bounds.height()));
        ArrayList<PlantCandidate> separated = new ArrayList<>();
        for (PlantCandidate c : found) {
            boolean overlaps = false;
            for (PlantCandidate kept : separated) {
                Rect intersection = new Rect(c.bounds);
                if (intersection.intersect(kept.bounds) && intersection.width() * intersection.height()
                        > Math.min(c.bounds.width()*c.bounds.height(), kept.bounds.width()*kept.bounds.height()) * 0.55f) {
                    overlaps = true; break;
                }
            }
            if (!overlaps) separated.add(c);
            if (separated.size() == 5) break;
        }
        return separated;
    }

    private static boolean isGreen(int r, int g, int b) {
        return g >= 48 && g > r * 1.16f && g > b * 1.07f && g - Math.max(r, b) >= 12;
    }
    private static boolean isYellow(int r, int g, int b) {
        return r >= 92 && g >= 78 && r > b * 1.28f && g > b * 1.20f
                && Math.abs(r - g) <= 95 && Math.max(r, g) - b >= 28;
    }
    private static boolean isBrown(int r, int g, int b) {
        return r >= 58 && r > g * 1.10f && g > b * 1.06f
                && r - b >= 24 && g - b >= 10;
    }
    private static boolean isPlantLikeColor(int r, int g, int b) {
        return isGreen(r, g, b) || isYellow(r, g, b) || isBrown(r, g, b);
    }

    /** Detects saturated red marker pixels in the gameplay area, ignoring HUD edges. */
    public static Marker findRedMarker(Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled()) return null;
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        if (w < 320 || h < 180) return null;
        int x0 = (int)(w * 0.40f), x1 = (int)(w * 0.94f);
        int y0 = (int)(h * 0.18f), y1 = (int)(h * 0.84f);
        int gw = (x1 - x0 + 1) / 2, gh = (y1 - y0 + 1) / 2;
        boolean[] red = new boolean[gw * gh];
        int[] row = new int[x1 - x0];
        for (int gy = 0; gy < gh; gy++) {
            int y = y0 + gy * 2;
            bitmap.getPixels(row, 0, row.length, x0, y, row.length, 1);
            for (int gx = 0; gx < gw; gx++) {
                int c = row[gx * 2];
                int r = (c >>> 16) & 255, g = (c >>> 8) & 255, b = c & 255;
                red[gy * gw + gx] = r >= 145 && r > g * 1.55f && r > b * 1.45f && g < 125 && b < 125;
            }
        }
        boolean[] seen = new boolean[red.length];
        int[] queue = new int[red.length];
        int bestCount = 0, bestMinX = 0, bestMinY = 0, bestMaxX = 0, bestMaxY = 0;
        for (int seed = 0; seed < red.length; seed++) {
            if (!red[seed] || seen[seed]) continue;
            int head = 0, tail = 0, minX = gw, minY = gh, maxX = -1, maxY = -1;
            queue[tail++] = seed; seen[seed] = true;
            while (head < tail) {
                int at = queue[head++], x = at % gw, y = at / gw;
                if (x < minX) minX = x; if (x > maxX) maxX = x;
                if (y < minY) minY = y; if (y > maxY) maxY = y;
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dy == 0) continue;
                    int nx = x + dx, ny = y + dy;
                    if (nx < 0 || nx >= gw || ny < 0 || ny >= gh) continue;
                    int ni = ny * gw + nx;
                    if (red[ni] && !seen[ni]) { seen[ni] = true; queue[tail++] = ni; }
                }
            }
            if (tail > bestCount) {
                bestCount = tail; bestMinX = minX; bestMinY = minY;
                bestMaxX = maxX; bestMaxY = maxY;
            }
        }
        if (bestCount < 500) return null;
        int bw = (bestMaxX - bestMinX + 1) * 2, bh = (bestMaxY - bestMinY + 1) * 2;
        float aspect = (float) bw / Math.max(1, bh);
        if (bw < w * 0.045f || bh < h * 0.10f || aspect < 0.35f || aspect > 2.2f) return null;
        float density = bestCount / (float)Math.max(1, ((bestMaxX-bestMinX+1)*(bestMaxY-bestMinY+1)));
        float confidence = Math.min(0.99f, 0.60f + Math.min(0.35f, density * 0.45f));
        Rect bounds = new Rect(x0 + bestMinX * 2, y0 + bestMinY * 2,
                Math.min(w, x0 + (bestMaxX + 1) * 2), Math.min(h, y0 + (bestMaxY + 1) * 2));
        return new Marker(bounds, bestCount, confidence);
    }
}
