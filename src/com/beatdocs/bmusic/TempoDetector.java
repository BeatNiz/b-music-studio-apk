package com.beatdocs.bmusic;

import java.util.Arrays;

/** Local beat tracker. Only onset times and strengths are retained, never the PCM. */
final class TempoDetector {
    private static final int SECTION = 600; // 10 ms windows
    private static final int LIMIT = 6000;
    private static final int BINS = 48;
    private final int[] times = new int[LIMIT / 5 + 2];
    private final double[] strengths = new double[times.length];
    private int window, clock, samples, previousLevel, events, sectionStart;
    private long energy;
    private Grid previous;
    Grid result;

    static final class Grid {
        final int bpm, origin;
        final boolean subdivisions;
        Grid(int bpm, int origin, boolean subdivisions) { this.bpm = bpm; this.origin = origin; this.subdivisions = subdivisions; }
    }

    boolean complete() { return result != null || window >= LIMIT; }

    void accept(short[] pcm, int frames, int channels, int rate) {
        int frame = 0;
        while (frame < frames && !complete()) {
            int count = Math.min(frames - frame, (rate - clock + 99) / 100);
            int end = (frame + count) * channels;
            for (int i = frame * channels; i < end; i += channels) {
                int magnitude = Math.abs((int)pcm[i]);
                if (channels == 2) magnitude = Math.max(magnitude, Math.abs((int)pcm[i + 1]));
                energy += magnitude;
            }
            frame += count;
            samples += count;
            clock += count * 100;
            if (clock < rate) continue;
            clock -= rate;
            int level = (int)(energy / samples);
            int rise = level - previousLevel;
            if (rise > 8) {
                if (events == 0 || window - times[events - 1] >= 5) {
                    times[events] = window;
                    strengths[events++] = rise;
                } else if (rise > strengths[events - 1]) {
                    times[events - 1] = window;
                    strengths[events - 1] = rise;
                }
            }
            previousLevel = level;
            samples = 0;
            energy = 0;
            if (++window % SECTION == 0) checkSection();
        }
    }

    private static boolean agreesAt(Grid left, Grid right, int window) {
        if (left == null || right == null || Math.abs(left.bpm - right.bpm) > 2) return false;
        double time = window * 10.0;
        double cycles = (time-left.origin)*left.bpm/60000 - (time-right.origin)*right.bpm/60000;
        if (left.subdivisions && right.subdivisions) cycles -= Math.rint(2*cycles)/2;
        return Math.abs(cycles-Math.rint(cycles))*60000/left.bpm <= 65;
    }

    private void checkSection() {
        Grid current = fit(sectionStart, window);
        if (agreesAt(previous, current, sectionStart)) {
            Grid joint = fit(sectionStart - SECTION, window);
            if (joint != null && Math.abs(joint.bpm - current.bpm) <= 2 &&
                    Math.abs(joint.bpm - previous.bpm) <= 2) result = joint;
        }
        previous = current;
        sectionStart = window;
    }

    void finish() {
        if (result != null || window < 400) return;
        // Short songs can end before two full analysis sections are available.
        if (window < 2 * SECTION) result = fit(0, window);
        else if (window - sectionStart >= 400 && previous != null) {
            Grid tail = fit(sectionStart, window);
            if (agreesAt(previous, tail, sectionStart)) {
                Grid joint = fit(sectionStart - SECTION, window);
                if (joint != null && Math.abs(joint.bpm - tail.bpm) <= 2) result = joint;
            }
        }
    }

    private Grid fit(int start, int end) {
        int first = 0, last = events;
        while (first < last && times[first] < start) first++;
        while (last > first && times[last - 1] >= end) last--;
        if (last - first < 4 || times[last - 1] - times[first] < 300) return null;
        double peak = 0;
        for (int i = first; i < last; i++) peak = Math.max(peak, strengths[i]);
        double[] histogram = new double[BINS];
        double best = 0;
        Grid grid = null;
        boolean[] regular = new boolean[241];
        for (int bpm = 240; bpm >= 35; bpm--) {
            Arrays.fill(histogram, 0);
            double period = 6000.0 / bpm;
            double total = 0;
            for (int i = first; i < last; i++) {
                double weight = Math.min(strengths[i], peak * .7);
                int bin = (int)Math.round(times[i] * (BINS / period)) % BINS;
                histogram[bin] += weight;
                total += weight;
            }
            int center = 0;
            double mass = 0;
            for (int bin = 0; bin < BINS; bin++) {
                double score = histogram[bin] + .75 * (histogram[(bin+1)%BINS] + histogram[(bin+BINS-1)%BINS])
                    + .35 * (histogram[(bin+2)%BINS] + histogram[(bin+BINS-2)%BINS]);
                if (score > mass) { mass = score; center = bin; }
            }
            if (mass < total * .38) continue;
            double phase = center * period / BINS, error = 0, matched = 0;
            int occupied = 0, lastBeat = Integer.MIN_VALUE;
            for (int i = first; i < last; i++) {
                int beat = (int)Math.round((times[i] - phase) / period);
                double delta = times[i] - phase - beat * period;
                if (Math.abs(delta) > Math.min(4, period * .10)) continue;
                double weight = Math.min(strengths[i], peak * .7);
                error += weight * delta;
                matched += weight;
                if (beat != lastBeat) { occupied++; lastBeat = beat; }
            }
            double expected = 1 + (times[last-1] - times[first]) / period;
            if (occupied < 4 || occupied < .62 * expected || matched == 0) continue;
            // Logistic confidence gate from tools/train_tempo_confidence.py.
            double confidence = -12.3690 + 12.2015 * mass / total
                    + 1.9746 * occupied / expected + 10.0821 * matched / total;
            regular[bpm] = confidence >= 0;
            // Even eighth notes can support two equally clear phases of a quarter-note grid.
            boolean subdivisions = bpm <= 120 && regular[bpm*2];
            if (!regular[bpm] && !subdivisions) continue;
            double score = mass / total * Math.sqrt(occupied / expected) / Math.sqrt(bpm);
            // At very rapid subdivisions a slower quarter-note interpretation is common.
            if (bpm > 175) score *= .63;
            if (score > best) {
                best = score;
                double origin = (phase + error / matched + period) % period;
                if (subdivisions && matched / total < .58) {
                    // Nearly equal eighth notes leave two possible phases. Use the
                    // earliest strong attack to make the choice stable across encodings.
                    int initial = 0;
                    while (initial < last && strengths[initial] < .45 * peak) initial++;
                    if (initial < last) {
                        double cycles = (times[initial] - origin) / period;
                        if (Math.abs(cycles - Math.rint(cycles)) > .42) origin = (origin + period / 2) % period;
                    }
                }
                grid = new Grid(bpm, (int)Math.round(origin * 10), subdivisions);
            }
        }
        return grid;
    }
}
