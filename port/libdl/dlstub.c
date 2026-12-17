/* libdl for RISC OS programs built with riscos-crossdev.
 *
 * A static program has nothing to look up and nothing can be loaded into
 * it, so there dlopen() fails and dlerror() says why, which is how
 * programs behave when a plugin is missing. Without this, a build that
 * links -ldl (CMake's CMAKE_DL_LIBS, many configure scripts) failed with
 * "cannot find -ldl".
 *
 * A mixed program (docs/MIXED.md: linked -rdynamic, its shared libraries
 * loaded by ld-riscos/so/2) can look names up, as on Linux:
 *   - dlopen(NULL, ...) returns the program's handle; dlsym() on it, or on
 *     RTLD_DEFAULT, searches the program, then each library in the order
 *     ld-riscos loaded them;
 *   - dlopen("libfoo.so.1", ...) returns a library that is already loaded,
 *     matched by its SONAME or the last part of the name it was loaded
 *     by; dlsym() on it searches that library only. Loading a library
 *     that isn't loaded yet still fails: name it as the program's
 *     DT_NEEDED instead (link with it);
 *   - RTLD_NEXT searches the objects after the caller's;
 *   - dladdr() gives the object and the nearest exported name.
 * The objects come from ld-riscos's list (the r_debug that the program's
 * DT_DEBUG entry points to), as in crtmixed.c; names are found through
 * each object's ELF hash table, as ld-riscos does.
 *
 * Installed as libdl.a by toolchain/libdl/install.sh (run by make prebuilt
 * and make toolchain). The prototypes follow the toolchain's dlfcn.h.
 * Written for riscos-crossdev, after riscos-openttd's stub. MIT licence.
 * This copy (riscos-openjdk port/libdl) also maps libc.so and its companions
 * to the program's scope; offered back to riscos-crossdev.
 */
#include <dlfcn.h>
#include <stddef.h>
#include <string.h>

static const char *dl_error;

static void *fail(const char *why)
{
  dl_error = why;
  return NULL;
}

/* ld-riscos/so/2's structures, up to the fields used here (crtmixed.c). */
typedef struct { int d_tag; union { unsigned d_val, d_ptr; } d_un; } Elf32_Dyn;
typedef struct { unsigned st_name, st_value, st_size; unsigned char st_info, st_other; unsigned short st_shndx; } Elf32_Sym;
#define DT_NULL 0
#define DT_STRTAB 5
#define DT_SYMTAB 6
#define DT_SONAME 14
#define DT_DEBUG 21
#define SHN_UNDEF 0
#define STT_SECTION 3
#define STT_FILE 4
struct elf_resolve {
  char *loadaddr; char *libname; unsigned dynamic_addr;
  struct elf_resolve *next, *prev;
  int libtype; void *symbol_scope;
  unsigned short usage_count, init_flag;
  unsigned nbucket; unsigned *elf_buckets; unsigned nchain; unsigned *chains;
  unsigned dynamic_info[29]; unsigned dynamic_size; unsigned n_phent; void *ppnt;
  char *endaddr;
};
struct r_debug { int r_version; struct elf_resolve *r_map; };

extern Elf32_Dyn _DYNAMIC[] __attribute__((weak));
extern char __executable_start[] __attribute__((weak)), _end[] __attribute__((weak));

/* The handle dlopen(NULL) returns: the program and everything loaded. */
static char global_scope;

static struct elf_resolve *objects(void)
{
  if (_DYNAMIC)
    for (Elf32_Dyn *d = _DYNAMIC; d->d_tag != DT_NULL; d++)
      if (d->d_tag == DT_DEBUG && d->d_un.d_ptr)
        return ((struct r_debug *) d->d_un.d_ptr)->r_map;
  return NULL;
}

static int has_symbols(const struct elf_resolve *t)
{
  return t->nbucket && t->dynamic_info[DT_SYMTAB] && t->dynamic_info[DT_STRTAB];
}

static const Elf32_Sym *symtab(const struct elf_resolve *t)
{
  return (const Elf32_Sym *) (t->loadaddr + t->dynamic_info[DT_SYMTAB]);
}

static const char *strtab(const struct elf_resolve *t)
{
  return t->loadaddr + t->dynamic_info[DT_STRTAB];
}

static unsigned long elf_hash(const char *name)
{
  unsigned long h = 0, g;
  while (*name) {
    h = (h << 4) + (unsigned char) *name++;
    if ((g = h & 0xf0000000))
      h ^= g >> 24;
    h &= ~g;
  }
  return h;
}

/* NAME's address in T, or NULL if T doesn't define it. */
static void *lookup(const struct elf_resolve *t, const char *name, unsigned long h)
{
  if (!has_symbols(t))
    return NULL;
  const Elf32_Sym *sym = symtab(t);
  const char *str = strtab(t);
  for (unsigned i = t->elf_buckets[h % t->nbucket]; i; i = t->chains[i])
    if (sym[i].st_shndx != SHN_UNDEF && strcmp(str + sym[i].st_name, name) == 0)
      return t->loadaddr + sym[i].st_value;
  return NULL;
}

/* The program's start and end; a library's load address and end of text. */
static int contains(const struct elf_resolve *t, const struct elf_resolve *map, const char *addr)
{
  if (t == map && __executable_start)
    return addr >= __executable_start && addr < _end;
  return addr >= t->loadaddr && addr < t->endaddr;
}

/* Does T go by NAME? Its SONAME, or the name it was loaded by: in full,
   or the last part of a path in either form (/SharedLibs:/lib/libfoo.so.1,
   SharedLibs:lib.libfoo/so/1 has no .so: the leaf names are compared
   after turning RISC OS's /s into .s). */
static int named(const struct elf_resolve *t, const char *name)
{
  const char *b = strrchr(name, '/');
  b = b ? b + 1 : name;
  /* The SONAME, against the whole name or its leaf: a program that opens
     its libraries by path (/App/lib/libfoo.so, as OpenJDK does) finds them
     whatever name ld-riscos loaded them by (found by the OpenJDK port). */
  unsigned so = t->dynamic_info[DT_SONAME];
  if (so && t->dynamic_info[DT_STRTAB] &&
      (strcmp(strtab(t) + so, name) == 0 || strcmp(strtab(t) + so, b) == 0))
    return 1;
  if (!t->libname)
    return 0;
  if (strcmp(t->libname, name) == 0)
    return 1;
  const char *a = strrchr(t->libname, '/');
  a = a ? a + 1 : t->libname;
  if (strcmp(a, b) == 0)
    return 1;
  /* RISC OS form: the leaf after the last '.' or ':' (MyLibs:libfoo/so,
     through LD_LIBRARY_PATH), with '/' for '.' */
  const char *r = strrchr(t->libname, '.'), *c = strrchr(t->libname, ':');
  if (c && (!r || c > r))
    r = c;
  if (r && strchr(r, '/')) {
    r++;
    size_t n = strlen(r);
    if (n == strlen(b)) {
      for (size_t i = 0; i < n; i++)
        if (r[i] != (b[i] == '.' ? '/' : b[i]))
          return 0;
      return 1;
    }
  }
  return 0;
}

static struct elf_resolve *loaded(void *handle)
{
  for (struct elf_resolve *t = objects(); t; t = t->next)
    if (t == handle)
      return t;
  return NULL;
}

void *dlopen(const char *filename, int flag)
{
  (void)flag;
  struct elf_resolve *map = objects();
  if (!map) {
    if (filename == NULL)
      return fail("dlopen: no symbol table: RISC OS programs are linked statically");
    return fail("dlopen: RISC OS programs are linked statically; no library can be loaded at run time");
  }
  dl_error = NULL;
  if (filename == NULL)
    return &global_scope;
  for (struct elf_resolve *t = map->next; t; t = t->next)
    if (named(t, filename))
      return t;
  /* (OpenJDK's copy) The C library and its companions are in the program
     itself (UnixLib): libc.so, libm.so, libpthread.so, libdl.so, librt.so
     and libutil.so, with or without a version, name the program's scope,
     so a JNA program's Native.load("c") finds UnixLib's functions. */
  {
    static const char *const in_program[] = { "libc", "libm", "libpthread", "libdl", "librt", "libutil" };
    const char *leaf = filename, *p;
    for (p = filename; *p; p++)
      if (*p == '/' || *p == ':')
        leaf = p + 1;
    for (size_t i = 0; i < sizeof in_program / sizeof in_program[0]; i++) {
      size_t n = strlen(in_program[i]);
      if (strncmp(leaf, in_program[i], n) == 0 && strncmp(leaf + n, ".so", 3) == 0 &&
          (leaf[n + 3] == 0 || leaf[n + 3] == '.'))
        return &global_scope;
    }
  }
  return fail("dlopen: the library isn't loaded, and a mixed program can only open the libraries "
              "it was linked with (riscos-crossdev docs/MIXED.md)");
}

void *dlsym(void *handle, const char *symbol)
{
  struct elf_resolve *map = objects(), *from = map;
  if (!map)
    return fail("dlsym: RISC OS programs are linked statically; no symbols can be looked up");
  unsigned long h = elf_hash(symbol);
  if (handle != RTLD_DEFAULT && handle != &global_scope && handle != RTLD_NEXT) {
    struct elf_resolve *t = loaded(handle);
    if (!t)
      return fail("dlsym: not a handle from dlopen");
    void *p = lookup(t, symbol, h);
    return p ? (dl_error = NULL, p) : fail("dlsym: the library doesn't define that name");
  }
  if (handle == RTLD_NEXT) {
    const char *caller = __builtin_return_address(0);
    for (from = map; from && !contains(from, map, caller); from = from->next)
      ;
    from = from ? from->next : NULL;
  }
  for (struct elf_resolve *t = from; t; t = t->next) {
    void *p = lookup(t, symbol, h);
    if (p) {
      dl_error = NULL;
      return p;
    }
  }
  return fail("dlsym: no loaded object defines that name (a mixed program's own names are "
              "only there if it was linked -rdynamic)");
}

int dlclose(void *handle)
{
  if (objects() && (handle == &global_scope || loaded(handle)))
    return 0;
  dl_error = "dlclose: not a handle from dlopen";
  return -1;
}

const char *dlerror(void)
{
  const char *e = dl_error;
  dl_error = NULL;
  return e;
}

int dladdr(void *address, Dl_info *info)
{
  struct elf_resolve *map = objects(), *t;
  const char *addr = address;
  for (t = map; t && !contains(t, map, addr); t = t->next)
    ;
  if (!t)
    return 0;
  info->dli_fname = t->libname ? t->libname : "";
  info->dli_fbase = t == map && __executable_start ? __executable_start : t->loadaddr;
  info->dli_sname = NULL;
  info->dli_saddr = NULL;
  if (has_symbols(t)) {
    const Elf32_Sym *sym = symtab(t);
    const char *str = strtab(t);
    for (unsigned i = 1; i < t->nchain; i++) {
      int type = sym[i].st_info & 0xf;
      const char *at = t->loadaddr + sym[i].st_value;
      if (sym[i].st_shndx == SHN_UNDEF || type == STT_SECTION || type == STT_FILE || !str[sym[i].st_name])
        continue;
      if (at <= addr && (!info->dli_saddr || at > (const char *) info->dli_saddr)) {
        info->dli_sname = str + sym[i].st_name;
        info->dli_saddr = (void *) at;
      }
    }
  }
  return 1;
}
