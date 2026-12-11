/* OpenJDK RISC OS port: no System V shared memory; calls fail (ENOSYS). */
#ifndef RISCOS_SYS_SHM_H
#define RISCOS_SYS_SHM_H
#include <sys/ipc.h>
#include <errno.h>
#include <stddef.h>
#define SHM_HUGETLB 04000
#define SHM_RND 020000
#define SHM_REMAP 040000
struct shmid_ds { int shm_perm; size_t shm_segsz; };
static inline int shmget(key_t k, size_t s, int f) { (void)k; (void)s; (void)f; errno = ENOSYS; return -1; }
static inline void *shmat(int id, const void *a, int f) { (void)id; (void)a; (void)f; errno = ENOSYS; return (void *)-1; }
static inline int shmdt(const void *a) { (void)a; errno = ENOSYS; return -1; }
static inline int shmctl(int id, int c, struct shmid_ds *b) { (void)id; (void)c; (void)b; errno = ENOSYS; return -1; }
#endif
