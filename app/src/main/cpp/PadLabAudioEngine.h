#pragma once

#include <atomic>
#include <cstdint>
#include <mutex>
#include <string>
#include <vector>
#include <aaudio/AAudio.h>
#include <fluidsynth.h>

struct PresetInfo {
    int bank;
    int program;
    std::string name;
};

struct CustomDrumSample {
    std::vector<float> left;
    std::vector<float> right;
    int sampleRate = 44100;
    bool loaded = false;
};

struct DrumVoice {
    bool active = false;
    int padIndex = 0;
    int kit = 0;
    float velocity = 1.0f;
    float age = 0.0f;
    float phase = 0.0f;
    float phase2 = 0.0f;
    float pan = 0.0f;
    float volume = 1.0f;
    float pitchMult = 1.0f;
    double samplePos = 0.0;
    bool useCustom = false;
    uint32_t rng = 123456789u;
};

struct BiquadFilter {
    float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f, a1 = 0.0f, a2 = 0.0f;
    float z1L = 0.0f, z2L = 0.0f, z1R = 0.0f, z2R = 0.0f;

    void setPeakingEQ(float sampleRate, float freq, float Q, float gainDb);
    void process(float& l, float& r);
    void reset();
};

class StereoReverb {
public:
    void init(float sampleRate);
    void setParams(float roomSize, float damping, float wet);
    void process(float& l, float& r);
    void clear();
private:
    static constexpr int kNumCombs = 4;
    static constexpr int kNumAllpass = 2;
    std::vector<float> combL[kNumCombs], combR[kNumCombs];
    std::vector<float> apL[kNumAllpass], apR[kNumAllpass];
    int combIdxL[kNumCombs]{}, combIdxR[kNumCombs]{};
    int apIdxL[kNumAllpass]{}, apIdxR[kNumAllpass]{};
    float combStoreL[kNumCombs]{}, combStoreR[kNumCombs]{};
    float roomSize = 0.72f;
    float damp = 0.35f;
    float wet = 0.25f;
};

class StereoDelay {
public:
    void init(float sampleRate);
    void setParams(float delaySec, float feedback, float mix);
    void process(float& l, float& r);
    void clear();
private:
    std::vector<float> bufL, bufR;
    int writePos = 0;
    int delaySamples = 18000;
    float feedback = 0.35f;
    float mix = 0.0f;
    float sampleRate = 48000.0f;
};

class StereoChorus {
public:
    void init(float sampleRate);
    void setParams(float depth, float rate, float mix);
    void process(float& l, float& r);
    void clear();
private:
    std::vector<float> bufL, bufR;
    int writePos = 0;
    float phase = 0.0f;
    float depth = 0.5f;
    float rate = 0.35f;
    float mix = 0.12f;
    float sampleRate = 48000.0f;
};

struct PadDeck {
    int key = 0;             // 0..11 (C..B)
    int mode = 0;            // 0=Major, 1=Minor, 2=Open 5th
    int texture = 0;         // 0..5
    float level = 0.0f;      // Current crossfade gain
    float targetLevel = 0.0f;
    float phases[10]{};      // Multi-oscillator phases
    float lpStateL = 0.0f, lpStateR = 0.0f;
    float lpStateL2 = 0.0f, lpStateR2 = 0.0f;
    uint32_t rng = 987654321u;
    float noiseLp = 0.0f;
};

class PadLabAudioEngine {
public:
    static PadLabAudioEngine& instance();

    bool start();
    void stop();
    bool isRunning() const { return running.load(); }
    int getSampleRate() const { return sampleRate.load(); }

    // FluidSynth SF2 management
    int loadSoundFont(const std::string& path);
    bool unloadSoundFont(int sfId);
    std::vector<PresetInfo> getPresetsForSoundFont(int sfId);
    void selectProgram(int channel, int sfId, int bank, int program);
    void midiNoteOn(int channel, int note, int velocity);
    void midiNoteOff(int channel, int note);
    void midiCC(int channel, int cc, int value);
    void midiPitchBend(int channel, int value14bit);
    void allNotesOff();
    void setFluidReverb(float room, float damp, float width, float level);
    void setFluidChorus(int nr, float level, float speed, float depth);
    void setFluidGain(float gain);

    // Infinite Worship Pads
    void setPadPlaying(bool playing);
    void setPadKey(int key, int mode);
    void setPadTexture(int texture);
    void setPadVolume(float vol);
    void setPadCutoff(float cutoffHz);
    void setPadShimmer(float shimmer);
    void setPadCrossfadeSec(float sec);

    // Drum Pads
    void triggerDrumPad(int padIndex, float velocity);
    void setDrumKit(int kit);
    void setDrumMasterVolume(float vol);
    void setDrumPadParams(int padIndex, float vol, float pan, float pitchSemitones);
    bool loadCustomDrumWav(int padIndex, const std::string& path);
    void clearCustomDrumWav(int padIndex);

    // Metronome / Click
    void setMetronomePlaying(bool playing);
    void setMetronomeBpm(float bpm);
    void setMetronomeTimeSignature(int beatsPerBar);
    void setMetronomeSubdivision(int sub); // 1=quarter, 2=eighth, 4=sixteenth
    void setMetronomeVolume(float vol);
    int getCurrentBeat() const { return currentBeat.load(); }
    int getCurrentStep() const { return currentStep.load(); }

    // Master DSP & EQ
    void setMasterVolume(float vol);
    void setMasterGainDb(float db); // 0..+9 dB
    void setEqBand(int bandIdx, float gainDb); // 0..7
    void setMasterReverb(float roomSize, float damping, float wet);
    void setMasterDelay(float delaySec, float feedback, float mix);
    void setMasterChorus(float depth, float rate, float mix);
    void setMasterDrive(float drive);

    // Telemetry
    float getPeakLeft() const { return peakL.load(); }
    float getPeakRight() const { return peakR.load(); }
    int getActiveVoices();

    // Audio callback
    aaudio_data_callback_result_t onAudioReady(float* audioData, int32_t numFrames);
    void onAudioError(aaudio_result_t error);

private:
    PadLabAudioEngine() = default;
    ~PadLabAudioEngine();

    void renderPads(float* outL, float* outR, int frames, float sr);
    void renderDrums(float* outL, float* outR, int frames, float sr);
    void renderMetronome(float* outL, float* outR, int frames, float sr);

    std::atomic<bool> running{false};
    std::atomic<int> sampleRate{48000};
    AAudioStream* stream = nullptr;

    // FluidSynth
    std::recursive_mutex synthMutex;
    fluid_settings_t* fluidSettings = nullptr;
    fluid_synth_t* synth = nullptr;

    // Scratch buffers (pre-allocated in start())
    std::vector<float> fluidL, fluidR, padL, padR, drumL, drumR, clickBuf;

    // Pads
    std::atomic<bool> padPlaying{false};
    std::atomic<int> padKey{0};
    std::atomic<int> padMode{2}; // Open 5th default for Worship
    std::atomic<int> padTexture{0};
    std::atomic<float> padVolume{0.55f};
    std::atomic<float> padCutoffHz{1400.0f};
    std::atomic<float> padShimmer{0.42f};
    std::atomic<float> padCrossfadeSec{2.2f};
    PadDeck deckA, deckB;
    bool deckAActive = true;
    int lastPadKey = -1;
    int lastPadMode = -1;

    // Drums
    std::mutex drumMutex;
    static constexpr int kMaxDrumPads = 16;
    static constexpr int kMaxDrumVoices = 32;
    DrumVoice drumVoices[kMaxDrumVoices]{};
    CustomDrumSample customSamples[kMaxDrumPads]{};
    float drumPadVol[kMaxDrumPads];
    float drumPadPan[kMaxDrumPads];
    float drumPadPitch[kMaxDrumPads];
    std::atomic<int> drumKit{0};
    std::atomic<float> drumMasterVol{0.85f};
    bool drumParamsInit = false;

    // Metronome
    std::atomic<bool> metroPlaying{false};
    std::atomic<float> metroBpm{120.0f};
    std::atomic<int> metroBeatsPerBar{4};
    std::atomic<int> metroSubdivision{1};
    std::atomic<float> metroVolume{0.7f};
    std::atomic<int> currentBeat{0};
    std::atomic<int> currentStep{0};
    double metroPhaseSamples = 0.0;
    int metroSubCount = 0;
    float clickEnv = 0.0f;
    float clickPhase = 0.0f;
    float clickFreq = 1200.0f;

    // Master DSP
    std::atomic<float> masterVolume{0.85f};
    std::atomic<float> masterGainLin{1.0f};
    std::atomic<float> masterDrive{0.0f};
    std::atomic<float> peakL{0.0f};
    std::atomic<float> peakR{0.0f};
    std::atomic<float> eqGains[8];
    BiquadFilter eqFilters[8];
    float eqFreqs[8] = {63.f, 125.f, 250.f, 500.f, 1000.f, 2000.f, 4000.f, 8000.f};
    StereoReverb reverb;
    StereoDelay delay;
    StereoChorus chorus;
    std::mutex dspMutex;
};
