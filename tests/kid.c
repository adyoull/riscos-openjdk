#include <stdio.h>
int main (int argc, char **argv)
{
  printf ("kid says hi:");
  for (int i = 1; i < argc; i++)
    printf (" [%s]", argv[i]);
  printf ("\n");
  fprintf (stderr, "kid to stderr\n");
  return 7;
}
