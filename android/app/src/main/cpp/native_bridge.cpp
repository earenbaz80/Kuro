#include <jni.h>

#include <cstdint>
#include <memory>
#include <string>
#include <vector>

#include "core_registry.hpp"
#include "emulator_core.hpp"
#include "rom_parser.hpp"

namespace {
// The JNI entry points below keep their names, so the Kotlin side does not
// change. They talk to the core through IEmulatorCore only.
std::unique_ptr<switchos::IEmulatorCore> gCore;

switchos::IEmulatorCore& ensureCore() {
    if (!gCore) {
        gCore = switchos::createCore(switchos::kChip8CoreId);
    }
    return *gCore;
}
}  // namespace

extern "C" {

JNIEXPORT void JNICALL
Java_com_switchos_emulator_NativeBridge_nativeInitChip8(JNIEnv*, jobject) {
    ensureCore().reset();
}

JNIEXPORT jboolean JNICALL
Java_com_switchos_emulator_NativeBridge_nativeLoadChip8Rom(JNIEnv* env, jobject, jbyteArray romBytes) {
    if (!romBytes) return JNI_FALSE;
    jsize len = env->GetArrayLength(romBytes);
    if (len <= 0) return JNI_FALSE;
    std::vector<uint8_t> buf(static_cast<size_t>(len));
    env->GetByteArrayRegion(romBytes, 0, len, reinterpret_cast<jbyte*>(buf.data()));
    return ensureCore().loadRom(buf.data(), buf.size()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jobjectArray JNICALL
Java_com_switchos_emulator_NativeBridge_nativeCoreList(JNIEnv* env, jobject) {
    const std::vector<switchos::CoreInfo> infos = switchos::availableCores();

    jclass descCls = env->FindClass("com/switchos/emulator/CoreDescriptor");
    if (!descCls) return nullptr;

    jmethodID descCtor = env->GetMethodID(
        descCls,
        "<init>",
        "(Ljava/lang/String;Ljava/lang/String;[Ljava/lang/String;IIZZLjava/lang/String;)V");
    if (!descCtor) return nullptr;

    jclass stringCls = env->FindClass("java/lang/String");
    if (!stringCls) return nullptr;

    jobjectArray out = env->NewObjectArray(static_cast<jsize>(infos.size()), descCls, nullptr);
    if (!out) return nullptr;

    for (size_t i = 0; i < infos.size(); ++i) {
        const switchos::CoreInfo& info = infos[i];

        jobjectArray exts = env->NewObjectArray(
            static_cast<jsize>(info.romExtensions.size()), stringCls, nullptr);
        if (!exts) return nullptr;
        for (size_t e = 0; e < info.romExtensions.size(); ++e) {
            jstring ext = env->NewStringUTF(info.romExtensions[e].c_str());
            env->SetObjectArrayElement(exts, static_cast<jsize>(e), ext);
            env->DeleteLocalRef(ext);
        }

        jstring jId = env->NewStringUTF(info.id.c_str());
        jstring jName = env->NewStringUTF(info.displayName.c_str());
        jstring jNote = env->NewStringUTF(info.note.c_str());

        jobject desc = env->NewObject(descCls,
                                      descCtor,
                                      jId,
                                      jName,
                                      exts,
                                      static_cast<jint>(info.frameWidth),
                                      static_cast<jint>(info.frameHeight),
                                      info.hasSoftwareFrame ? JNI_TRUE : JNI_FALSE,
                                      info.available ? JNI_TRUE : JNI_FALSE,
                                      jNote);
        env->SetObjectArrayElement(out, static_cast<jsize>(i), desc);

        env->DeleteLocalRef(jId);
        env->DeleteLocalRef(jName);
        env->DeleteLocalRef(jNote);
        env->DeleteLocalRef(exts);
        env->DeleteLocalRef(desc);
    }

    return out;
}

JNIEXPORT jintArray JNICALL
Java_com_switchos_emulator_NativeBridge_nativeStepChip8(JNIEnv* env,
                                                        jobject,
                                                        jint cycles,
                                                        jint keyMask,
                                                        jint fgColor,
                                                        jint bgColor) {
    auto& core = ensureCore();

    switchos::CoreInput input;
    input.buttons = static_cast<uint32_t>(keyMask) & 0xFFFFu;
    core.setInput(input);
    core.run(cycles);

    const switchos::CoreInfo info = core.info();
    if (info.frameWidth <= 0 || info.frameHeight <= 0) return nullptr;
    const jsize pixelCount = static_cast<jsize>(info.frameWidth * info.frameHeight);

    jintArray pixels = env->NewIntArray(pixelCount);
    if (!pixels) return nullptr;

    std::vector<uint32_t> rgba(static_cast<size_t>(pixelCount), 0u);
    if (!core.copyFrame(rgba.data(),
                        rgba.size(),
                        static_cast<uint32_t>(fgColor),
                        static_cast<uint32_t>(bgColor))) {
        env->DeleteLocalRef(pixels);
        return nullptr;
    }

    env->SetIntArrayRegion(pixels, 0, pixelCount, reinterpret_cast<const jint*>(rgba.data()));
    return pixels;
}

JNIEXPORT jboolean JNICALL
Java_com_switchos_emulator_NativeBridge_nativeTickChip8Timers(JNIEnv*, jobject) {
    return ensureCore().tickTimers() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jbyteArray JNICALL
Java_com_switchos_emulator_NativeBridge_nativeExportChip8State(JNIEnv* env, jobject) {
    auto state = ensureCore().saveState();
    jbyteArray out = env->NewByteArray(static_cast<jsize>(state.size()));
    if (!out) return nullptr;
    env->SetByteArrayRegion(out, 0, static_cast<jsize>(state.size()),
                            reinterpret_cast<const jbyte*>(state.data()));
    return out;
}

JNIEXPORT jboolean JNICALL
Java_com_switchos_emulator_NativeBridge_nativeImportChip8State(JNIEnv* env, jobject, jbyteArray stateBytes) {
    if (!stateBytes) return JNI_FALSE;
    jsize len = env->GetArrayLength(stateBytes);
    if (len <= 0) return JNI_FALSE;
    std::vector<uint8_t> buf(static_cast<size_t>(len));
    env->GetByteArrayRegion(stateBytes, 0, len, reinterpret_cast<jbyte*>(buf.data()));
    return ensureCore().loadState(buf.data(), buf.size()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jobject JNICALL
Java_com_switchos_emulator_NativeBridge_nativeParseRomHeader(JNIEnv* env,
                                                             jobject,
                                                             jstring fileName,
                                                             jlong totalFileSize,
                                                             jbyteArray headerBytes) {
    const char* rawName = fileName ? env->GetStringUTFChars(fileName, nullptr) : "rom.bin";
    std::string nameStr = rawName ? rawName : "rom.bin";
    if (fileName && rawName) env->ReleaseStringUTFChars(fileName, rawName);

    std::vector<uint8_t> headerVec;
    if (headerBytes) {
        jsize len = env->GetArrayLength(headerBytes);
        if (len > 0) {
            headerVec.resize(static_cast<size_t>(len));
            env->GetByteArrayRegion(headerBytes, 0, len, reinterpret_cast<jbyte*>(headerVec.data()));
        }
    }

    switchos::RomParseResult parsed = switchos::parseRomHeader(
        nameStr,
        static_cast<uint64_t>(totalFileSize > 0 ? totalFileSize : 0),
        headerVec.empty() ? nullptr : headerVec.data(),
        headerVec.size());

    jclass entryCls = env->FindClass("com/switchos/emulator/Pfs0EntryInfo");
    jmethodID entryCtor = env->GetMethodID(entryCls, "<init>", "(Ljava/lang/String;JJ)V");
    jobjectArray entryArray = env->NewObjectArray(
        static_cast<jsize>(parsed.pfs0Entries.size()), entryCls, nullptr);

    for (size_t i = 0; i < parsed.pfs0Entries.size(); ++i) {
        jstring jEntryName = env->NewStringUTF(parsed.pfs0Entries[i].name.c_str());
        jobject jEntry = env->NewObject(
            entryCls,
            entryCtor,
            jEntryName,
            static_cast<jlong>(parsed.pfs0Entries[i].offset),
            static_cast<jlong>(parsed.pfs0Entries[i].size));
        env->SetObjectArrayElement(entryArray, static_cast<jsize>(i), jEntry);
        env->DeleteLocalRef(jEntryName);
        env->DeleteLocalRef(jEntry);
    }

    jclass resCls = env->FindClass("com/switchos/emulator/RomParseResult");
    jmethodID resCtor = env->GetMethodID(
        resCls,
        "<init>",
        "(Ljava/lang/String;Ljava/lang/String;ZLjava/lang/String;Ljava/lang/String;[Lcom/switchos/emulator/Pfs0EntryInfo;)V");

    jstring jFormat = env->NewStringUTF(parsed.formatLabel.c_str());
    jstring jExt = env->NewStringUTF(parsed.extension.c_str());
    jstring jSummary = env->NewStringUTF(parsed.summary.c_str());
    jstring jHex = env->NewStringUTF(parsed.hexPreview.c_str());

    jobject resultObj = env->NewObject(
        resCls,
        resCtor,
        jFormat,
        jExt,
        parsed.validHeader ? JNI_TRUE : JNI_FALSE,
        jSummary,
        jHex,
        entryArray);

    env->DeleteLocalRef(jFormat);
    env->DeleteLocalRef(jExt);
    env->DeleteLocalRef(jSummary);
    env->DeleteLocalRef(jHex);
    env->DeleteLocalRef(entryArray);

    return resultObj;
}

}  // extern "C"
