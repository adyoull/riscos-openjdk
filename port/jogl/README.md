# JOGL on RISC OS

JOGL 2.5.0 (OpenGL for Java) on OpenJDK for RISC OS, drawing through
riscos-mesa's EGL. RISC3D decides where the GL calls go: the GPU
(V3DRender on a Pi 4), Linux3D on RISC OS on Linux, or software (OSMesa).

- `gluegen-riscos.patch`: RISC OS is treated as Linux (ELF, UnixLib, dlopen).
- `jogl-riscos.patch`: RISC OS uses pure EGL (no X11). Its EGL bundles load
  `libMesaGPU.so.1`, `libOSMesa.so.8`, then `libEGL.so.1`, and find every
  GL function through `eglGetProcAddress`. JAWT is skipped (AWT/Swing use
  GLJPanel, which draws offscreen), and desktop GL profiles use the EGL
  factory, as there is no GLX one.
- `build-natives.sh`: builds `libgluegen_rt.so`, `libjogl_mobile.so` and
  `libjogl_desktop.so`.
- `javagl-link.sh`: links `bin.javagl`. crossdev's mixed `dlopen` can only
  open libraries loaded at start-up, so this launcher is linked with JOGL's
  libraries and Mesa's. Plain `java` doesn't load Mesa.
- `JoglCube.java`: a test, a spinning cube: `JoglCube secs [fps] [canvas]`
  (a GLJPanel, or with `canvas` a GLCanvas). It prints the toolkit's
  pacing counts at the end.
- **GLCanvas** (patches 0040–0042 in OpenJDK, `RISCOSJAWTWindow` here):
  drawn straight into the Wimp window, as an EGL surface in the work area at
  the canvas's place (riscos-mesa's EGL_WORK_AREA_*_RISCOS). There is no
  native JAWT: the toolkit's "riscos.glview" desktop property gives the
  window, the place, a window lock (held around each eglSwapBuffers) and
  plots the surface in its redraws (eglPlotSurfaceRISCOS). Each frame JOGL's
  EGL surface asks the view whether the canvas moved or resized, and a new
  EGL surface is made at the new place (tested: window dragged half off the
  screen and back, toggled to full screen 1918x1179 and back).

Running it (the jars from the host Ant build, the natives in JOGL2):

    Set javagl$LD$Env "LD_LIBRARY_PATH=/OpenJDKLib:;/JOGLLib:;/MesaLibs:"
    <OpenJDK$Dir>.bin.javagl -Djava.library.path=/<JOGL natives dir> -cp gluegen-rt.jar;jogl-all.jar;app.jar App

Tested on the Pi 4 (13 Dec 2026): GL_RENDERER V3D 4.2.14.0, GL 2.1
Mesa 26.1.6 (GLES 3.1 too), all in hardware through RISC3D. JoglCube at
320x240, asked for 60 fps: GLJPanel 49 fps, GLCanvas 42 fps (with the
toolkit's adaptive polling, 0042; before it 33 and 23). Known: a crash in
libEGL at exit, after the program has finished (handed to MESA); NEWT
isn't done. A GLCanvas inside a ScrollPane follows the scroll but isn't
clipped to the viewport: a work-area EGL surface draws its whole rectangle,
so part of it can cover the scroll bars (untested; GLJPanel has no such
limit). Give javagl a WimpSlot of 8000K: each program keeps its own copy
of the shared libraries' data in its slot, and with Mesa's that's over
4000K ("Insufficient memory for application" otherwise; 20.3.5-29's
libMesaGPU tipped it over). MesaLibs 20.3.5-29 fixes the crash at exit
(tested on the Pi 4, 17 Dec 2026).
