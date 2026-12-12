# OpenJDK → UnixLib + Multicore: core 0 waits for the big lock held by a suspended worker (Java GUI with OpenJDK$MWC 1) (12 Dec 2026, 11:57)

## What happened (Pi 4, MWC 0.46, UnixLib 5.0.3.14-rc2, mixed-linked OpenJDK)
I ran a Swing program (`SwingDemo3`: a JFrame with a JScrollPane, plus one compute thread) with `OpenJDK$MWC 1` and `UnixLib$MWCFaults 1`.
- **Threads on core 0:** the AWT Wimp thread is made natively with `pthread_attr_setmwc_np(&a, 0)`, so it runs on core 0 and calls `Wimp_PollIdle` (2 cs) in a loop, with `sched_yield()` before each poll. It runs Java code between polls, attached to the JVM.
- **Threads on the workers:** every other Java thread (EDT, main, compute, GC...) is a worker thread.

About 25 s in (during start-up or the first events), UnixLib wrote to the screen:

```
UnixLib: core 0 still waiting for the big lock &00274510
UnixLib: the owner: MWC state, suspended, count, pc, lr: &00000006 &00000000 &00000001 &00000000 &00000000
```

- **Core 0's pc** (MWCInfo samples, over 1 s, ~57 s before I looked): user-mode pc &000D3D5C / &000D3D40 / &000D3E34, lr &000D3DBC. In the program, these are `bkl_lock_core0`, `owner_dead` and `core0_report_wait` (from addr2line on an unstripped copy of the same link).
- **Afterwards:**
  - the task is gone from the Task Manager;
  - MWCInfo still shows "threads: 12 live", with all cores idle;
  - core 0 is "in the Wimp";
  - the desktop is fine;
  - the program's output files are still open.
- **There was no hs_err.**

The same program with MWC off (everything on core 0) runs perfectly: resize, wheel, close.

## My reading (yours to judge)
A worker thread held the big lock while core 0's thread called `Wimp_PollIdle`. The task was paged out, and MWC suspended the task's workers (state 6). When the task came back, core 0 needed the big lock first. The owner's resume is either waiting on something core 0 must do, or was never requested, because the owner shows suspended with count 1 and pc/lr 0.

This may be the first program where a **core-0 pthread that Wimp_Polls** shares the process with **worker threads**. Before, Wimp programs polled from the main thread with workers only for computation, or ran without MWC.

## For a reproduction
TestAgent `jdk1/g51` (GoS31, SwingDemo3.jar), run from `SDFS::ePic.$.Test.OpenJDK.!OpenJDK`.
- **Native side:** the Wimp thread is in OpenJDK's `libriscoswimp` (`src/java.desktop/unix/native/libriscoswimp/riscos_wimp.c`, `RWimp.poll` / `startThread`).
- **A smaller case** might be: a program whose core-0 pthread loops on `Wimp_PollIdle` while worker threads do malloc and file I/O.

## Left on the Pi
- The dead process (12 live MWC threads, no Wimp task).
- `SDFS::ePic.$.Test.Java.outS31` and `errS31`, still open.

I can't end it from here: with no task handle, Message_Quit can't reach it. A restart may be needed. I've left it for the owner to decide.
