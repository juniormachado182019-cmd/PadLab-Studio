#include <jni.h>
#include <string>
#include "PadLabAudioEngine.h"

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeStart(JNIEnv*, jobject) {
    return PadLabAudioEngine::instance().start() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeStop(JNIEnv*, jobject) {
    PadLabAudioEngine::instance().stop();
}

JNIEXPORT jint JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeGetSampleRate(JNIEnv*, jobject) {
    return PadLabAudioEngine::instance().getSampleRate();
}

JNIEXPORT jint JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeLoadSoundFont(JNIEnv* env, jobject, jstring path) {
    const char* cpath = env->GetStringUTFChars(path, nullptr);
    int id = PadLabAudioEngine::instance().loadSoundFont(cpath);
    env->ReleaseStringUTFChars(path, cpath);
    return id;
}

JNIEXPORT jboolean JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeUnloadSoundFont(JNIEnv*, jobject, jint sfId) {
    return PadLabAudioEngine::instance().unloadSoundFont(sfId) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jobjectArray JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeGetPresets(JNIEnv* env, jobject, jint sfId) {
    auto presets = PadLabAudioEngine::instance().getPresetsForSoundFont(sfId);
    jclass strClass = env->FindClass("java/lang/String");
    jobjectArray arr = env->NewObjectArray(static_cast<jsize>(presets.size()), strClass, nullptr);
    for (size_t i = 0; i < presets.size(); ++i) {
        std::string encoded = std::to_string(presets[i].bank) + "|" +
                              std::to_string(presets[i].program) + "|" +
                              presets[i].name;
        jstring s = env->NewStringUTF(encoded.c_str());
        env->SetObjectArrayElement(arr, static_cast<jsize>(i), s);
        env->DeleteLocalRef(s);
    }
    return arr;
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSelectProgram(JNIEnv*, jobject, jint ch, jint sfId, jint bank, jint prog) {
    PadLabAudioEngine::instance().selectProgram(ch, sfId, bank, prog);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeNoteOn(JNIEnv*, jobject, jint ch, jint note, jint vel) {
    PadLabAudioEngine::instance().midiNoteOn(ch, note, vel);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeNoteOff(JNIEnv*, jobject, jint ch, jint note) {
    PadLabAudioEngine::instance().midiNoteOff(ch, note);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeCC(JNIEnv*, jobject, jint ch, jint cc, jint val) {
    PadLabAudioEngine::instance().midiCC(ch, cc, val);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativePitchBend(JNIEnv*, jobject, jint ch, jint val14) {
    PadLabAudioEngine::instance().midiPitchBend(ch, val14);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeAllNotesOff(JNIEnv*, jobject) {
    PadLabAudioEngine::instance().allNotesOff();
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetFluidReverb(JNIEnv*, jobject, jfloat room, jfloat damp, jfloat width, jfloat level) {
    PadLabAudioEngine::instance().setFluidReverb(room, damp, width, level);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetFluidChorus(JNIEnv*, jobject, jint nr, jfloat level, jfloat speed, jfloat depth) {
    PadLabAudioEngine::instance().setFluidChorus(nr, level, speed, depth);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetFluidGain(JNIEnv*, jobject, jfloat gain) {
    PadLabAudioEngine::instance().setFluidGain(gain);
}

// Worship Pads
JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetPadPlaying(JNIEnv*, jobject, jboolean playing) {
    PadLabAudioEngine::instance().setPadPlaying(playing == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetPadKey(JNIEnv*, jobject, jint key, jint mode) {
    PadLabAudioEngine::instance().setPadKey(key, mode);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetPadTexture(JNIEnv*, jobject, jint tex) {
    PadLabAudioEngine::instance().setPadTexture(tex);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetPadVolume(JNIEnv*, jobject, jfloat vol) {
    PadLabAudioEngine::instance().setPadVolume(vol);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetPadCutoff(JNIEnv*, jobject, jfloat hz) {
    PadLabAudioEngine::instance().setPadCutoff(hz);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetPadShimmer(JNIEnv*, jobject, jfloat s) {
    PadLabAudioEngine::instance().setPadShimmer(s);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetPadCrossfade(JNIEnv*, jobject, jfloat sec) {
    PadLabAudioEngine::instance().setPadCrossfadeSec(sec);
}

// Drums
JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeTriggerDrumPad(JNIEnv*, jobject, jint pad, jfloat vel) {
    PadLabAudioEngine::instance().triggerDrumPad(pad, vel);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetDrumKit(JNIEnv*, jobject, jint kit) {
    PadLabAudioEngine::instance().setDrumKit(kit);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetDrumMasterVolume(JNIEnv*, jobject, jfloat vol) {
    PadLabAudioEngine::instance().setDrumMasterVolume(vol);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetDrumPadParams(JNIEnv*, jobject, jint pad, jfloat vol, jfloat pan, jfloat pitch) {
    PadLabAudioEngine::instance().setDrumPadParams(pad, vol, pan, pitch);
}

JNIEXPORT jboolean JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeLoadDrumWav(JNIEnv* env, jobject, jint pad, jstring path) {
    const char* cpath = env->GetStringUTFChars(path, nullptr);
    bool ok = PadLabAudioEngine::instance().loadCustomDrumWav(pad, cpath);
    env->ReleaseStringUTFChars(path, cpath);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeClearDrumWav(JNIEnv*, jobject, jint pad) {
    PadLabAudioEngine::instance().clearCustomDrumWav(pad);
}

// Metronome
JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetMetroPlaying(JNIEnv*, jobject, jboolean playing) {
    PadLabAudioEngine::instance().setMetronomePlaying(playing == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetMetroBpm(JNIEnv*, jobject, jfloat bpm) {
    PadLabAudioEngine::instance().setMetronomeBpm(bpm);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetMetroTimeSig(JNIEnv*, jobject, jint beats) {
    PadLabAudioEngine::instance().setMetronomeTimeSignature(beats);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetMetroSubdivision(JNIEnv*, jobject, jint sub) {
    PadLabAudioEngine::instance().setMetronomeSubdivision(sub);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetMetroVolume(JNIEnv*, jobject, jfloat vol) {
    PadLabAudioEngine::instance().setMetronomeVolume(vol);
}

JNIEXPORT jint JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeGetCurrentBeat(JNIEnv*, jobject) {
    return PadLabAudioEngine::instance().getCurrentBeat();
}

// Master DSP & EQ
JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetMasterVolume(JNIEnv*, jobject, jfloat vol) {
    PadLabAudioEngine::instance().setMasterVolume(vol);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetMasterGainDb(JNIEnv*, jobject, jfloat db) {
    PadLabAudioEngine::instance().setMasterGainDb(db);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetEqBand(JNIEnv*, jobject, jint idx, jfloat db) {
    PadLabAudioEngine::instance().setEqBand(idx, db);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetMasterReverb(JNIEnv*, jobject, jfloat room, jfloat damp, jfloat wet) {
    PadLabAudioEngine::instance().setMasterReverb(room, damp, wet);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetMasterDelay(JNIEnv*, jobject, jfloat sec, jfloat fb, jfloat mix) {
    PadLabAudioEngine::instance().setMasterDelay(sec, fb, mix);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetMasterChorus(JNIEnv*, jobject, jfloat depth, jfloat rate, jfloat mix) {
    PadLabAudioEngine::instance().setMasterChorus(depth, rate, mix);
}

JNIEXPORT void JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeSetMasterDrive(JNIEnv*, jobject, jfloat drv) {
    PadLabAudioEngine::instance().setMasterDrive(drv);
}

JNIEXPORT jfloat JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeGetPeakLeft(JNIEnv*, jobject) {
    return PadLabAudioEngine::instance().getPeakLeft();
}

JNIEXPORT jfloat JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeGetPeakRight(JNIEnv*, jobject) {
    return PadLabAudioEngine::instance().getPeakRight();
}

JNIEXPORT jint JNICALL
Java_com_padlab_studio_audio_NativeAudioEngine_nativeGetActiveVoices(JNIEnv*, jobject) {
    return PadLabAudioEngine::instance().getActiveVoices();
}

} // extern "C"
