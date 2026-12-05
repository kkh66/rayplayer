#include "tracking_filter.hpp"
#include <jni.h>
#include <new>

extern "C" JNIEXPORT jlong JNICALL
Java_com_lkh_rayplayer_tracking_HeadTracker_nativeCreate(JNIEnv* env, jobject) {
    auto* filter = new (std::nothrow) TrackingFilter();
    if (!filter) env->ThrowNew(env->FindClass("java/lang/OutOfMemoryError"), "Head tracker allocation failed");
    return reinterpret_cast<jlong>(filter);
}

extern "C" JNIEXPORT void JNICALL
Java_com_lkh_rayplayer_tracking_HeadTracker_nativeDestroy(JNIEnv*, jobject, jlong handle) {
    delete reinterpret_cast<TrackingFilter*>(handle);
}

// gyro in rad/s, accel in g, both in the app frame (X right, Y up, Z back). Output: w x y z.
extern "C" JNIEXPORT void JNICALL
Java_com_lkh_rayplayer_tracking_HeadTracker_nativeUpdate(JNIEnv* env, jobject, jlong handle,
        jlong timestamp, jfloat gx, jfloat gy, jfloat gz, jfloat ax, jfloat ay, jfloat az,
        jdoubleArray output) {
    auto* filter = reinterpret_cast<TrackingFilter*>(handle);
    double gyro[3] = {gx, gy, gz}, accel[3] = {ax, ay, az}, q[4];
    filter->update(timestamp, gyro, accel, nullptr);
    filter->quaternion(q);
    env->SetDoubleArrayRegion(output, 0, 4, q);
}
