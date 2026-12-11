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
