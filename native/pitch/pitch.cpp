#include <jni.h>
#include <cmath>
#include <memory>
#include <vector>
#include "signalsmith-stretch.h"
#include "voiced-envelope.h"

namespace {
constexpr int chunk = 512;
struct Pitch {
    signalsmith::stretch::SignalsmithStretch<float> dsp;
    int channels, sampleRate;
    bool descending;
    VoicedEnvelope envelope;
    jshort packed[chunk * 4 * 2];
    float in[2][chunk], out[2][chunk * 4];
    Pitch(int hz, int ch, double shift) : channels(ch), sampleRate(hz), descending(shift<0), envelope(hz) {
        dsp.presetDefault(ch, hz);
        dsp.setTransposeSemitones(float(shift));
        // Keep the broad vocal resonances in place in mixed musical material.
        dsp.setFormantFactor(1.f, true);
        dsp.setFormantBase(0); // Estimate the fundamental from the current material.
    }
};
}
extern "C" JNIEXPORT jlong JNICALL
Java_com_beatdocs_bmusic_NaturalPitch_create(JNIEnv *env, jclass, jint rate, jint channels, jdouble shift, jintArray latency) {
    try {
        auto p = std::make_unique<Pitch>(rate, channels, shift);
        jint sizes[] = {p->dsp.inputLatency(), p->dsp.outputLatency()};
        env->SetIntArrayRegion(latency, 0, 2, sizes);
        return reinterpret_cast<jlong>(p.release());
    } catch (...) { return 0; }
}
extern "C" JNIEXPORT void JNICALL
Java_com_beatdocs_bmusic_NaturalPitch_render(JNIEnv *env, jclass, jlong handle, jshortArray input,
        jint offset, jint frames, jshortArray output, jint count) {
    auto &p = *reinterpret_cast<Pitch *>(handle);
    env->GetShortArrayRegion(input, offset, frames*p.channels, p.packed);
    for (int i=0;i<frames;++i) for (int c=0;c<p.channels;++c)
        p.in[c][i] = p.packed[i*p.channels+c]*(1.f/32768);
    if (p.descending) {
        int lane = 0;
        if (p.channels == 2) {
            float left = 0, right = 0;
            for (int i=0; i<frames; ++i) {
                left += p.in[0][i]*p.in[0][i];
                right += p.in[1][i]*p.in[1][i];
            }
            if (right > 4*left) lane = 1;
        }
        p.dsp.setFormantBase(p.envelope.update(p.in[lane],frames)/p.sampleRate);
    }
    p.dsp.process(p.in, frames, p.out, count);
    for (int i=0;i<count;++i) for (int c=0;c<p.channels;++c) {
        float v = std::max(-32768.f, std::min(32767.f,p.out[c][i]*32768));
        p.packed[i*p.channels+c] = static_cast<jshort>(std::lrint(v));
    }
    env->SetShortArrayRegion(output, 0, count*p.channels, p.packed);
}
extern "C" JNIEXPORT void JNICALL
Java_com_beatdocs_bmusic_NaturalPitch_destroy(JNIEnv *, jclass, jlong handle) {
    delete reinterpret_cast<Pitch *>(handle);
}
