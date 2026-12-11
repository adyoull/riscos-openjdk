/*
 * Copyright (c) 2026, Andrew Youll. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Oracle designates this
 * particular file as subject to the "Classpath" exception as provided
 * by Oracle in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */

/*
 * ucontext.h: sigcontext structure adapted from Linux headers
 */

#ifndef _UCONTEXT_H
#define _UCONTEXT_H	1

#include <unixlib/types.h>
#include <signal.h>

typedef int greg_t;

/* Number of general registers.  OpenJDK port: mcontext_t is struct
   sigcontext (as in newer Linux), so HotSpot's arm_* names work. */
#define NGREG   18

/* Container for all general registers.  */
typedef greg_t gregset_t[NGREG];

/* OpenJDK port: the R0..R15 enum of UnixLib's ucontext.h is left out
   (it clashes with HotSpot's ARM register names; glibc uses REG_R0..). */

/* Structure to describe FPU registers.  */
typedef struct fpregset
  {
  } fpregset_t;


#define PC(ctx) (ctx.arm_pc)

/*
 * Signal context structure - contains the state of the registers
 * at the time of the signal. Valid for SIGSEGV, SIGBUS and SIGILL.
 */
struct sigcontext {
	unsigned long arm_r0;
	unsigned long arm_r1;
	unsigned long arm_r2;
	unsigned long arm_r3;
	unsigned long arm_r4;
	unsigned long arm_r5;
	unsigned long arm_r6;
	unsigned long arm_r7;
	unsigned long arm_r8;
	unsigned long arm_r9;
	unsigned long arm_r10;
	unsigned long arm_fp;
	unsigned long arm_ip;
	unsigned long arm_sp;
	unsigned long arm_lr;
	unsigned long arm_pc;
	unsigned long arm_cpsr;
	unsigned long fault_address;
};

typedef struct sigcontext mcontext_t;

/* OpenJDK port: UnixLib passes a handler's third argument as a pointer
   to its struct sigcontext itself, so uc_mcontext must come first. The
   other members aren't filled in by UnixLib. */
typedef struct _ucontext_t
{
  mcontext_t uc_mcontext;
  struct _ucontext_t *uc_link;
  sigset_t uc_sigmask;
  void *uc_stack;
} ucontext_t;

#endif
