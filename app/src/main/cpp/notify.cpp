#include <jni.h>
#include "notify_plan.h"

extern "C" JNIEXPORT jintArray JNICALL
Java_com_stringlite_app_NoticePlan_plan(JNIEnv *env, jclass, jintArray kinds, jint hour, jint from,
                                        jint to, jint maxLoud) {
    const jsize n = env->GetArrayLength(kinds);
    std::vector<jint> raw(n);
    env->GetIntArrayRegion(kinds, 0, n, raw.data());
    const std::vector<int> out = khayt::plan({raw.begin(), raw.end()}, hour, from, to, maxLoud);
    const std::vector<jint> back(out.begin(), out.end());
    jintArray result = env->NewIntArray(n);
    if (result != nullptr) env->SetIntArrayRegion(result, 0, n, back.data());
    return result;
}
