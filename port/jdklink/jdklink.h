/*
 * Copyright (c) 2026, Andrew Youll. All rights reserved.
 * Licensed as OpenJDK: GPL 2 with the Classpath Exception.
 *
 * libjdklink's own functions, beside JNI's (JNI_CreateJavaVM,
 * JNI_GetCreatedJavaVMs, JNI_GetDefaultJavaVMInitArgs in jni.h).
 */
#ifndef JDKLINK_H
#define JDKLINK_H
#ifdef __cplusplus
extern "C" {
#endif
/** Why JNI_CreateJavaVM failed ("" if it didn't), for the program to show:
    for example "Java needs !OpenJDK: install it, or open the directory that
    holds it, then try again". */
const char *jdklink_error(void);
/** For a program that is a Wimp task outside a TaskWindow: HOOK is called
    over and over while libjdklink waits (for the server to start, and for
    each reply), and must let other tasks run, for example by calling
    Wimp_Poll once with null events enabled. Set it before JNI_CreateJavaVM.
    The hook must not make JNI calls. (1.1) */
void jdklink_set_wait_hook(void (*hook)(void));
/** libjdklink's version, such as "1.0". */
const char *jdklink_version(void);
#ifdef __cplusplus
}
#endif
#endif
