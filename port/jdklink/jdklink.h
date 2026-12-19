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
/** (1.3) As jdklink_set_wait_hook, but HOOK is told how long the current
    wait has lasted, in centiseconds (from when the request was sent, or
    the server was started). A desktop program can then poll at once while
    a wait is short and rest (Wimp_PollIdle with a deadline) once it's
    long. It takes the place of a hook set with jdklink_set_wait_hook. */
void jdklink_set_wait_hook2(void (*hook)(unsigned waited_cs));
/** (1.3) Non-zero once the connection to JDKLink's server is lost (it was
    quit, or stopped). Calls then fail (NULL or 0) until DestroyJavaVM and
    a new JNI_CreateJavaVM; jdklink_error() says so, with the words "link
    server was quit". */
int jdklink_lost(void);
/* (1.3) DestroyJavaVM sends BYE and closes the connection without waiting
   for a reply, so a program can call it as it quits, even once it no longer
   polls the Wimp; the server's log then says "clean". */
/* (1.4) FindClass and the Get*MethodID / Get*FieldID calls on a class found
   by name are cached for the connection: FindClass's result is then a
   global reference that DeleteLocalRef leaves alone. Set JDKLink$NoCache to
   turn caching off. */
/** libjdklink's version, such as "1.0". */
const char *jdklink_version(void);
#ifdef __cplusplus
}
#endif
#endif
