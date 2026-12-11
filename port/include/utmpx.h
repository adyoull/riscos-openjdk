/* OpenJDK RISC OS port: no login records; the list is always empty. */
#ifndef RISCOS_UTMPX_H
#define RISCOS_UTMPX_H
#include <sys/time.h>
struct utmpx { char ut_line[32]; struct timeval ut_tv; };
static inline void setutxent(void) {}
static inline struct utmpx *getutxent(void) { return 0; }
static inline void endutxent(void) {}
#endif
