#pragma once
#include <algorithm>
#include <array>
#include <cmath>

// Estimate periodicity from a short, decimated window. A stable harmonic
// source permits a finer envelope when transposing down. No lookahead.
class VoicedEnvelope {
    static constexpr int window = 320, hop = 96;
    const int stride;
    const float rate;
    std::array<float, window> history{};
    int next = 0, filled = 0, pending = 0, tick = 0, misses = 0;
    float sum = 0, bandwidth = 0;
    void estimate() {
        const int first = std::max(2, int(rate / 450));
        const int last = int(std::ceil(rate / 65));
        std::array<float, 96> similarity{};
        const int span = window - last;
        for (int lag = first; lag <= last; ++lag) {
            float dot = 0, energy = 0;
            for (int i = 0; i < span; ++i) {
                float a = history[(next + last + i) % window];
                float b = history[(next + last + i - lag) % window];
                dot += a*b;
                energy += a*a + b*b;
            }
            similarity[lag] = energy > 0.00001f ? 2*dot/energy : 0;
        }
        float best = *std::max_element(similarity.begin()+first, similarity.begin()+last+1);
        if (best > .84f) {
            for (int lag = first+1; lag < last; ++lag) {
                if (similarity[lag] >= best-.025f && similarity[lag] > similarity[lag-1]
                    && similarity[lag] >= similarity[lag+1]) {
                    // Resolve the broad resonances without following individual partials.
                    // Wider harmonic spacing and a less periodic frame need a broader envelope.
                    float uncertainty = std::clamp((1.f-best)/.12f,0.f,1.f);
                    float fundamental = rate/lag;
                    float sparse = std::clamp((fundamental-145.f)/100.f,0.f,1.f);
                    float hz = std::clamp(fundamental*(1.f/3+.5f*uncertainty*sparse),45.f,200.f);
                    bandwidth = bandwidth > 0 ? bandwidth + .30f*(hz-bandwidth) : hz;
                    misses = 0;
                    return;
                }
            }
        }
        if (++misses >= 3) { bandwidth = 0; misses = 3; }
    }
public:
    explicit VoicedEnvelope(int hz) : stride((hz+4999)/5000), rate(float(hz)/stride) {}
    float update(const float *input, int samples) {
        for (int i = 0; i < samples; ++i) {
            sum += input[i];
            if (++pending != stride) continue;
            history[next] = sum/stride;
            next = (next+1)%window;
            filled = std::min(window, filled+1);
            sum = 0; pending = 0;
            if (++tick == hop) { tick = 0; if (filled == window) estimate(); }
        }
        return bandwidth;
    }
};
