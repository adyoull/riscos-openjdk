# JOGL on RISC OS

JOGL 2.5.0 (OpenGL for Java) on OpenJDK for RISC OS, drawing through
riscos-mesa's EGL. RISC3D decides where the GL calls go: the GPU
(V3DRender on a Pi 4), Linux3D on RISC OS on Linux, or software (OSMesa).

- `gluegen-riscos.patch`: RISC OS is treated as Linux (ELF, UnixLib, dlopen).
- `jogl-riscos.patch`: RISC OS uses pure EGL (no X11). Its EGL bundles load
  `libMesaGPU.so.1`, `libOSMesa.so.8`, then `libEGL.so.1`, and find every
  GL function through `eglGetProcAddress`.
- `build-natives.sh`: builds `libgluegen_rt.so`, `libjogl_mobile.so` and
  `libjogl_desktop.so`.
- `javagl-link.sh`: links `bin.javagl`. crossdev's mixed `dlopen` can only
  open libraries loaded at start-up, so this launcher is linked with JOGL's
  libraries and Mesa's. Plain `java` doesn't load Mesa.
- `JoglCube.java`: a test (a spinning cube in a GLJPanel).

Status: being tested on the Pi.
