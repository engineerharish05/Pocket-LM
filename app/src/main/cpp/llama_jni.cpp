// JNI bridge between the Kotlin app and llama.cpp.
// One Session = one loaded model + its context. All calls for a session
// must come from the same thread (LlamaEngine makes sure of that).

#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <atomic>
#include <mutex>
#include <string>
#include <vector>

#include "llama.h"
#include "mtmd.h"
#include "mtmd-helper.h"

#define TAG "PocketLM"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

namespace {

struct Session {
    llama_model *model = nullptr;
    llama_context *ctx = nullptr;
    mtmd_context *mtmd = nullptr;  // set when an image projector (mmproj) is loaded
    const llama_vocab *vocab = nullptr;
    std::vector<llama_token> cached;  // tokens currently in the KV cache
    int n_ctx = 0;
    int n_batch = 512;
};

// Error codes returned to Kotlin (keep in sync with LlamaBridge.kt).
constexpr int ERR_TOKENIZE = -2;
constexpr int ERR_TOO_LONG = -3;
constexpr int ERR_DECODE = -4;

std::once_flag g_backend_once;

void log_callback(ggml_log_level level, const char *text, void *) {
    if (level >= GGML_LOG_LEVEL_WARN) {
        __android_log_print(level == GGML_LOG_LEVEL_ERROR ? ANDROID_LOG_ERROR : ANDROID_LOG_WARN, TAG, "%s", text);
    }
}

Session *from_handle(jlong handle) { return reinterpret_cast<Session *>(handle); }

std::string bytes_to_string(JNIEnv *env, jbyteArray arr) {
    if (!arr) return {};
    const jsize n = env->GetArrayLength(arr);
    std::string out(static_cast<size_t>(n), '\0');
    if (n > 0) env->GetByteArrayRegion(arr, 0, n, reinterpret_cast<jbyte *>(out.data()));
    return out;
}

jbyteArray string_to_bytes(JNIEnv *env, const std::string &s) {
    jbyteArray arr = env->NewByteArray(static_cast<jsize>(s.size()));
    if (arr && !s.empty()) {
        env->SetByteArrayRegion(arr, 0, static_cast<jsize>(s.size()), reinterpret_cast<const jbyte *>(s.data()));
    }
    return arr;
}

// Length of the prefix of s that ends on a complete UTF-8 character.
// Tokens can split multi-byte characters (emoji, Tamil), so we hold back the tail.
size_t utf8_complete_len(const std::string &s) {
    const size_t n = s.size();
    for (size_t i = 1; i <= 4 && i <= n; i++) {
        const auto c = static_cast<unsigned char>(s[n - i]);
        if ((c & 0xC0) == 0x80) continue;  // continuation byte, keep looking for the lead byte
        size_t need = 1;
        if ((c & 0xE0) == 0xC0) need = 2;
        else if ((c & 0xF0) == 0xE0) need = 3;
        else if ((c & 0xF8) == 0xF0) need = 4;
        return i >= need ? n : n - i;
    }
    return n;
}

}  // namespace

extern "C" {

// Set from Kotlin when the person taps Cancel while a model is loading.
static std::atomic<bool> g_cancel_load{false};

// Reports model-loading progress (0..1) back to Kotlin. llama.cpp calls this on the loading thread.
struct LoadProgress {
    JNIEnv *env;
    jobject cb;
    jmethodID mid;
    int last;
};

static bool load_progress(float p, void *user) {
    auto *lp = static_cast<LoadProgress *>(user);
    int pct = static_cast<int>(p * 100.0f);
    if (lp->cb && pct != lp->last) {
        lp->last = pct;
        lp->env->CallVoidMethod(lp->cb, lp->mid, p);
        if (lp->env->ExceptionCheck()) lp->env->ExceptionClear();
    }
    return !g_cancel_load.load();  // false makes llama.cpp stop loading
}

JNIEXPORT void JNICALL
Java_com_engineerharish_pocketlm_engine_LlamaBridge_nativeCancelLoad(JNIEnv *, jobject) {
    g_cancel_load.store(true);
}

JNIEXPORT jlong JNICALL
Java_com_engineerharish_pocketlm_engine_LlamaBridge_nativeLoad(
        JNIEnv *env, jobject, jstring jpath, jint n_ctx, jint n_threads, jint n_gpu_layers, jobject progress) {
    std::call_once(g_backend_once, [] {
        llama_log_set(log_callback, nullptr);
        llama_backend_init();
    });

    const char *path = env->GetStringUTFChars(jpath, nullptr);
    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = n_gpu_layers;
    g_cancel_load.store(false);
    LoadProgress lp{env, progress, nullptr, -1};
    if (progress) {
        jclass pc = env->GetObjectClass(progress);
        lp.mid = env->GetMethodID(pc, "onProgress", "(F)V");
        if (!lp.mid) { env->ExceptionClear(); lp.cb = nullptr; }
        mp.progress_callback = load_progress;
        mp.progress_callback_user_data = &lp;
    }
    llama_model *model = llama_model_load_from_file(path, mp);
    env->ReleaseStringUTFChars(jpath, path);
    if (!model) {
        LOGE("Failed to load model");
        return 0;
    }

    llama_context_params cp = llama_context_default_params();
    cp.n_ctx = static_cast<uint32_t>(n_ctx);
    cp.n_batch = 512;
    cp.n_ubatch = 512;
    cp.n_threads = n_threads;
    cp.n_threads_batch = n_threads;
    llama_context *ctx = llama_init_from_model(model, cp);
    if (!ctx) {
        LOGE("Failed to create context");
        llama_model_free(model);
        return 0;
    }

    auto *s = new Session();
    s->model = model;
    s->ctx = ctx;
    s->vocab = llama_model_get_vocab(model);
    s->n_ctx = static_cast<int>(llama_n_ctx(ctx));
    s->n_batch = static_cast<int>(llama_n_batch(ctx));
    LOGI("Model loaded, n_ctx=%d threads=%d", s->n_ctx, n_threads);
    return reinterpret_cast<jlong>(s);
}

// Applies a LoRA fine-tune file on top of the loaded model. Returns true on success.
JNIEXPORT jboolean JNICALL
Java_com_engineerharish_pocketlm_engine_LlamaBridge_nativeAddLora(
        JNIEnv *env, jobject, jlong handle, jstring jpath, jfloat scale) {
    Session *s = from_handle(handle);
    if (!s) return JNI_FALSE;
    const char *path = env->GetStringUTFChars(jpath, nullptr);
    llama_adapter_lora *ad = llama_adapter_lora_init(s->model, path);
    env->ReleaseStringUTFChars(jpath, path);
    if (!ad) return JNI_FALSE;
    s->cached.clear();
    return llama_set_adapter_lora(s->ctx, ad, scale) == 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_engineerharish_pocketlm_engine_LlamaBridge_nativeFree(JNIEnv *, jobject, jlong handle) {
    Session *s = from_handle(handle);
    if (!s) return;
    if (s->mtmd) mtmd_free(s->mtmd);
    if (s->ctx) llama_free(s->ctx);
    if (s->model) llama_model_free(s->model);
    delete s;
}

// Loads the image projector file that goes with the model. Returns true if the model can now see images.
JNIEXPORT jboolean JNICALL
Java_com_engineerharish_pocketlm_engine_LlamaBridge_nativeLoadVision(
        JNIEnv *env, jobject, jlong handle, jstring jpath, jint n_threads) {
    Session *s = from_handle(handle);
    if (!s) return JNI_FALSE;
    if (s->mtmd) { mtmd_free(s->mtmd); s->mtmd = nullptr; }
    const char *path = env->GetStringUTFChars(jpath, nullptr);
    mtmd_context_params mp = mtmd_context_params_default();
    mp.use_gpu = false;
    mp.n_threads = n_threads;
    s->mtmd = mtmd_init_from_file(path, s->model, mp);
    env->ReleaseStringUTFChars(jpath, path);
    if (!s->mtmd) LOGE("Failed to load image projector");
    return s->mtmd != nullptr ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jbyteArray JNICALL
Java_com_engineerharish_pocketlm_engine_LlamaBridge_nativeDescribe(JNIEnv *env, jobject, jlong handle) {
    Session *s = from_handle(handle);
    if (!s) return nullptr;
    char desc[256];
    llama_model_desc(s->model, desc, sizeof(desc));
    std::string out = std::string(desc) + " · " +
                      std::to_string(llama_model_n_params(s->model) / 1000000) + "M params · ctx " +
                      std::to_string(s->n_ctx);
    return string_to_bytes(env, out);
}

// Turns a list of (role, content) messages into the prompt text the model expects,
// using the chat template stored inside the GGUF file.
JNIEXPORT jbyteArray JNICALL
Java_com_engineerharish_pocketlm_engine_LlamaBridge_nativeFormatChat(
        JNIEnv *env, jobject, jlong handle, jobjectArray jroles, jobjectArray jcontents) {
    Session *s = from_handle(handle);
    if (!s) return nullptr;

    const jsize n = env->GetArrayLength(jroles);
    std::vector<std::string> roles(n), contents(n);
    size_t total = 0;
    for (jsize i = 0; i < n; i++) {
        auto jr = static_cast<jstring>(env->GetObjectArrayElement(jroles, i));
        const char *r = env->GetStringUTFChars(jr, nullptr);
        roles[i] = r;
        env->ReleaseStringUTFChars(jr, r);
        env->DeleteLocalRef(jr);

        auto jc = static_cast<jbyteArray>(env->GetObjectArrayElement(jcontents, i));
        contents[i] = bytes_to_string(env, jc);
        env->DeleteLocalRef(jc);
        total += contents[i].size() + roles[i].size();
    }

    std::vector<llama_chat_message> msgs(n);
    for (jsize i = 0; i < n; i++) msgs[i] = {roles[i].c_str(), contents[i].c_str()};

    const char *tmpl = llama_model_chat_template(s->model, nullptr);
    std::vector<char> buf(total * 2 + 1024);
    int32_t len = llama_chat_apply_template(tmpl, msgs.data(), msgs.size(), true, buf.data(), static_cast<int32_t>(buf.size()));
    if (len < 0) {
        // Template not recognised: fall back to the common ChatML format.
        tmpl = "chatml";
        len = llama_chat_apply_template(tmpl, msgs.data(), msgs.size(), true, buf.data(), static_cast<int32_t>(buf.size()));
    }
    if (len < 0) return nullptr;
    if (static_cast<size_t>(len) > buf.size()) {
        buf.resize(static_cast<size_t>(len));
        len = llama_chat_apply_template(tmpl, msgs.data(), msgs.size(), true, buf.data(), static_cast<int32_t>(buf.size()));
        if (len < 0) return nullptr;
    }
    return string_to_bytes(env, std::string(buf.data(), static_cast<size_t>(len)));
}

// Runs the prompt and streams the reply. Calls callback.onToken(byte[]) for each
// complete piece of UTF-8 text; if it returns false, generation stops.
// Returns the number of generated tokens, or a negative error code.
JNIEXPORT jint JNICALL
Java_com_engineerharish_pocketlm_engine_LlamaBridge_nativeGenerate(
        JNIEnv *env, jobject, jlong handle, jbyteArray jprompt,
        jfloat temperature, jfloat top_p, jint top_k, jfloat repeat_penalty,
        jint max_tokens, jint seed, jbyteArray jimage, jobject callback) {
    Session *s = from_handle(handle);
    if (!s) return ERR_DECODE;

    const std::string prompt = bytes_to_string(env, jprompt);

    llama_memory_t mem = llama_get_memory(s->ctx);
    const std::string image = bytes_to_string(env, jimage);

    if (!image.empty() && s->mtmd) {
        // Prompt contains the media marker once; the image is encoded and fed in with the text.
        mtmd_bitmap *bmp = mtmd_helper_bitmap_init_from_buf(
                s->mtmd, reinterpret_cast<const unsigned char *>(image.data()), image.size());
        if (!bmp) return ERR_TOKENIZE;
        mtmd_input_chunks *chunks = mtmd_input_chunks_init();
        mtmd_input_text it{prompt.c_str(), true, true};
        const mtmd_bitmap *bitmaps[1] = {bmp};
        int32_t rc = mtmd_tokenize(s->mtmd, chunks, &it, bitmaps, 1);
        mtmd_bitmap_free(bmp);
        if (rc != 0) { mtmd_input_chunks_free(chunks); return ERR_TOKENIZE; }
        if (static_cast<int>(mtmd_helper_get_n_tokens(chunks)) + 8 > s->n_ctx) {
            mtmd_input_chunks_free(chunks);
            return ERR_TOO_LONG;
        }
        llama_memory_clear(mem, true);
        llama_pos n_past = 0;
        rc = mtmd_helper_eval_chunks(s->mtmd, s->ctx, chunks, 0, 0, s->n_batch, true, &n_past);
        mtmd_input_chunks_free(chunks);
        if (rc != 0) {
            llama_memory_clear(mem, true);
            s->cached.clear();
            return ERR_DECODE;
        }
        // Placeholder entries (-1) so the next text-only turn never reuses this cache.
        s->cached.assign(static_cast<size_t>(n_past), static_cast<llama_token>(-1));
    } else {
    // Tokenize the whole conversation.
    int n_prompt = -llama_tokenize(s->vocab, prompt.data(), static_cast<int32_t>(prompt.size()), nullptr, 0, true, true);
    if (n_prompt <= 0) return ERR_TOKENIZE;
    std::vector<llama_token> tokens(static_cast<size_t>(n_prompt));
    if (llama_tokenize(s->vocab, prompt.data(), static_cast<int32_t>(prompt.size()), tokens.data(), n_prompt, true, true) < 0) {
        return ERR_TOKENIZE;
    }
    if (n_prompt + 8 > s->n_ctx) return ERR_TOO_LONG;

    // Reuse the part of the conversation that is already in the cache.
    size_t n_keep = 0;
    while (n_keep < s->cached.size() && n_keep < tokens.size() && s->cached[n_keep] == tokens[n_keep]) n_keep++;
    if (n_keep == tokens.size()) n_keep--;  // always evaluate at least one token to get fresh logits

    if (!llama_memory_seq_rm(mem, 0, static_cast<llama_pos>(n_keep), -1)) {
        llama_memory_clear(mem, true);
        n_keep = 0;
    }
    s->cached.resize(n_keep);

    for (size_t i = n_keep; i < tokens.size(); i += static_cast<size_t>(s->n_batch)) {
        const auto n = static_cast<int32_t>(std::min(static_cast<size_t>(s->n_batch), tokens.size() - i));
        llama_batch batch = llama_batch_get_one(tokens.data() + i, n);
        if (llama_decode(s->ctx, batch) != 0) {
            llama_memory_clear(mem, true);
            s->cached.clear();
            return ERR_DECODE;
        }
        s->cached.insert(s->cached.end(), tokens.begin() + static_cast<long>(i), tokens.begin() + static_cast<long>(i + n));
    }
    }  // end of text-only path

    // Sampler chain: repeat penalty -> top-k -> top-p -> temperature -> pick.
    llama_sampler *smpl = llama_sampler_chain_init(llama_sampler_chain_default_params());
    llama_sampler_chain_add(smpl, llama_sampler_init_penalties(64, repeat_penalty, 0.0f, 0.0f));
    if (temperature <= 0.0f) {
        llama_sampler_chain_add(smpl, llama_sampler_init_greedy());
    } else {
        llama_sampler_chain_add(smpl, llama_sampler_init_top_k(top_k));
        llama_sampler_chain_add(smpl, llama_sampler_init_top_p(top_p, 1));
        llama_sampler_chain_add(smpl, llama_sampler_init_temp(temperature));
        llama_sampler_chain_add(smpl, llama_sampler_init_dist(static_cast<uint32_t>(seed)));
    }

    jclass cb_class = env->GetObjectClass(callback);
    jmethodID on_token = env->GetMethodID(cb_class, "onToken", "([B)Z");

    auto emit = [&](const std::string &text) -> bool {
        jbyteArray arr = string_to_bytes(env, text);
        const jboolean keep = env->CallBooleanMethod(callback, on_token, arr);
        env->DeleteLocalRef(arr);
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
            return false;
        }
        return keep == JNI_TRUE;
    };

    std::string pending;
    int n_gen = 0;
    bool keep_going = true;
    while (keep_going && n_gen < max_tokens && static_cast<int>(s->cached.size()) < s->n_ctx) {
        llama_token tok = llama_sampler_sample(smpl, s->ctx, -1);
        if (llama_vocab_is_eog(s->vocab, tok)) break;

        char piece[256];
        int len = llama_token_to_piece(s->vocab, tok, piece, sizeof(piece), 0, false);
        if (len > 0) pending.append(piece, static_cast<size_t>(len));
        n_gen++;

        const size_t ready = utf8_complete_len(pending);
        if (ready > 0) {
            keep_going = emit(pending.substr(0, ready));
            pending.erase(0, ready);
        }
        if (!keep_going) break;

        llama_batch batch = llama_batch_get_one(&tok, 1);
        if (llama_decode(s->ctx, batch) != 0) break;
        s->cached.push_back(tok);
    }
    if (!pending.empty() && keep_going) emit(pending);

    llama_sampler_free(smpl);
    env->DeleteLocalRef(cb_class);
    return n_gen;
}

}  // extern "C"
