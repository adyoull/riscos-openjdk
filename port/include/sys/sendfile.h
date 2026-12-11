/* OpenJDK RISC OS port: no sendfile; always fails (ENOSYS) so callers copy. */
#ifndef RISCOS_SYS_SENDFILE_H
#define RISCOS_SYS_SENDFILE_H
#include <errno.h>
#include <sys/types.h>
static inline ssize_t sendfile(int out, int in, off_t *off, size_t n)
{ (void)out; (void)in; (void)off; (void)n; errno = ENOSYS; return -1; }
#endif
