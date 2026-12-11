/* ifconf: dump SIOCGIFCONF's entries (name, sa_len, family, bytes). */
#include <stdio.h>
#include <stddef.h>
#include <string.h>
#include <unistd.h>
#include <sys/ioctl.h>
#include <sys/socket.h>
#include <net/if.h>
int main(void)
{
  char buf[4096]; struct ifconf ifc; int s = socket(AF_INET, SOCK_DGRAM, 0);
  ifc.ifc_len = sizeof buf; ifc.ifc_buf = buf;
  if (s < 0 || ioctl(s, SIOCGIFCONF, (char *)&ifc) < 0) { perror("SIOCGIFCONF"); return 1; }
  printf("ifc_len %d, sizeof(struct ifreq) %d, ifr_ifru at %d\n", ifc.ifc_len, (int)sizeof(struct ifreq), (int)offsetof(struct ifreq, ifr_ifru));
  for (int off = 0; off < ifc.ifc_len; ) {
    struct ifreq *r = (struct ifreq *)(buf + off);
    struct sockaddr *sa = &r->ifr_addr;
    int len = sa->sa_len > sizeof(struct sockaddr) ? sa->sa_len : (int)sizeof(struct sockaddr);
    printf("at %4d: %-8.16s sa_len %3d family %3d :", off, r->ifr_name, sa->sa_len, sa->sa_family);
    for (int i = 0; i < sa->sa_len && i < 24; i++) printf(" %02x", ((unsigned char *)sa)[i]);
    printf("\n");
    off += offsetof(struct ifreq, ifr_ifru) + len;
  }
  close(s);
  return 0;
}
