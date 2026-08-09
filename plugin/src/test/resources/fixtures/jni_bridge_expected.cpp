#if defined(__ANDROID__) || defined(JNI_H_AVAILABLE)
#include <jni.h>
#include "secrets.h"

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_test_jni_NativeSecrets_nativeMY_1SECRET(JNIEnv *env, jobject thiz) {
    return env->NewStringUTF(secrets::MY_SECRET().c_str());
}

}
#endif
