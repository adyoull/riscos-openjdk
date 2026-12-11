/* OpenJDK RISC OS port: there are no Linux system calls. The numbers are
   Linux's (ARM EABI) so code compiles; syscall() answers gettid and fails
   everything else with ENOSYS, so callers take their fallback paths. */
#ifndef RISCOS_SYS_SYSCALL_H
#define RISCOS_SYS_SYSCALL_H
#include <errno.h>
#include <stdint.h>
#include <pthread.h>
#define SYS_gettid 224
#define SYS_futex 240
#define SYS_futex_time64 422
#define SYS_get_mempolicy 320
#define SYS_getcpu 345
#define SYS_membarrier 389
#define SYS_memfd_create 385
#define SYS_fallocate 352
#define __NR_gettid SYS_gettid
#ifdef __cplusplus
extern "C++" {
#endif
static inline long syscall(long n, ...) {
  if (n == SYS_gettid) return (long)(intptr_t)pthread_self();
  errno = ENOSYS;
  return -1;
}
#ifdef __cplusplus
}
#endif
#endif
