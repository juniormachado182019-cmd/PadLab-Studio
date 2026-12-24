#include "PadLabAudioEngine.h"

#include <android/log.h>
#include <algorithm>
#include <cmath>
#include <cstring>
#include <fstream>

#define LOG_TAG "PadLabAudio"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static constexpr float kPi = 3.14159265358979323846f;
static constexpr float kTwoPi = 6.28318530717958647692f;
static constexpr int kMaxFrames = 4096;

static inline float fastRand(uint32_t& state) {
    state ^= state << 13;
    state ^= state >> 17;
    state ^= state << 5;
    return (static_cast<float>(state & 0x00FFFFFFu) / 8388608.0f) - 1.0f;
}

static inline float midiToHz(float midi) {
    return 440.0f * std::pow(2.0f, (midi - 69.0f) / 12.0f);
}

// ============================================================
// BiquadFilter (8-Band Peaking EQ)
// ============================================================
void BiquadFilter::setPeakingEQ(float sampleRate, float freq, float Q, float gainDb) {
    float A = std::pow(10.0f, gainDb / 40.0f);
    float w0 = kTwoPi * std::clamp(freq, 20.0f, sampleRate * 0.45f) / sampleRate;
    float alpha = std::sin(w0) / (2.0f * Q);
    float cosw = std::cos(w0);

    float b0_ = 1.0f + alpha * A;
    float b1_ = -2.0f * cosw;
    float b2_ = 1.0f - alpha * A;
    float a0_ = 1.0f + alpha / A;
    float a1_ = -2.0f * cosw;
    float a2_ = 1.0f - alpha / A;

    b0 = b0_ / a0_;
    b1 = b1_ / a0_;
    b2 = b2_ / a0_;
    a1 = a1_ / a0_;
    a2 = a2_ / a0_;
}

void BiquadFilter::process(float& l, float& r) {
    float outL = b0 * l + z1L;
    z1L = b1 * l - a1 * outL + z2L;
    z2L = b2 * l - a2 * outL;
    l = outL;

    float outR = b0 * r + z1R;
    z1R = b1 * r - a1 * outR + z2R;
    z2R = b2 * r - a2 * outR;
    r = outR;
}

void BiquadFilter::reset() {
    z1L = z2L = z1R = z2R = 0.0f;
}

// ============================================================
// StereoReverb (Freeverb-style algorithmic reverb)
// ============================================================
void StereoReverb::init(float sr) {
    const float scale = sr / 44100.0f;
    const int combBase[kNumCombs] = {1116, 1188, 1277, 1356};
    const int apBase[kNumAllpass] = {556, 441};
    for (int i = 0; i < kNumCombs; ++i) {
        combL[i].assign(static_cast<size_t>(combBase[i] * scale), 0.0f);
        combR[i].assign(static_cast<size_t>((combBase[i] + 23) * scale), 0.0f);
        combIdxL[i] = combIdxR[i] = 0;
        combStoreL[i] = combStoreR[i] = 0.0f;
    }
    for (int i = 0; i < kNumAllpass; ++i) {
        apL[i].assign(static_cast<size_t>(apBase[i] * scale), 0.0f);
        apR[i].assign(static_cast<size_t>((apBase[i] + 23) * scale), 0.0f);
        apIdxL[i] = apIdxR[i] = 0;
    }
}

void StereoReverb::setParams(float rs, float d, float w) {
    roomSize = std::clamp(rs, 0.1f, 0.96f);
    damp = std::clamp(d, 0.05f, 0.95f);
    wet = std::clamp(w, 0.0f, 1.0f);
}

void StereoReverb::clear() {
    for (int i = 0; i < kNumCombs; ++i) {
        std::fill(combL[i].begin(), combL[i].end(), 0.0f);
        std::fill(combR[i].begin(), combR[i].end(), 0.0f);
        combStoreL[i] = combStoreR[i] = 0.0f;
    }
    for (int i = 0; i < kNumAllpass; ++i) {
        std::fill(apL[i].begin(), apL[i].end(), 0.0f);
        std::fill(apR[i].begin(), apR[i].end(), 0.0f);
    }
}

void StereoReverb::process(float& l, float& r) {
    if (wet < 0.001f || combL[0].empty()) return;
    const float input = (l + r) * 0.022f;
    float outL = 0.0f, outR = 0.0f;
    const float fb = 0.28f + roomSize * 0.68f;
    const float d1 = damp;
    const float d2 = 1.0f - d1;

    for (int i = 0; i < kNumCombs; ++i) {
        float yL = combL[i][combIdxL[i]];
        combStoreL[i] = yL * d2 + combStoreL[i] * d1;
        combL[i][combIdxL[i]] = input + combStoreL[i] * fb;
        if (++combIdxL[i] >= static_cast<int>(combL[i].size())) combIdxL[i] = 0;
        outL += yL;

        float yR = combR[i][combIdxR[i]];
        combStoreR[i] = yR * d2 + combStoreR[i] * d1;
        combR[i][combIdxR[i]] = input + combStoreR[i] * fb;
        if (++combIdxR[i] >= static_cast<int>(combR[i].size())) combIdxR[i] = 0;
        outR += yR;
    }

    for (int i = 0; i < kNumAllpass; ++i) {
        float bL = apL[i][apIdxL[i]];
        float xL = outL;
        outL = -xL + bL;
        apL[i][apIdxL[i]] = xL + bL * 0.5f;
        if (++apIdxL[i] >= static_cast<int>(apL[i].size())) apIdxL[i] = 0;

        float bR = apR[i][apIdxR[i]];
        float xR = outR;
        outR = -xR + bR;
        apR[i][apIdxR[i]] = xR + bR * 0.5f;
        if (++apIdxR[i] >= static_cast<int>(apR[i].size())) apIdxR[i] = 0;
    }

    l = l * (1.0f - wet * 0.25f) + outL * wet * 1.4f;
    r = r * (1.0f - wet * 0.25f) + outR * wet * 1.4f;
}

// ============================================================
// StereoDelay (Ping-Pong Stereo Delay)
// ============================================================
void StereoDelay::init(float sr) {
    sampleRate = sr;
    size_t maxLen = static_cast<size_t>(sr * 2.1f);
    bufL.assign(maxLen, 0.0f);
    bufR.assign(maxLen, 0.0f);
    writePos = 0;
    delaySamples = static_cast<int>(sr * 0.375f);
}

void StereoDelay::setParams(float sec, float fb, float m) {
    int maxLen = static_cast<int>(bufL.size());
    if (maxLen <= 1) return;
    delaySamples = std::clamp(static_cast<int>(sec * sampleRate), 64, maxLen - 2);
    feedback = std::clamp(fb, 0.0f, 0.85f);
    mix = std::clamp(m, 0.0f, 1.0f);
}

void StereoDelay::clear() {
    std::fill(bufL.begin(), bufL.end(), 0.0f);
    std::fill(bufR.begin(), bufR.end(), 0.0f);
}

void StereoDelay::process(float& l, float& r) {
    if (mix < 0.001f || bufL.empty()) return;
    int sz = static_cast<int>(bufL.size());
    int readPos = writePos - delaySamples;
    if (readPos < 0) readPos += sz;

    float dL = bufL[readPos];
    float dR = bufR[readPos];

    // Ping-pong cross-feedback with gentle damping
    bufL[writePos] = l + dR * feedback;
    bufR[writePos] = r + dL * feedback;
    if (++writePos >= sz) writePos = 0;

    l += dL * mix * 0.7f;
    r += dR * mix * 0.7f;
}

// ============================================================
// StereoChorus
// ============================================================
void StereoChorus::init(float sr) {
    sampleRate = sr;
    size_t sz = static_cast<size_t>(sr * 0.06f);
    bufL.assign(sz, 0.0f);
    bufR.assign(sz, 0.0f);
    writePos = 0;
    phase = 0.0f;
}

void StereoChorus::setParams(float d, float r, float m) {
    depth = std::clamp(d, 0.0f, 1.0f);
    rate = std::clamp(r, 0.05f, 5.0f);
    mix = std::clamp(m, 0.0f, 1.0f);
}

void StereoChorus::clear() {
    std::fill(bufL.begin(), bufL.end(), 0.0f);
    std::fill(bufR.begin(), bufR.end(), 0.0f);
}

void StereoChorus::process(float& l, float& r) {
    if (mix < 0.001f || bufL.empty()) return;
    int sz = static_cast<int>(bufL.size());
    bufL[writePos] = l;
    bufR[writePos] = r;

    float lfoL = 0.5f + 0.5f * std::sin(phase);
    float lfoR = 0.5f + 0.5f * std::sin(phase + kPi * 0.5f);
    phase += kTwoPi * rate / sampleRate;
    if (phase >= kTwoPi) phase -= kTwoPi;

    float delL = (0.007f + 0.010f * depth * lfoL) * sampleRate;
    float delR = (0.008f + 0.010f * depth * lfoR) * sampleRate;

    auto readInterp = [&](const std::vector<float>& b, float delay) -> float {
        float rp = static_cast<float>(writePos) - delay;
        while (rp < 0.0f) rp += static_cast<float>(sz);
        int i0 = static_cast<int>(rp) % sz;
        int i1 = (i0 + 1) % sz;
        float frac = rp - std::floor(rp);
        return b[i0] * (1.0f - frac) + b[i1] * frac;
    };

    float wL = readInterp(bufL, delL);
    float wR = readInterp(bufR, delR);
    if (++writePos >= sz) writePos = 0;

    l = l * (1.0f - mix * 0.4f) + wL * mix * 0.7f;
    r = r * (1.0f - mix * 0.4f) + wR * mix * 0.7f;
}

// ============================================================
// AAudio C callbacks
// ============================================================
static aaudio_data_callback_result_t sDataCallback(
    AAudioStream* /*stream*/, void* userData, void* audioData, int32_t numFrames) {
    return static_cast<PadLabAudioEngine*>(userData)->onAudioReady(
        static_cast<float*>(audioData), numFrames);
}

static void sErrorCallback(
    AAudioStream* /*stream*/, void* userData, aaudio_result_t error) {
    static_cast<PadLabAudioEngine*>(userData)->onAudioError(error);
}

// ============================================================
// PadLabAudioEngine Singleton
// ============================================================
PadLabAudioEngine& PadLabAudioEngine::instance() {
    static PadLabAudioEngine eng;
    return eng;
}

PadLabAudioEngine::~PadLabAudioEngine() {
    stop();
}

bool PadLabAudioEngine::start() {
    if (running.load()) return true;

    if (!drumParamsInit) {
        for (int i = 0; i < kMaxDrumPads; ++i) {
            drumPadVol[i] = 1.0f;
            drumPadPan[i] = 0.0f;
            drumPadPitch[i] = 0.0f;
        }
        for (int i = 0; i < 8; ++i) eqGains[i].store(0.0f);
        drumParamsInit = true;
    }

    // Open AAudio stream
    AAudioStreamBuilder* builder = nullptr;
    aaudio_result_t res = AAudio_createStreamBuilder(&builder);
    if (res != AAUDIO_OK || !builder) {
        LOGE("Failed to create AAudioStreamBuilder: %d", res);
        return false;
    }

    AAudioStreamBuilder_setDirection(builder, AAUDIO_DIRECTION_OUTPUT);
    AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_FLOAT);
    AAudioStreamBuilder_setChannelCount(builder, 2);
    AAudioStreamBuilder_setSampleRate(builder, 48000);
    AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setSharingMode(builder, AAUDIO_SHARING_MODE_SHARED);
#if __ANDROID_API__ >= 28
    AAudioStreamBuilder_setUsage(builder, AAUDIO_USAGE_MEDIA);
    AAudioStreamBuilder_setContentType(builder, AAUDIO_CONTENT_TYPE_MUSIC);
#endif
    AAudioStreamBuilder_setDataCallback(builder, sDataCallback, this);
    AAudioStreamBuilder_setErrorCallback(builder, sErrorCallback, this);

    res = AAudioStreamBuilder_openStream(builder, &stream);
    AAudioStreamBuilder_delete(builder);

    if (res != AAUDIO_OK || !stream) {
        LOGE("Failed to open AAudio stream: %d", res);
        return false;
    }

    int32_t actualSr = AAudioStream_getSampleRate(stream);
    int32_t burst = AAudioStream_getFramesPerBurst(stream);
    if (burst > 0) {
        AAudioStream_setBufferSizeInFrames(stream, burst * 2);
    }
    sampleRate.store(actualSr);
    LOGI("AAudio stream opened: sr=%d, burst=%d", actualSr, burst);

    // Pre-allocate scratch buffers
    fluidL.assign(kMaxFrames, 0.0f);
    fluidR.assign(kMaxFrames, 0.0f);
    padL.assign(kMaxFrames, 0.0f);
    padR.assign(kMaxFrames, 0.0f);
    drumL.assign(kMaxFrames, 0.0f);
    drumR.assign(kMaxFrames, 0.0f);
    clickBuf.assign(kMaxFrames, 0.0f);

    // Init DSP
    {
        std::lock_guard<std::mutex> lock(dspMutex);
        reverb.init(static_cast<float>(actualSr));
        reverb.setParams(0.76f, 0.35f, 0.24f);
        delay.init(static_cast<float>(actualSr));
        delay.setParams(0.375f, 0.35f, 0.0f);
        chorus.init(static_cast<float>(actualSr));
        chorus.setParams(0.45f, 0.35f, 0.10f);
        for (int i = 0; i < 8; ++i) {
            eqFilters[i].setPeakingEQ(static_cast<float>(actualSr), eqFreqs[i], 1.1f, eqGains[i].load());
            eqFilters[i].reset();
        }
    }

    // Init FluidSynth
    {
        std::lock_guard<std::recursive_mutex> lock(synthMutex);
        if (!fluidSettings) {
            fluidSettings = new_fluid_settings();
            fluid_settings_setnum(fluidSettings, "synth.sample-rate", static_cast<double>(actualSr));
            fluid_settings_setint(fluidSettings, "synth.polyphony", 192);
            fluid_settings_setnum(fluidSettings, "synth.gain", 0.55);
            fluid_settings_setint(fluidSettings, "synth.reverb.active", 1);
            fluid_settings_setint(fluidSettings, "synth.chorus.active", 1);
            fluid_settings_setnum(fluidSettings, "synth.reverb.room-size", 0.72);
            fluid_settings_setnum(fluidSettings, "synth.reverb.damp", 0.32);
            fluid_settings_setnum(fluidSettings, "synth.reverb.width", 0.85);
            fluid_settings_setnum(fluidSettings, "synth.reverb.level", 0.52);
            fluid_settings_setint(fluidSettings, "synth.chorus.nr", 3);
            fluid_settings_setnum(fluidSettings, "synth.chorus.level", 0.45);
            fluid_settings_setnum(fluidSettings, "synth.chorus.speed", 0.35);
            fluid_settings_setnum(fluidSettings, "synth.chorus.depth", 4.5);
            fluid_settings_setint(fluidSettings, "synth.midi-channels", 16);
            fluid_settings_setint(fluidSettings, "synth.cpu-cores", 1);
        }
        if (!synth) {
            synth = new_fluid_synth(fluidSettings);
        }
    }

    running.store(true);
    res = AAudioStream_requestStart(stream);
    if (res != AAUDIO_OK) {
        LOGE("Failed to start AAudio stream: %d", res);
        running.store(false);
        AAudioStream_close(stream);
        stream = nullptr;
        return false;
    }

    LOGI("PadLabAudioEngine started successfully!");
    return true;
}

void PadLabAudioEngine::stop() {
    running.store(false);
    if (stream) {
        AAudioStream_requestStop(stream);
        AAudioStream_close(stream);
        stream = nullptr;
    }
    std::lock_guard<std::recursive_mutex> lock(synthMutex);
    if (synth) {
        delete_fluid_synth(synth);
        synth = nullptr;
    }
    if (fluidSettings) {
        delete_fluid_settings(fluidSettings);
        fluidSettings = nullptr;
    }
}

void PadLabAudioEngine::onAudioError(aaudio_result_t error) {
    LOGE("AAudio error %d - stream may have disconnected", error);
}

// ============================================================
// FluidSynth API
// ============================================================
int PadLabAudioEngine::loadSoundFont(const std::string& path) {
    std::lock_guard<std::recursive_mutex> lock(synthMutex);
    if (!synth) return -1;
    int sfId = fluid_synth_sfload(synth, path.c_str(), 1);
    LOGI("Loaded SF2 '%s' -> id=%d", path.c_str(), sfId);
    return sfId;
}

bool PadLabAudioEngine::unloadSoundFont(int sfId) {
    std::lock_guard<std::recursive_mutex> lock(synthMutex);
    if (!synth || sfId < 0) return false;
    return fluid_synth_sfunload(synth, sfId, 1) == FLUID_OK;
}

std::vector<PresetInfo> PadLabAudioEngine::getPresetsForSoundFont(int sfId) {
    std::vector<PresetInfo> list;
    std::lock_guard<std::recursive_mutex> lock(synthMutex);
    if (!synth || sfId < 0) return list;
    fluid_sfont_t* sfont = fluid_synth_get_sfont_by_id(synth, sfId);
    if (!sfont) return list;

    fluid_sfont_iteration_start(sfont);
    fluid_preset_t* preset = nullptr;
    while ((preset = fluid_sfont_iteration_next(sfont)) != nullptr) {
        PresetInfo info;
        info.bank = fluid_preset_get_banknum(preset);
        info.program = fluid_preset_get_num(preset);
        const char* name = fluid_preset_get_name(preset);
        info.name = name ? name : "Preset";
        list.push_back(info);
    }
    return list;
}

void PadLabAudioEngine::selectProgram(int channel, int sfId, int bank, int program) {
    std::lock_guard<std::recursive_mutex> lock(synthMutex);
    if (!synth || sfId < 0) return;
    fluid_synth_program_select(synth, channel & 15, sfId, bank, program);
}

void PadLabAudioEngine::midiNoteOn(int channel, int note, int velocity) {
    if (!synth) return;
    std::lock_guard<std::recursive_mutex> lock(synthMutex);
    if (velocity <= 0) {
        fluid_synth_noteoff(synth, channel & 15, note & 127);
    } else {
        fluid_synth_noteon(synth, channel & 15, note & 127, std::clamp(velocity, 1, 127));
    }
}

void PadLabAudioEngine::midiNoteOff(int channel, int note) {
    if (!synth) return;
    std::lock_guard<std::recursive_mutex> lock(synthMutex);
    fluid_synth_noteoff(synth, channel & 15, note & 127);
}

void PadLabAudioEngine::midiCC(int channel, int cc, int value) {
    if (!synth) return;
    std::lock_guard<std::recursive_mutex> lock(synthMutex);
    fluid_synth_cc(synth, channel & 15, cc & 127, std::clamp(value, 0, 127));
}

void PadLabAudioEngine::midiPitchBend(int channel, int value14bit) {
    if (!synth) return;
    std::lock_guard<std::recursive_mutex> lock(synthMutex);
    fluid_synth_pitch_bend(synth, channel & 15, std::clamp(value14bit, 0, 16383));
}

void PadLabAudioEngine::allNotesOff() {
    if (synth) {
        std::lock_guard<std::recursive_mutex> lock(synthMutex);
        for (int ch = 0; ch < 16; ++ch) {
            fluid_synth_cc(synth, ch, 64, 0);   // Sustain off
            fluid_synth_all_notes_off(synth, ch);
            fluid_synth_all_sounds_off(synth, ch);
        }
    }
    padPlaying.store(false);
}

void PadLabAudioEngine::setFluidReverb(float room, float damp, float width, float level) {
    std::lock_guard<std::recursive_mutex> lock(synthMutex);
    if (!synth) return;
    fluid_synth_set_reverb_group_roomsize(synth, -1, std::clamp(room, 0.0f, 1.0f));
    fluid_synth_set_reverb_group_damp(synth, -1, std::clamp(damp, 0.0f, 1.0f));
    fluid_synth_set_reverb_group_width(synth, -1, std::clamp(width, 0.0f, 1.0f));
    fluid_synth_set_reverb_group_level(synth, -1, std::clamp(level, 0.0f, 1.0f));
}

void PadLabAudioEngine::setFluidChorus(int nr, float level, float speed, float depth) {
    std::lock_guard<std::recursive_mutex> lock(synthMutex);
    if (!synth) return;
    fluid_synth_set_chorus_group_nr(synth, -1, std::clamp(nr, 0, 16));
    fluid_synth_set_chorus_group_level(synth, -1, std::clamp(level, 0.0f, 2.0f));
    fluid_synth_set_chorus_group_speed(synth, -1, std::clamp(speed, 0.1f, 5.0f));
    fluid_synth_set_chorus_group_depth(synth, -1, std::clamp(depth, 0.0f, 21.0f));
}

void PadLabAudioEngine::setFluidGain(float gain) {
    std::lock_guard<std::recursive_mutex> lock(synthMutex);
    if (!synth) return;
    fluid_synth_set_gain(synth, std::clamp(gain, 0.0f, 2.5f));
}

int PadLabAudioEngine::getActiveVoices() {
    if (!synth) return 0;
    std::lock_guard<std::recursive_mutex> lock(synthMutex);
    return fluid_synth_get_active_voice_count(synth);
}

// ============================================================
// Infinite Worship Pads (Crossfading Dual-Deck Synth)
// ============================================================
void PadLabAudioEngine::setPadPlaying(bool p) { padPlaying.store(p); }
void PadLabAudioEngine::setPadKey(int key, int mode) {
    padKey.store(std::clamp(key, 0, 11));
    padMode.store(std::clamp(mode, 0, 2));
}
void PadLabAudioEngine::setPadTexture(int tex) { padTexture.store(std::clamp(tex, 0, 5)); }
void PadLabAudioEngine::setPadVolume(float vol) { padVolume.store(std::clamp(vol, 0.0f, 1.5f)); }
void PadLabAudioEngine::setPadCutoff(float hz) { padCutoffHz.store(std::clamp(hz, 180.0f, 12000.0f)); }
void PadLabAudioEngine::setPadShimmer(float s) { padShimmer.store(std::clamp(s, 0.0f, 1.0f)); }
void PadLabAudioEngine::setPadCrossfadeSec(float sec) { padCrossfadeSec.store(std::clamp(sec, 0.3f, 8.0f)); }

void PadLabAudioEngine::renderPads(float* outL, float* outR, int frames, float sr) {
    const bool playing = padPlaying.load();
    const int key = padKey.load();
    const int mode = padMode.load();
    const int tex = padTexture.load();
    const float vol = padVolume.load();
    const float cutoffHz = padCutoffHz.load();
    const float shimmer = padShimmer.load();
    const float fadeSec = padCrossfadeSec.load();

    // Detect key/mode change -> crossfade to the other deck
    if (key != lastPadKey || mode != lastPadMode) {
        lastPadKey = key;
        lastPadMode = mode;
        deckAActive = !deckAActive;
        PadDeck& next = deckAActive ? deckA : deckB;
        next.key = key;
        next.mode = mode;
        next.texture = tex;
        next.targetLevel = playing ? 1.0f : 0.0f;
        PadDeck& prev = deckAActive ? deckB : deckA;
        prev.targetLevel = 0.0f;
    }

    if (deckAActive) {
        deckA.targetLevel = playing ? 1.0f : 0.0f;
        deckB.targetLevel = 0.0f;
        deckA.texture = tex;
    } else {
        deckB.targetLevel = playing ? 1.0f : 0.0f;
        deckA.targetLevel = 0.0f;
        deckB.texture = tex;
    }

    const float fadeRate = 1.0f / std::max(0.25f * sr, fadeSec * sr);
    const float lpAlpha = std::clamp(1.0f - std::exp(-kTwoPi * cutoffHz / sr), 0.005f, 0.92f);

    auto renderDeck = [&](PadDeck& d) {
        if (d.level < 0.0002f && d.targetLevel == 0.0f) return;

        // Chord intervals: root below + root + 3rd/5th + octave + shimmer octave/5th
        float baseMidi = 48.0f + static_cast<float>(d.key); // C3..B3
        if (d.key > 7) baseMidi -= 12.0f; // Keep root comfortably in C3-G3 bass range

        float intervalMid = 7.0f; // Open 5th
        if (d.mode == 0) intervalMid = 4.0f;      // Major 3rd
        else if (d.mode == 1) intervalMid = 3.0f; // Minor 3rd

        const float freqs[6] = {
            midiToHz(baseMidi - 12.0f),               // Sub octave root
            midiToHz(baseMidi),                       // Root
            midiToHz(baseMidi + 7.0f),                // Fifth
            midiToHz(baseMidi + intervalMid + 12.0f), // Color note (3rd or 5th) + 8va
            midiToHz(baseMidi + 12.0f),               // Octave root
            midiToHz(baseMidi + 19.0f)                // Shimmer octave + 5th
        };

        const float dt = 1.0f / sr;
        for (int i = 0; i < frames; ++i) {
            if (d.level < d.targetLevel) d.level = std::min(d.targetLevel, d.level + fadeRate);
            else if (d.level > d.targetLevel) d.level = std::max(d.targetLevel, d.level - fadeRate);

            if (d.level < 0.0001f) continue;

            // Smooth S-curve gain for luxurious crossfades
            float g = d.level * d.level * (3.0f - 2.0f * d.level);

            float sL = 0.0f, sR = 0.0f;

            // Detune ratios depend on texture
            float det = 0.0045f;
            float subW = 0.34f, fifthW = 0.28f, midW = 0.20f, octW = 0.22f, airW = 0.0f;
            switch (d.texture) {
                case 0: det = 0.0040f; subW = 0.38f; fifthW = 0.30f; midW = 0.16f; octW = 0.20f; break; // Warm
                case 1: det = 0.0055f; subW = 0.28f; fifthW = 0.30f; midW = 0.24f; octW = 0.36f; airW = 0.05f; break; // Shimmer
                case 2: det = 0.0030f; subW = 0.22f; fifthW = 0.25f; midW = 0.22f; octW = 0.26f; airW = 0.16f; break; // Airy
                case 3: det = 0.0072f; subW = 0.32f; fifthW = 0.36f; midW = 0.26f; octW = 0.28f; break; // Analog Brass
                case 4: det = 0.0022f; subW = 0.65f; fifthW = 0.22f; midW = 0.08f; octW = 0.10f; break; // Deep Sub
                case 5: det = 0.0036f; subW = 0.20f; fifthW = 0.32f; midW = 0.28f; octW = 0.42f; airW = 0.06f; break; // Glass
            }

            // Advance oscillators (pairs for lush stereo width)
            auto osc = [&](int idx, float freq, float& lOut, float& rOut, float w) {
                float pA = d.phases[idx];
                float pB = d.phases[idx] * 1.0f;
                pA += freq * (1.0f - det) * dt;
                if (pA >= 1.0f) pA -= 1.0f;
                d.phases[idx] = pA;

                float sawA = (d.texture == 3 || d.texture == 0)
                    ? (0.55f * (2.0f * pA - 1.0f) + 0.45f * std::sin(kTwoPi * pA))
                    : (d.texture == 5 ? (std::sin(kTwoPi * pA) + 0.3f * std::sin(kTwoPi * 3.0f * pA))
                                      : std::sin(kTwoPi * pA));

                float pC = d.phases[(idx + 5) % 10] + freq * (1.0f + det) * dt;
                if (pC >= 1.0f) pC -= 1.0f;
                d.phases[(idx + 5) % 10] = pC;

                float sawC = (d.texture == 3 || d.texture == 0)
                    ? (0.55f * (2.0f * pC - 1.0f) + 0.45f * std::sin(kTwoPi * pC))
                    : std::sin(kTwoPi * pC);

                lOut += (sawA * 0.72f + sawC * 0.28f) * w;
                rOut += (sawC * 0.72f + sawA * 0.28f) * w;
            };

            osc(0, freqs[0], sL, sR, subW);
            osc(1, freqs[1], sL, sR, 0.42f);
            osc(2, freqs[2], sL, sR, fifthW);
            osc(3, freqs[3], sL, sR, midW);
            osc(4, freqs[4], sL, sR, octW * (0.45f + 0.55f * shimmer));

            // Shimmer high fifth sparkle
            if (shimmer > 0.05f) {
                float sp = std::sin(kTwoPi * d.phases[0] * 3.0f);
                float sp2 = std::sin(kTwoPi * d.phases[2] * 2.0f);
                float shimAmt = shimmer * (d.texture == 1 ? 0.30f : 0.16f);
                sL += sp * shimAmt;
                sR += sp2 * shimAmt;
            }

            // Airy breath layer
            if (airW > 0.01f) {
                float n = fastRand(d.rng);
                d.noiseLp += 0.04f * (n - d.noiseLp);
                sL += d.noiseLp * airW;
                sR += d.noiseLp * airW;
            }

            // 2-pole warm low-pass filter (removes harshness)
            d.lpStateL += lpAlpha * (sL - d.lpStateL);
            d.lpStateL2 += lpAlpha * (d.lpStateL - d.lpStateL2);
            d.lpStateR += lpAlpha * (sR - d.lpStateR);
            d.lpStateR2 += lpAlpha * (d.lpStateR - d.lpStateR2);

            float outScale = g * vol * 0.36f;
            outL[i] += d.lpStateL2 * outScale;
            outR[i] += d.lpStateR2 * outScale;
        }
    };

    renderDeck(deckA);
    renderDeck(deckB);
}

// ============================================================
// Drum Pads Synth + Custom WAV Sample Player
// ============================================================
void PadLabAudioEngine::setDrumKit(int kit) { drumKit.store(std::clamp(kit, 0, 3)); }
void PadLabAudioEngine::setDrumMasterVolume(float vol) { drumMasterVol.store(std::clamp(vol, 0.0f, 1.5f)); }

void PadLabAudioEngine::setDrumPadParams(int padIndex, float vol, float pan, float pitchSemi) {
    if (padIndex < 0 || padIndex >= kMaxDrumPads) return;
    std::lock_guard<std::mutex> lock(drumMutex);
    drumPadVol[padIndex] = std::clamp(vol, 0.0f, 1.5f);
    drumPadPan[padIndex] = std::clamp(pan, -1.0f, 1.0f);
    drumPadPitch[padIndex] = std::clamp(pitchSemi, -12.0f, 12.0f);
}

void PadLabAudioEngine::triggerDrumPad(int padIndex, float velocity) {
    if (padIndex < 0 || padIndex >= kMaxDrumPads) return;
    std::lock_guard<std::mutex> lock(drumMutex);

    // Find free voice or steal oldest
    int slot = 0;
    float maxAge = -1.0f;
    for (int i = 0; i < kMaxDrumVoices; ++i) {
        if (!drumVoices[i].active) {
            slot = i;
            break;
        }
        if (drumVoices[i].age > maxAge) {
            maxAge = drumVoices[i].age;
            slot = i;
        }
    }

    DrumVoice& v = drumVoices[slot];
    v.active = true;
    v.padIndex = padIndex;
    v.kit = drumKit.load();
    v.velocity = std::clamp(velocity, 0.1f, 1.0f);
    v.age = 0.0f;
    v.phase = 0.0f;
    v.phase2 = 0.0f;
    v.samplePos = 0.0;
    v.pan = drumPadPan[padIndex];
    v.volume = drumPadVol[padIndex];
    v.pitchMult = std::pow(2.0f, drumPadPitch[padIndex] / 12.0f);
    v.useCustom = customSamples[padIndex].loaded;
    v.rng = static_cast<uint32_t>(12345 + padIndex * 7919 + slot * 313);
}

bool PadLabAudioEngine::loadCustomDrumWav(int padIndex, const std::string& path) {
    if (padIndex < 0 || padIndex >= kMaxDrumPads) return false;
    std::ifstream file(path, std::ios::binary);
    if (!file) return false;

    char riff[4];
    file.read(riff, 4);
    if (std::memcmp(riff, "RIFF", 4) != 0) return false;
    uint32_t fileSize = 0;
    file.read(reinterpret_cast<char*>(&fileSize), 4);
    char wave[4];
    file.read(wave, 4);
    if (std::memcmp(wave, "WAVE", 4) != 0) return false;

    uint16_t audioFmt = 0, numCh = 0, bits = 0;
    uint32_t sr = 44100;
    std::vector<char> pcm;

    while (file.good()) {
        char id[4];
        uint32_t sz = 0;
        if (!file.read(id, 4) || !file.read(reinterpret_cast<char*>(&sz), 4)) break;
        if (std::memcmp(id, "fmt ", 4) == 0 && sz >= 16) {
            file.read(reinterpret_cast<char*>(&audioFmt), 2);
            file.read(reinterpret_cast<char*>(&numCh), 2);
            file.read(reinterpret_cast<char*>(&sr), 4);
            file.seekg(6, std::ios::cur);
            file.read(reinterpret_cast<char*>(&bits), 2);
            if (sz > 16) file.seekg(sz - 16, std::ios::cur);
        } else if (std::memcmp(id, "data", 4) == 0) {
            pcm.resize(std::min<uint32_t>(sz, 44100u * 4u * 12u)); // cap ~12s
            file.read(pcm.data(), static_cast<std::streamsize>(pcm.size()));
        } else {
            file.seekg(sz + (sz & 1), std::ios::cur);
        }
    }

    if (audioFmt != 1 || (bits != 16 && bits != 24) || numCh < 1 || pcm.empty()) return false;

    int bytesPerSample = bits / 8;
    size_t totalFrames = pcm.size() / (numCh * bytesPerSample);
    CustomDrumSample sample;
    sample.sampleRate = static_cast<int>(sr);
    sample.left.resize(totalFrames);
    sample.right.resize(totalFrames);

    for (size_t i = 0; i < totalFrames; ++i) {
        auto decode = [&](size_t ch) -> float {
            size_t off = (i * numCh + ch) * bytesPerSample;
            if (bits == 16) {
                int16_t s = 0;
                std::memcpy(&s, pcm.data() + off, 2);
                return s / 32768.0f;
            } else {
                int32_t s = (static_cast<uint8_t>(pcm[off])) |
                            (static_cast<uint8_t>(pcm[off + 1]) << 8) |
                            (static_cast<int8_t>(pcm[off + 2]) << 16);
                return s / 8388608.0f;
            }
        };
        sample.left[i] = decode(0);
        sample.right[i] = (numCh >= 2) ? decode(1) : sample.left[i];
    }
    sample.loaded = true;

    std::lock_guard<std::mutex> lock(drumMutex);
    customSamples[padIndex] = std::move(sample);
    return true;
}

void PadLabAudioEngine::clearCustomDrumWav(int padIndex) {
    if (padIndex < 0 || padIndex >= kMaxDrumPads) return;
    std::lock_guard<std::mutex> lock(drumMutex);
    customSamples[padIndex] = CustomDrumSample{};
}

void PadLabAudioEngine::renderDrums(float* outL, float* outR, int frames, float sr) {
    std::unique_lock<std::mutex> lock(drumMutex, std::try_to_lock);
    if (!lock.owns_lock()) return;

    const float master = drumMasterVol.load();
    const float dt = 1.0f / sr;

    for (int vi = 0; vi < kMaxDrumVoices; ++vi) {
        DrumVoice& v = drumVoices[vi];
        if (!v.active) continue;

        const float panL = std::cos((v.pan + 1.0f) * kPi * 0.25f) * v.volume * v.velocity * master;
        const float panR = std::sin((v.pan + 1.0f) * kPi * 0.25f) * v.volume * v.velocity * master;

        if (v.useCustom && customSamples[v.padIndex].loaded) {
            const auto& cs = customSamples[v.padIndex];
            const double step = (static_cast<double>(cs.sampleRate) / static_cast<double>(sr)) * v.pitchMult;
            for (int i = 0; i < frames; ++i) {
                size_t idx = static_cast<size_t>(v.samplePos);
                if (idx + 1 >= cs.left.size()) {
                    v.active = false;
                    break;
                }
                float frac = static_cast<float>(v.samplePos - idx);
                float sl = cs.left[idx] * (1.0f - frac) + cs.left[idx + 1] * frac;
                float srS = cs.right[idx] * (1.0f - frac) + cs.right[idx + 1] * frac;
                outL[i] += sl * panL;
                outR[i] += srS * panR;
                v.samplePos += step;
                v.age += dt;
            }
            continue;
        }

        // Synthesized high-impact 16-pad worship drum kit engine
        for (int i = 0; i < frames; ++i) {
            float t = v.age;
            float s = 0.0f;
            float pm = v.pitchMult;
            float dur = 0.6f;

            switch (v.padIndex) {
                case 0: { // Kick
                    float baseF = (v.kit == 1 ? 46.f : (v.kit == 2 ? 42.f : 56.f)) * pm;
                    float sweep = (v.kit == 2 ? 120.f : 155.f) * std::exp(-t * 28.f);
                    v.phase += (baseF + sweep) * dt;
                    float env = std::exp(-t * (v.kit == 1 ? 3.5f : (v.kit == 2 ? 2.4f : 7.0f)));
                    float click = std::exp(-t * 180.f) * 0.35f;
                    s = std::tanh((std::sin(kTwoPi * v.phase) + click * fastRand(v.rng)) * 1.45f) * env * 0.92f;
                    dur = (v.kit == 1 || v.kit == 2) ? 1.6f : 0.7f;
                    break;
                }
                case 1: { // Snare
                    float f = (v.kit == 3 ? 210.f : 185.f) * pm;
                    v.phase += (f + 90.f * std::exp(-t * 40.f)) * dt;
                    float body = std::sin(kTwoPi * v.phase) * std::exp(-t * 16.f) * 0.6f;
                    float noise = fastRand(v.rng) * std::exp(-t * (v.kit == 2 ? 4.5f : 11.f)) * 0.75f;
                    s = (body + noise) * 0.75f;
                    dur = v.kit == 2 ? 1.1f : 0.5f;
                    break;
                }
                case 2: { // Clap
                    float burstEnv = (t < 0.012f ? 1.f : (t < 0.025f ? 0.8f : (t < 0.038f ? 0.9f : 1.f)));
                    s = fastRand(v.rng) * burstEnv * std::exp(-t * 12.f) * 0.72f;
                    dur = 0.45f;
                    break;
                }
                case 3: { // HH Closed
                    s = fastRand(v.rng) * std::exp(-t * 48.f) * 0.45f;
                    dur = 0.14f;
                    break;
                }
                case 4: { // HH Open
                    s = (fastRand(v.rng) * 0.7f + std::sin(kTwoPi * t * 6200.f * pm) * 0.15f) * std::exp(-t * 5.2f) * 0.48f;
                    dur = 0.85f;
                    break;
                }
                case 5: { // Tom High
                    v.phase += (240.f * pm + 120.f * std::exp(-t * 18.f)) * dt;
                    s = std::sin(kTwoPi * v.phase) * std::exp(-t * 6.5f) * 0.82f;
                    dur = 0.65f;
                    break;
                }
                case 6: { // Tom Mid
                    v.phase += (165.f * pm + 95.f * std::exp(-t * 15.f)) * dt;
                    s = std::sin(kTwoPi * v.phase) * std::exp(-t * 5.2f) * 0.85f;
                    dur = 0.8f;
                    break;
                }
                case 7: { // Tom Low / Floor
                    v.phase += (105.f * pm + 75.f * std::exp(-t * 12.f)) * dt;
                    s = std::sin(kTwoPi * v.phase) * std::exp(-t * 3.8f) * 0.88f;
                    dur = 1.0f;
                    break;
                }
                case 8: { // Crash Cymbal
                    float metallic = std::sin(kTwoPi * t * 3120.f * pm) * 0.12f + std::sin(kTwoPi * t * 5370.f * pm) * 0.10f;
                    s = (fastRand(v.rng) * 0.65f + metallic) * std::exp(-t * 1.45f) * 0.58f;
                    dur = 2.6f;
                    break;
                }
                case 9: { // Ride
                    float bell = std::sin(kTwoPi * t * 2450.f * pm) * 0.18f + std::sin(kTwoPi * t * 4980.f * pm) * 0.12f;
                    s = (fastRand(v.rng) * 0.25f + bell) * std::exp(-t * 2.8f) * 0.52f;
                    dur = 1.6f;
                    break;
                }
                case 10: { // Worship Sub Boom
                    v.phase += (41.2f * pm + 42.f * std::exp(-t * 6.f)) * dt;
                    s = std::tanh(std::sin(kTwoPi * v.phase) * 1.6f) * std::exp(-t * 1.15f) * 0.90f;
                    dur = 3.2f;
                    break;
                }
                case 11: { // Swell / Reverse Cymbal
                    float env = (t < 1.35f) ? std::pow(t / 1.35f, 2.3f) : std::exp(-(t - 1.35f) * 2.2f);
                    s = (fastRand(v.rng) * 0.72f + std::sin(kTwoPi * t * 4100.f) * 0.08f) * env * 0.58f;
                    dur = 2.8f;
                    break;
                }
                case 12: { // Rimshot / Sidestick
                    v.phase += (820.f * pm) * dt;
                    s = (std::sin(kTwoPi * v.phase) * 0.65f + fastRand(v.rng) * 0.35f) * std::exp(-t * 48.f) * 0.70f;
                    dur = 0.15f;
                    break;
                }
                case 13: { // Shaker
                    float env = std::sin(std::clamp(t / 0.09f, 0.f, 1.f) * kPi) * std::exp(-t * 10.f);
                    s = fastRand(v.rng) * env * 0.42f;
                    dur = 0.22f;
                    break;
                }
                case 14: { // Tambourine
                    float ring = std::sin(kTwoPi * t * 7200.f) * 0.18f + std::sin(kTwoPi * t * 9100.f) * 0.12f;
                    s = (fastRand(v.rng) * 0.5f + ring) * std::exp(-t * 7.5f) * 0.46f;
                    dur = 0.55f;
                    break;
                }
                case 15: { // 808 / Impact Hit
                    v.phase += (52.f * pm + 180.f * std::exp(-t * 14.f)) * dt;
                    float sub = std::sin(kTwoPi * v.phase) * std::exp(-t * 1.6f);
                    float transient = fastRand(v.rng) * std::exp(-t * 22.f) * 0.38f;
                    s = std::tanh((sub + transient) * 1.5f) * 0.85f;
                    dur = 2.4f;
                    break;
                }
            }

            outL[i] += s * panL;
            outR[i] += s * panR;
            v.age += dt;
            if (v.age >= dur) {
                v.active = false;
                break;
            }
        }
    }
}

// ============================================================
// Metronome / Click (Shared BPM Clock)
// ============================================================
void PadLabAudioEngine::setMetronomePlaying(bool p) {
    metroPlaying.store(p);
    if (!p) {
        metroPhaseSamples = 0.0;
        metroSubCount = 0;
        currentBeat.store(0);
        currentStep.store(0);
    }
}
void PadLabAudioEngine::setMetronomeBpm(float bpm) { metroBpm.store(std::clamp(bpm, 40.0f, 240.0f)); }
void PadLabAudioEngine::setMetronomeTimeSignature(int b) { metroBeatsPerBar.store(std::clamp(b, 2, 12)); }
void PadLabAudioEngine::setMetronomeSubdivision(int sub) { metroSubdivision.store(std::clamp(sub, 1, 4)); }
void PadLabAudioEngine::setMetronomeVolume(float vol) { metroVolume.store(std::clamp(vol, 0.0f, 1.5f)); }

void PadLabAudioEngine::renderMetronome(float* outL, float* outR, int frames, float sr) {
    if (!metroPlaying.load()) return;

    const float bpm = metroBpm.load();
    const int beatsPerBar = metroBeatsPerBar.load();
    const int sub = metroSubdivision.load();
    const float vol = metroVolume.load();
    const double samplesPerSub = (sr * 60.0 / bpm) / static_cast<double>(sub);
    const int totalSubs = beatsPerBar * sub;

    for (int i = 0; i < frames; ++i) {
        if (metroPhaseSamples <= 0.0) {
            bool isDownbeat = (metroSubCount == 0);
            bool isMainBeat = (metroSubCount % sub == 0);
            clickFreq = isDownbeat ? 1560.0f : (isMainBeat ? 1120.0f : 820.0f);
            clickEnv = isDownbeat ? 1.0f : (isMainBeat ? 0.72f : 0.36f);
            clickPhase = 0.0f;

            currentBeat.store(metroSubCount / sub);
            currentStep.store(metroSubCount);

            metroSubCount = (metroSubCount + 1) % totalSubs;
            metroPhaseSamples += samplesPerSub;
        }
        metroPhaseSamples -= 1.0;

        if (clickEnv > 0.001f) {
            float click = std::sin(kTwoPi * clickPhase) * clickEnv * vol * 0.55f;
            clickPhase += clickFreq / sr;
            if (clickPhase >= 1.0f) clickPhase -= 1.0f;
            clickEnv *= 0.9945f;
            outL[i] += click;
            outR[i] += click;
        }
    }
}

// ============================================================
// Master DSP Controls
// ============================================================
void PadLabAudioEngine::setMasterVolume(float vol) { masterVolume.store(std::clamp(vol, 0.0f, 1.5f)); }
void PadLabAudioEngine::setMasterGainDb(float db) {
    float clamped = std::clamp(db, 0.0f, 9.0f);
    masterGainLin.store(std::pow(10.0f, clamped / 20.0f));
}
void PadLabAudioEngine::setMasterDrive(float d) { masterDrive.store(std::clamp(d, 0.0f, 1.0f)); }

void PadLabAudioEngine::setEqBand(int bandIdx, float gainDb) {
    if (bandIdx < 0 || bandIdx >= 8) return;
    float g = std::clamp(gainDb, -12.0f, 12.0f);
    eqGains[bandIdx].store(g);
    std::lock_guard<std::mutex> lock(dspMutex);
    eqFilters[bandIdx].setPeakingEQ(static_cast<float>(sampleRate.load()), eqFreqs[bandIdx], 1.1f, g);
}

void PadLabAudioEngine::setMasterReverb(float roomSize, float damping, float wet) {
    std::lock_guard<std::mutex> lock(dspMutex);
    reverb.setParams(roomSize, damping, wet);
}

void PadLabAudioEngine::setMasterDelay(float delaySec, float feedback, float mix) {
    std::lock_guard<std::mutex> lock(dspMutex);
    delay.setParams(delaySec, feedback, mix);
}

void PadLabAudioEngine::setMasterChorus(float depth, float rate, float mix) {
    std::lock_guard<std::mutex> lock(dspMutex);
    chorus.setParams(depth, rate, mix);
}

// ============================================================
// Unified Low-Latency Audio Callback
// ============================================================
aaudio_data_callback_result_t PadLabAudioEngine::onAudioReady(float* audioData, int32_t numFrames) {
    if (!running.load()) {
        std::memset(audioData, 0, numFrames * 2 * sizeof(float));
        return AAUDIO_CALLBACK_RESULT_CONTINUE;
    }

    const int frames = std::min<int>(numFrames, kMaxFrames);
    const float sr = static_cast<float>(sampleRate.load());

    std::fill_n(fluidL.data(), frames, 0.0f);
    std::fill_n(fluidR.data(), frames, 0.0f);
    std::fill_n(padL.data(), frames, 0.0f);
    std::fill_n(padR.data(), frames, 0.0f);
    std::fill_n(drumL.data(), frames, 0.0f);
    std::fill_n(drumR.data(), frames, 0.0f);

    // 1. Render FluidSynth (non-blocking try_lock avoids audio stutter during SF2 load)
    if (synth) {
        std::unique_lock<std::recursive_mutex> lock(synthMutex, std::try_to_lock);
        if (lock.owns_lock()) {
            fluid_synth_write_float(synth, frames, fluidL.data(), 0, 1, fluidR.data(), 0, 1);
        }
    }

    // 2. Render Infinite Worship Pads
    renderPads(padL.data(), padR.data(), frames, sr);

    // 3. Render Drum Pads
    renderDrums(drumL.data(), drumR.data(), frames, sr);

    // 4. Master Bus DSP + EQ + Soft Limiter
    const float mVol = masterVolume.load() * masterGainLin.load();
    const float drv = masterDrive.load();
    float pL = 0.0f, pR = 0.0f;

    std::unique_lock<std::mutex> dspLock(dspMutex, std::try_to_lock);
    const bool hasDsp = dspLock.owns_lock();

    for (int i = 0; i < frames; ++i) {
        float l = fluidL[i] + padL[i] + drumL[i];
        float r = fluidR[i] + padR[i] + drumR[i];

        if (hasDsp) {
            chorus.process(l, r);
            delay.process(l, r);
            reverb.process(l, r);
            for (int b = 0; b < 8; ++b) {
                eqFilters[b].process(l, r);
            }
        }

        if (drv > 0.01f) {
            float k = 1.0f + drv * 3.5f;
            l = std::tanh(l * k) / std::tanh(k);
            r = std::tanh(r * k) / std::tanh(k);
        }

        l *= mVol;
        r *= mVol;

        // Soft limiter for zero digital clipping live
        l = std::tanh(l * 0.95f) * 1.02f;
        r = std::tanh(r * 0.95f) * 1.02f;

        pL = std::max(pL, std::abs(l));
        pR = std::max(pR, std::abs(r));

        audioData[i * 2] = l;
        audioData[i * 2 + 1] = r;
    }

    // 5. Mix Metronome post-reverb/EQ so the click stays razor-sharp!
    if (metroPlaying.load()) {
        std::fill_n(clickBuf.data(), frames, 0.0f);
        std::fill_n(padL.data(), frames, 0.0f);
        renderMetronome(clickBuf.data(), padL.data(), frames, sr);
        for (int i = 0; i < frames; ++i) {
            audioData[i * 2] = std::clamp(audioData[i * 2] + clickBuf[i], -1.0f, 1.0f);
            audioData[i * 2 + 1] = std::clamp(audioData[i * 2 + 1] + padL[i], -1.0f, 1.0f);
        }
    }

    // Smooth peak meters
    peakL.store(std::max(pL, peakL.load() * 0.85f));
    peakR.store(std::max(pR, peakR.load() * 0.85f));

    // Handle remaining frames if device burst > kMaxFrames
    if (numFrames > frames) {
        std::memset(audioData + frames * 2, 0, (numFrames - frames) * 2 * sizeof(float));
    }
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}
