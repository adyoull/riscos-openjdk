/* jdklinkhold SECONDS: connects to JDKLink's server and holds the connection
   in one long call (Thread.sleep), then says how it ended. For testing the
   server's client list, its log, and quitting while a program is connected. */
#include <stdio.h>
#include <stdlib.h>
#include <jni.h>
#include "../jdklink.h"

int main(int argc, char **argv)
{
    JavaVM *vm;
    JNIEnv *env;
    JavaVMInitArgs a = { JNI_VERSION_1_8, 0, NULL, 0 };
    long ms = (argc > 1 ? atol(argv[1]) : 30) * 1000L;
    if (JNI_CreateJavaVM(&vm, (void **) &env, &a) != 0) {
        printf("JNI_CreateJavaVM: %s\n", jdklink_error());
        return 1;
    }
    printf("connected; holding for %ld s\n", ms / 1000);
    fflush(stdout);
    jclass t = (*env)->FindClass(env, "java/lang/Thread");
    jmethodID s = (*env)->GetStaticMethodID(env, t, "sleep", "(J)V");
    (*env)->CallStaticVoidMethod(env, t, s, (jlong) ms);
    jclass m = (*env)->FindClass(env, "java/lang/Math");
    printf("after the call: FindClass %s; jdklink_error \"%s\"\n", m ? "worked" : "gave NULL", jdklink_error());
    (*vm)->DestroyJavaVM(vm);
    return 0;
}
