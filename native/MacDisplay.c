#include <CoreGraphics/CoreGraphics.h>
#include <jni.h>

JNIEXPORT jint JNICALL Java_MacDisplay_modeScale(JNIEnv *env, jclass type, jint displayID) {
    (void)env;
    (void)type;
    CGDisplayModeRef mode = CGDisplayCopyDisplayMode((CGDirectDisplayID)displayID);
    if (!mode) return 0;
    size_t width = CGDisplayModeGetWidth(mode);
    size_t height = CGDisplayModeGetHeight(mode);
    size_t pixelsWide = CGDisplayModeGetPixelWidth(mode);
    size_t pixelsHigh = CGDisplayModeGetPixelHeight(mode);
    CGDisplayModeRelease(mode);
    if (width && height && pixelsWide == 2 * width && pixelsHigh == 2 * height) return 2;
    return 0;
}
