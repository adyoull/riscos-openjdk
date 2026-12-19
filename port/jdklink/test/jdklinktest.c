/* jdklinktest: JNI through libjdklink, as GNU Octave's ov-java.cc uses it.
   Prints "ok N name" or "FAIL N name" a check, then "jdklinktest: P passed, F failed". */
#include <stdio.h>
#include <string.h>
#include <stdlib.h>
#include <sys/time.h>
#include <jni.h>
#include "../jdklink.h"
#ifdef __riscos__
#include <kernel.h>
#include <swis.h>
/* "desktop": a Wimp task outside a TaskWindow, as GNU Octave's desktop is;
   the wait hook polls the Wimp once */
static int wimp_block[64];
static void poll_once(void) { _swix(Wimp_Poll, _INR(0, 1), 0, wimp_block); }
#endif


static int pass, fail, num;
static void check(int ok, const char *what) { num++; if (ok) pass++; else fail++; printf("%s %d %s\n", ok ? "ok" : "FAIL", num, what); fflush(stdout); }

int main(int argc, char **argv)
{
    JavaVM *vm; JNIEnv *env; JavaVMInitArgs a; JavaVMOption o[3];
    char cp[512];
    snprintf(cp, sizeof cp, "-Djava.class.path=%s", argc > 1 ? argv[1] : ".");
    o[0].optionString = cp; o[1].optionString = "-Xrs"; o[2].optionString = "-Xmx64m";
    a.version = JNI_VERSION_1_6; a.nOptions = 3; a.options = o; a.ignoreUnrecognized = JNI_FALSE;
    printf("jdklink %s\n", jdklink_version());
#ifdef __riscos__
    if (argc > 2 && strcmp(argv[2], "desktop") == 0) {
        static const int messages[] = { 0 };
        _swix(Wimp_Initialise, _INR(0, 3), 380, 0x4B534154, "JDKLink test", messages);
        jdklink_set_wait_hook(poll_once);
        printf("desktop task, with a wait hook\n");
    }
#endif
    if (JNI_CreateJavaVM(&vm, (void **) &env, &a) != 0) { printf("no Java: %s\n", jdklink_error()); return 1; }
    check(1, "JNI_CreateJavaVM");
    { JNIEnv *e2 = NULL; check((*vm)->GetEnv(vm, (void **) &e2, JNI_VERSION_1_6) == 0 && e2 == env, "GetEnv 1.6"); }
    check((*env)->GetVersion(env) >= JNI_VERSION_1_8, "GetVersion");

    /* java.util.ArrayList */
    jclass al = (*env)->FindClass(env, "java/util/ArrayList");
    jmethodID ctor = (*env)->GetMethodID(env, al, "<init>", "()V");
    jmethodID add = (*env)->GetMethodID(env, al, "add", "(Ljava/lang/Object;)Z");
    jmethodID size = (*env)->GetMethodID(env, al, "size", "()I");
    jmethodID get = (*env)->GetMethodID(env, al, "get", "(I)Ljava/lang/Object;");
    jmethodID ts = (*env)->GetMethodID(env, al, "toString", "()Ljava/lang/String;");
    jobject list = (*env)->NewObject(env, al, ctor);
    check(list != NULL, "NewObject ArrayList");
    jstring hello = (*env)->NewStringUTF(env, "hello \xc3\xa9");
    check((*env)->CallBooleanMethod(env, list, add, hello) == JNI_TRUE, "CallBooleanMethod add");
    (*env)->CallBooleanMethod(env, list, add, (*env)->NewStringUTF(env, "world"));
    check((*env)->CallIntMethod(env, list, size) == 2, "CallIntMethod size");
    jobject s0 = (*env)->CallObjectMethod(env, list, get, 0);
    const char *u = (*env)->GetStringUTFChars(env, (jstring) s0, NULL);
    check(u && strcmp(u, "hello \xc3\xa9") == 0, "GetStringUTFChars round trip");
    (*env)->ReleaseStringUTFChars(env, (jstring) s0, u);
    jstring all = (*env)->CallObjectMethod(env, list, ts);
    u = (*env)->GetStringUTFChars(env, all, NULL);
    check(u && strcmp(u, "[hello \xc3\xa9, world]") == 0, "toString");
    (*env)->ReleaseStringUTFChars(env, all, u);
    check((*env)->IsInstanceOf(env, list, (*env)->FindClass(env, "java/util/List")), "IsInstanceOf List");
    check((*env)->GetStringLength(env, hello) == 7, "GetStringLength");

    /* static calls and every argument type */
    jclass math = (*env)->FindClass(env, "java/lang/Math");
    jmethodID max = (*env)->GetStaticMethodID(env, math, "max", "(II)I");
    jmethodID sq = (*env)->GetStaticMethodID(env, math, "sqrt", "(D)D");
    check((*env)->CallStaticIntMethod(env, math, max, 3, 9) == 9, "Math.max(II)");
    check((*env)->CallStaticDoubleMethod(env, math, sq, 2.25) == 1.5, "Math.sqrt(D)");
    jclass lng = (*env)->FindClass(env, "java/lang/Long");
    jmethodID lsum = (*env)->GetStaticMethodID(env, lng, "sum", "(JJ)J");
    check((*env)->CallStaticLongMethod(env, lng, lsum, (jlong) 5000000000LL, (jlong) 1) == 5000000001LL, "Long.sum(JJ)");
    jclass flt = (*env)->FindClass(env, "java/lang/Float");
    jmethodID fmax = (*env)->GetStaticMethodID(env, flt, "max", "(FF)F");
    check((*env)->CallStaticFloatMethod(env, flt, fmax, 1.5f, 2.5f) == 2.5f, "Float.max(FF)");
    jclass chr = (*env)->FindClass(env, "java/lang/Character");
    jmethodID up = (*env)->GetStaticMethodID(env, chr, "toUpperCase", "(C)C");
    check((*env)->CallStaticCharMethod(env, chr, up, (jchar) 'q') == 'Q', "Character.toUpperCase(C)");

    /* the test class: constructor, fields, mixed arguments */
    jclass lt = (*env)->FindClass(env, "LinkTest");
    check(lt != NULL && !(*env)->ExceptionCheck(env), "FindClass LinkTest (class path)");
    if (lt) {
        jobject t = (*env)->NewObject(env, lt, (*env)->GetMethodID(env, lt, "<init>", "(D)V"), 21.0);
        jfieldID vf = (*env)->GetFieldID(env, lt, "value", "D");
        check((*env)->GetDoubleField(env, t, vf) == 21.0, "GetDoubleField");
        (*env)->SetDoubleField(env, t, vf, 4.5);
        check((*env)->CallDoubleMethod(env, t, (*env)->GetMethodID(env, lt, "twice", "()D")) == 9.0, "SetDoubleField + call");
        jfieldID cf = (*env)->GetStaticFieldID(env, lt, "counter", "I");
        check((*env)->GetStaticIntField(env, lt, cf) == 7, "GetStaticIntField");
        (*env)->SetStaticIntField(env, lt, cf, 8);
        check((*env)->GetStaticIntField(env, lt, cf) == 8, "SetStaticIntField");
        jfieldID nf = (*env)->GetFieldID(env, lt, "name", "Ljava/lang/String;");
        jstring nm = (*env)->GetObjectField(env, t, nf);
        u = (*env)->GetStringUTFChars(env, nm, NULL);
        check(u && strcmp(u, "start") == 0, "GetObjectField String");
        (*env)->ReleaseStringUTFChars(env, nm, u);
        jmethodID mix = (*env)->GetMethodID(env, lt, "mix", "(IJDFCSBZLjava/lang/String;)Ljava/lang/String;");
        jstring r = (*env)->CallObjectMethod(env, t, mix, -3, (jlong) 1234567890123LL, 0.25, 1.5f,
                                             (jchar) 'x', (jshort) -7, (jbyte) 12, JNI_TRUE, (*env)->NewStringUTF(env, "end"));
        u = (*env)->GetStringUTFChars(env, r, NULL);
        check(u && strcmp(u, "-3,1234567890123,0.25,1.5,x,-7,12,true,end") == 0, "nine argument types (varargs)");
        if (u && strcmp(u, "-3,1234567890123,0.25,1.5,x,-7,12,true,end")) printf("  got %s\n", u);
        (*env)->ReleaseStringUTFChars(env, r, u);
        jvalue v[9];
        v[0].i = 1; v[1].j = 2; v[2].d = 3; v[3].f = 4; v[4].c = 'y'; v[5].s = 6; v[6].b = 7; v[7].z = JNI_FALSE; v[8].l = NULL;
        r = (*env)->CallObjectMethodA(env, t, mix, v);
        u = (*env)->GetStringUTFChars(env, r, NULL);
        check(u && strcmp(u, "1,2,3.0,4.0,y,6,7,false,null") == 0, "jvalue arguments (A form)");
        (*env)->ReleaseStringUTFChars(env, r, u);

        /* arrays */
        jlongArray la = (*env)->NewLongArray(env, 4);
        jlong lv[4] = { 1, 2, 3, 4000000000LL };
        (*env)->SetLongArrayRegion(env, la, 0, 4, lv);
        check((*env)->CallStaticLongMethod(env, lt, (*env)->GetStaticMethodID(env, lt, "sum", "([J)J"), la) == 4000000006LL, "SetLongArrayRegion + static call");
        jdoubleArray da = (*env)->NewDoubleArray(env, 3);
        jdouble dv[3] = { 1.5, -2.0, 3.25 }, dr[3] = { 0, 0, 0 };
        (*env)->SetDoubleArrayRegion(env, da, 0, 3, dv);
        (*env)->GetDoubleArrayRegion(env, da, 0, 3, dr);
        check(memcmp(dv, dr, sizeof dv) == 0 && (*env)->GetArrayLength(env, da) == 3, "double array region");
        jintArray ia = (*env)->NewIntArray(env, 5);
        jint *ie = (*env)->GetIntArrayElements(env, ia, NULL);
        for (int i = 0; i < 5; i++) ie[i] = i * i;
        (*env)->ReleaseIntArrayElements(env, ia, ie, 0);
        jint ir[5];
        (*env)->GetIntArrayRegion(env, ia, 0, 5, ir);
        check(ir[4] == 16 && ir[2] == 4, "GetIntArrayElements written back");
        jbyteArray ba = (*env)->NewByteArray(env, 3);
        jbyte *bc = (*env)->GetPrimitiveArrayCritical(env, ba, NULL);
        bc[1] = 99;
        (*env)->ReleasePrimitiveArrayCritical(env, ba, bc, 0);
        jbyte br[3];
        (*env)->GetByteArrayRegion(env, ba, 0, 3, br);
        check(br[1] == 99, "GetPrimitiveArrayCritical");
        jclass strc = (*env)->FindClass(env, "java/lang/String");
        jobjectArray oa = (*env)->NewObjectArray(env, 2, strc, NULL);
        (*env)->SetObjectArrayElement(env, oa, 1, hello);
        check((*env)->GetObjectArrayElement(env, oa, 0) == NULL && (*env)->IsSameObject(env, (*env)->GetObjectArrayElement(env, oa, 1), hello), "object array");

        /* exceptions */
        (*env)->CallStaticVoidMethod(env, lt, (*env)->GetStaticMethodID(env, lt, "boom", "(Ljava/lang/String;)V"), (*env)->NewStringUTF(env, "on purpose"));
        check((*env)->ExceptionCheck(env), "ExceptionCheck after a throw");
        jthrowable ex = (*env)->ExceptionOccurred(env);
        check(ex != NULL && (*env)->IsInstanceOf(env, ex, (*env)->FindClass(env, "java/lang/IllegalStateException")), "ExceptionOccurred's class");
        (*env)->ExceptionClear(env);
        check(!(*env)->ExceptionCheck(env), "ExceptionClear");
        jstring msg = (*env)->CallObjectMethod(env, ex, (*env)->GetMethodID(env, (*env)->GetObjectClass(env, ex), "getMessage", "()Ljava/lang/String;"));
        u = (*env)->GetStringUTFChars(env, msg, NULL);
        check(u && strcmp(u, "on purpose") == 0, "the exception's message");
        (*env)->ReleaseStringUTFChars(env, msg, u);
    }
    check((*env)->FindClass(env, "no/such/Klass") == NULL && (*env)->ExceptionCheck(env), "FindClass of a missing class");
    (*env)->ExceptionClear(env);
    jclass integer = (*env)->FindClass(env, "java/lang/Integer");
    (*env)->CallStaticIntMethod(env, integer, (*env)->GetStaticMethodID(env, integer, "parseInt", "(Ljava/lang/String;)I"), (*env)->NewStringUTF(env, "x"));
    check((*env)->ExceptionCheck(env), "NumberFormatException");
    (*env)->ExceptionClear(env);
    check((*env)->GetStaticIntField(env, integer, (*env)->GetStaticFieldID(env, integer, "MAX_VALUE", "I")) == 2147483647, "Integer.MAX_VALUE");

    /* references */
    jobject g = (*env)->NewGlobalRef(env, list);
    check((*env)->GetObjectRefType(env, g) == JNIGlobalRefType && (*env)->IsSameObject(env, g, list), "NewGlobalRef");
    (*env)->DeleteGlobalRef(env, g);
    (*env)->PushLocalFrame(env, 16);
    jobject in = (*env)->NewStringUTF(env, "kept");
    jobject kept = (*env)->PopLocalFrame(env, in);
    u = (*env)->GetStringUTFChars(env, kept, NULL);
    check(u && strcmp(u, "kept") == 0 && (*env)->GetObjectRefType(env, in) == JNIInvalidRefType, "Push/PopLocalFrame");
    (*env)->ReleaseStringUTFChars(env, kept, u);
    (*env)->DeleteLocalRef(env, list);

    /* many calls: the round trip */
    {
        jmethodID abs = (*env)->GetStaticMethodID(env, math, "abs", "(I)I");
        long t = 0;
        struct timeval t0, t1;
        gettimeofday(&t0, NULL);
        for (int i = 0; i < 2000; i++) t += (*env)->CallStaticIntMethod(env, math, abs, -i);
        gettimeofday(&t1, NULL);
        check(t == 1999000L, "2000 calls");
        long us = (t1.tv_sec - t0.tv_sec) * 1000000L + (t1.tv_usec - t0.tv_usec);
        printf("  2000 calls: %ld ms, %ld us a call\n", us / 1000, us / 2000);
    }
    {
        /* a long call (about a second of work): the server's task must keep
           running it, not give it a slice now and then */
        struct timeval t0, t1;
        jmethodID pr = (*env)->GetStaticMethodID(env, lt, "primes", "(I)I");
        gettimeofday(&t0, NULL);
        jint n = (*env)->CallStaticIntMethod(env, lt, pr, 2000000);
        gettimeofday(&t1, NULL);
        check(n == 148933, "a long call (primes below 2000000)");
        printf("  long call: %ld ms\n", ((t1.tv_sec - t0.tv_sec) * 1000000L + (t1.tv_usec - t0.tv_usec)) / 1000);
    }
    {
        /* GNU Octave's pattern: each call looks its class and method up
           again, and deletes the class's local ref (1.4 caches both) */
        struct timeval t0, t1;
        long t = 0, us;
        int ok = 1;
        gettimeofday(&t0, NULL);
        for (int i = 0; i < 200; i++) {
            jclass m = (*env)->FindClass(env, "java/lang/Math");
            jmethodID a = m ? (*env)->GetStaticMethodID(env, m, "abs", "(I)I") : NULL;
            if (a == NULL) { ok = 0; break; }
            t += (*env)->CallStaticIntMethod(env, m, a, -i);
            (*env)->DeleteLocalRef(env, m);
        }
        gettimeofday(&t1, NULL);
        check(ok && t == 19900L, "200 lookups and calls, class deleted each time");
        us = (t1.tv_sec - t0.tv_sec) * 1000000L + (t1.tv_usec - t0.tv_usec);
        printf("  200 lookups and calls: %ld ms, %ld us each\n", us / 1000, us / 200);
    }
    check((*vm)->DestroyJavaVM(vm) == 0, "DestroyJavaVM");
    printf("jdklinktest: %d passed, %d failed\n", pass, fail);
    return fail != 0;
}
