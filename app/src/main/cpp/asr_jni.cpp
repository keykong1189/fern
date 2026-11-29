#include <jni.h>
#include <android/log.h>
#include <cstdint>
#include <cstring>
#include <string>
#include <vector>

#include "whisper.h"

namespace {

std::string sanitize_text(const char* value) {
    if (value == nullptr) return "";
    std::string text(value);
    for (char& ch : text) {
        if (ch == '\n' || ch == '\r' || ch == '\t') ch = ' ';
    }
    return text;
}

jobjectArray empty_result(JNIEnv* env) {
    jclass string_class = env->FindClass("java/lang/String");
    return env->NewObjectArray(0, string_class, nullptr);
}

}  // namespace

extern "C" JNIEXPORT jobjectArray JNICALL
Java_com_vidlingo_feature_asr_WhisperJni_transcribe(
    JNIEnv* env,
    jclass,
    jstring model_path,
    jbyteArray pcm,
    jstring lang
) {
    if (model_path == nullptr || pcm == nullptr || lang == nullptr) return empty_result(env);

    const char* model_chars = env->GetStringUTFChars(model_path, nullptr);
    const char* lang_chars = env->GetStringUTFChars(lang, nullptr);
    const jsize byte_length = env->GetArrayLength(pcm);
    jbyte* pcm_bytes = env->GetByteArrayElements(pcm, nullptr);
    if (model_chars == nullptr || lang_chars == nullptr || pcm_bytes == nullptr || byte_length < 2) {
        if (model_chars != nullptr) env->ReleaseStringUTFChars(model_path, model_chars);
        if (lang_chars != nullptr) env->ReleaseStringUTFChars(lang, lang_chars);
        if (pcm_bytes != nullptr) env->ReleaseByteArrayElements(pcm, pcm_bytes, JNI_ABORT);
        return empty_result(env);
    }

    std::vector<float> samples(static_cast<size_t>(byte_length / 2));
    for (size_t i = 0; i < samples.size(); ++i) {
        int16_t value = 0;
        std::memcpy(&value, pcm_bytes + i * 2, sizeof(int16_t));
        samples[i] = static_cast<float>(value) / 32768.0f;
    }

    whisper_context_params context_params = whisper_context_default_params();
    context_params.use_gpu = false;
    whisper_context* context = whisper_init_from_file_with_params(model_chars, context_params);
    __android_log_print(ANDROID_LOG_DEBUG, "WhisperJni", "model=%s ctx=%p samples=%zu", model_chars, context, samples.size());

    std::vector<std::string> rows;
    if (context != nullptr) {
        whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
        params.print_progress = false;
        params.print_realtime = false;
        params.print_timestamps = false;
        params.print_special = false;
        params.language = lang_chars;
        params.translate = false;
        params.no_context = true;
        params.single_segment = false;
        params.n_threads = 4;

        const int code = whisper_full(context, params, samples.data(), static_cast<int>(samples.size()));
        __android_log_print(ANDROID_LOG_DEBUG, "WhisperJni", "whisper_full code=%d", code);
        if (code == 0) {
            const int count = whisper_full_n_segments(context);
            __android_log_print(ANDROID_LOG_DEBUG, "WhisperJni", "segments=%d", count);
            rows.reserve(count);
            for (int i = 0; i < count; ++i) {
                const int64_t start_ms = whisper_full_get_segment_t0(context, i) * 10;
                const int64_t end_ms = whisper_full_get_segment_t1(context, i) * 10;
                const std::string text = sanitize_text(whisper_full_get_segment_text(context, i));
                if (text.empty()) continue;
                rows.push_back(
                    std::to_string(start_ms) + "\t" + std::to_string(end_ms) + "\t" + text
                );
            }
        }
        whisper_free(context);
    }

    env->ReleaseStringUTFChars(model_path, model_chars);
    env->ReleaseStringUTFChars(lang, lang_chars);
    env->ReleaseByteArrayElements(pcm, pcm_bytes, JNI_ABORT);

    jclass string_class = env->FindClass("java/lang/String");
    jobjectArray result = env->NewObjectArray(static_cast<jsize>(rows.size()), string_class, nullptr);
    for (size_t i = 0; i < rows.size(); ++i) {
        env->SetObjectArrayElement(result, static_cast<jsize>(i), env->NewStringUTF(rows[i].c_str()));
    }
    return result;
}
