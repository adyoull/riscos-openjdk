/* OpenJDK RISC OS port: no System V IPC. */
#ifndef RISCOS_SYS_IPC_H
#define RISCOS_SYS_IPC_H
#include <sys/types.h>
#define IPC_PRIVATE ((key_t)0)
#define IPC_CREAT 01000
#define IPC_RMID 0
#endif
