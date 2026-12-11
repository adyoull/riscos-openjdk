/* OpenJDK RISC OS port: no prctl; always fails (ENOSYS). */
#ifndef RISCOS_SYS_PRCTL_H
#define RISCOS_SYS_PRCTL_H
#include <errno.h>
#define PR_SET_NAME 15
#define PR_GET_NAME 16
#define PR_SET_TIMERSLACK 29
#define PR_GET_TIMERSLACK 30
#ifdef __cplusplus
extern "C++" {
#endif
static inline int prctl(int option, ...) { (void)option; errno = ENOSYS; return -1; }
#ifdef __cplusplus
}
#endif
#endif
