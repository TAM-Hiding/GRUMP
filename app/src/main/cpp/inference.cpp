#include <jni.h>
#include "llama.h"
#include <memory>
#include <mutex>
#include <string>
#include <vector>

static std::once_flag initialized;

extern "C" JNIEXPORT jlong JNICALL Java_dev_strgzr_grump_LocalModel_open(JNIEnv *env, jobject, jstring path) {
    std::call_once(initialized, llama_backend_init);
    const char *name = env->GetStringUTFChars(path, nullptr);
    if (!name) return 0;
    auto params = llama_model_default_params();
    params.n_gpu_layers = 0;
    auto *model = llama_model_load_from_file(name, params);
    env->ReleaseStringUTFChars(path, name);
    return reinterpret_cast<jlong>(model);
}

extern "C" JNIEXPORT void JNICALL Java_dev_strgzr_grump_LocalModel_close(JNIEnv *, jobject, jlong handle) {
    llama_model_free(reinterpret_cast<llama_model *>(handle));
}

extern "C" JNIEXPORT jbyteArray JNICALL Java_dev_strgzr_grump_LocalModel_generate(JNIEnv *env, jobject, jlong handle, jbyteArray input, jobject cancelled) {
    auto *model = reinterpret_cast<llama_model *>(handle);
    const auto *vocab = llama_model_get_vocab(model);
    const int length = env->GetArrayLength(input);
    std::string prompt(length, ' ');
    env->GetByteArrayRegion(input, 0, length, reinterpret_cast<jbyte *>(prompt.data()));
    const auto get = env->GetMethodID(env->GetObjectClass(cancelled), "get", "()Z");
    auto stop = [&]() { return env->CallBooleanMethod(cancelled, get) == JNI_TRUE; };
    auto params = llama_context_default_params();
    params.n_ctx = 1536;
    params.n_batch = 256;
    params.n_threads = 3;
    params.n_threads_batch = 3;
    std::vector<llama_token> tokens(params.n_ctx);
    int n = llama_tokenize(vocab, prompt.data(), length, tokens.data(), tokens.size(), false, true);
    if (n <= 0 || n + 90 > static_cast<int>(params.n_ctx) || stop()) return nullptr;
    std::unique_ptr<llama_context, decltype(&llama_free)> ctx(llama_init_from_model(model, params), llama_free);
    if (!ctx) return nullptr;
    for (int i = 0; i < n; i += params.n_batch) {
        if (stop() || llama_decode(ctx.get(), llama_batch_get_one(tokens.data()+i, std::min(n-i, static_cast<int>(params.n_batch))))) return nullptr;
    }
    std::unique_ptr<llama_sampler, decltype(&llama_sampler_free)> sampler(llama_sampler_chain_init(llama_sampler_chain_default_params()), llama_sampler_free);
    llama_sampler_chain_add(sampler.get(), llama_sampler_init_top_k(40));
    llama_sampler_chain_add(sampler.get(), llama_sampler_init_top_p(.90f, 1));
    llama_sampler_chain_add(sampler.get(), llama_sampler_init_temp(.7f));
    llama_sampler_chain_add(sampler.get(), llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
    std::string output;
    for (int i = 0; i < 90; ++i) {
        if (stop()) return nullptr;
        auto token = llama_sampler_sample(sampler.get(), ctx.get(), -1);
        if (llama_vocab_is_eog(vocab, token)) break;
        char piece[512];
        int count = llama_token_to_piece(vocab, token, piece, sizeof(piece), 0, false);
        if (count < 0) return nullptr;
        output.append(piece,count);
        if (llama_decode(ctx.get(), llama_batch_get_one(&token,1))) return nullptr;
    }
    auto bytes = env->NewByteArray(output.size());
    if (bytes) env->SetByteArrayRegion(bytes,0,output.size(),reinterpret_cast<const jbyte *>(output.data()));
    return bytes;
}
