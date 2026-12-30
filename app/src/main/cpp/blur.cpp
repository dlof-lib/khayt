// Fast box blur for the picture maker. Three passes look close to a Gaussian blur.
#include <jni.h>
#include <algorithm>
#include <cstdint>
#include <vector>

namespace {

// Blurs one line of ARGB pixels in place using a sliding window.
void blurLine(uint32_t *p, int n, int stride, int r, std::vector<uint32_t> &tmp) {
    for (int i = 0; i < n; i++) tmp[i] = p[i * stride];
    int sum[4] = {0, 0, 0, 0};
    auto add = [&](uint32_t c, int sign) {
        for (int k = 0; k < 4; k++) sum[k] += sign * static_cast<int>((c >> (8 * k)) & 0xFF);
    };
    for (int i = -r; i <= r; i++) add(tmp[std::clamp(i, 0, n - 1)], 1);
    const int size = 2 * r + 1;
    for (int i = 0; i < n; i++) {
        uint32_t out = 0;
        for (int k = 0; k < 4; k++) out |= static_cast<uint32_t>(sum[k] / size) << (8 * k);
        p[i * stride] = out;
        add(tmp[std::clamp(i - r, 0, n - 1)], -1);
        add(tmp[std::clamp(i + r + 1, 0, n - 1)], 1);
    }
}

}  // namespace

extern "C" JNIEXPORT void JNICALL
Java_com_stringlite_app_Blur_apply(JNIEnv *env, jclass, jintArray pixels, jint w, jint h, jint radius) {
    if (w <= 0 || h <= 0 || radius <= 0) return;
    if (static_cast<int64_t>(w) * h > env->GetArrayLength(pixels)) return;
    std::vector<uint32_t> tmp(std::max(w, h));
    jint *data = env->GetIntArrayElements(pixels, nullptr);
    if (data == nullptr) return;
    auto *p = reinterpret_cast<uint32_t *>(data);
    for (int pass = 0; pass < 3; pass++) {
        for (int y = 0; y < h; y++) blurLine(p + static_cast<size_t>(y) * w, w, 1, radius, tmp);
        for (int x = 0; x < w; x++) blurLine(p + x, h, w, radius, tmp);
    }
    env->ReleaseIntArrayElements(pixels, data, 0);
}
