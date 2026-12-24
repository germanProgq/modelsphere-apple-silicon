#import <AppKit/AppKit.h>
#include <jni.h>

JNIEXPORT void JNICALL Java_HiddenWindow_hide(JNIEnv *env, jclass type, jlong ptr) {
    NSWindow *window = (__bridge NSWindow *)(void *)ptr;
    dispatch_sync(dispatch_get_main_queue(), ^{
        if (![window isKindOfClass:NSWindow.class]) abort();
        window.alphaValue = 0;
        window.ignoresMouseEvents = YES;
        window.animationBehavior = NSWindowAnimationBehaviorNone;
        window.collectionBehavior |= NSWindowCollectionBehaviorIgnoresCycle;
    });
}
