/* OpenJDK RISC OS port: functions UnixLib doesn't provide, linked into every
   program and library (riscos_compat.o is on the link line, maybe twice: so every definition is weak). */
#include <errno.h>
#include <string.h>
#include <stdio.h>
#include <stdlib.h>
#include <stdint.h>

/* -fstack-protector support (UnixLib has no libssp). */
__attribute__((weak)) uintptr_t __stack_chk_guard = 0x5aa5c33cu;
__attribute__((weak)) void __stack_chk_fail(void)
{
  fputs("OpenJDK: stack smashing detected\n", stderr);
  abort();
}

/* BSD flock: RISC OS has no file locks between programs; always succeeds.
   (Failing instead would make every JVM warn and drop its perfdata file;
   the cost of succeeding is that two JVMs at once could each take the
   other's hsperfdata file for stale, which only affects jstat-style tools.) */
__attribute__((weak)) int flock(int fd, int op)
{
  (void)fd; (void)op;
  return 0;
}

/* The XSI strerror_r (glibc's __xpg_strerror_r). */
__attribute__((weak)) int __xpg_strerror_r(int errnum, char *buf, size_t len)
{
  int saved = errno;             /* strerror sets EINVAL for unknown numbers */
  const char *s = strerror(errnum);
  errno = saved;
  if (len == 0)
    return ERANGE;
  strncpy(buf, s ? s : "Unknown error", len - 1);
  buf[len - 1] = '\0';
  return 0;
}

