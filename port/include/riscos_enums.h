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

/* Generated: UnixLib enum constants as plain numbers, so the C preprocessor
 (and the JDK's Java constant generators) can see them. */
#ifndef RISCOS_ENUMS_H
#define RISCOS_ENUMS_H
#include <sys/socket.h>
#include <netinet/in.h>
#include <net/if.h>
#include <sys/resource.h>
#include <unistd.h>
#undef SOCK_STREAM
#define SOCK_STREAM 1
#undef SOCK_DGRAM
#define SOCK_DGRAM 2
#undef SOCK_RAW
#define SOCK_RAW 3
#undef SOCK_RDM
#define SOCK_RDM 4
#undef SOCK_SEQPACKET
#define SOCK_SEQPACKET 5
#undef MSG_OOB
#define MSG_OOB 1
#undef MSG_PEEK
#define MSG_PEEK 2
#undef MSG_DONTROUTE
#define MSG_DONTROUTE 4
#undef MSG_EOR
#define MSG_EOR 8
#undef MSG_TRUNC
#define MSG_TRUNC 16
#undef MSG_CTRUNC
#define MSG_CTRUNC 32
#undef MSG_WAITALL
#define MSG_WAITALL 64
#undef MSG_DONTWAIT
#define MSG_DONTWAIT 128
#undef MSG_NOSIGNAL
#define MSG_NOSIGNAL 1024
#undef SCM_RIGHTS
#define SCM_RIGHTS 1
#undef SCM_TIMESTAMP
#define SCM_TIMESTAMP 2
#undef SCM_CREDS
#define SCM_CREDS 3
#undef SO_DEBUG
#define SO_DEBUG 1
#undef SO_ACCEPTCONN
#define SO_ACCEPTCONN 2
#undef SO_REUSEADDR
#define SO_REUSEADDR 4
#undef SO_KEEPALIVE
#define SO_KEEPALIVE 8
#undef SO_DONTROUTE
#define SO_DONTROUTE 16
#undef SO_BROADCAST
#define SO_BROADCAST 32
#undef SO_USELOOPBACK
#define SO_USELOOPBACK 64
#undef SO_LINGER
#define SO_LINGER 128
#undef SO_OOBINLINE
#define SO_OOBINLINE 256
#undef SO_REUSEPORT
#define SO_REUSEPORT 512
#undef SO_SNDBUF
#define SO_SNDBUF 4097
#undef SO_RCVBUF
#define SO_RCVBUF 4098
#undef SO_SNDLOWAT
#define SO_SNDLOWAT 4099
#undef SO_RCVLOWAT
#define SO_RCVLOWAT 4100
#undef SO_SNDTIMEO
#define SO_SNDTIMEO 4101
#undef SO_RCVTIMEO
#define SO_RCVTIMEO 4102
#undef SO_ERROR
#define SO_ERROR 4103
#undef SO_STYLE
#define SO_STYLE 4104
#undef SO_TYPE
#define SO_TYPE 4104
#undef SHUT_RD
#define SHUT_RD 0
#undef SHUT_WR
#define SHUT_WR 1
#undef SHUT_RDWR
#define SHUT_RDWR 2
#undef IPPROTO_IP
#define IPPROTO_IP 0
#undef IPPROTO_HOPOPTS
#define IPPROTO_HOPOPTS 0
#undef IPPROTO_ICMP
#define IPPROTO_ICMP 1
#undef IPPROTO_IGMP
#define IPPROTO_IGMP 2
#undef IPPROTO_IPIP
#define IPPROTO_IPIP 4
#undef IPPROTO_TCP
#define IPPROTO_TCP 6
#undef IPPROTO_EGP
#define IPPROTO_EGP 8
#undef IPPROTO_PUP
#define IPPROTO_PUP 12
#undef IPPROTO_UDP
#define IPPROTO_UDP 17
#undef IPPROTO_IDP
#define IPPROTO_IDP 22
#undef IPPROTO_TP
#define IPPROTO_TP 29
#undef IPPROTO_DCCP
#define IPPROTO_DCCP 33
#undef IPPROTO_IPV6
#define IPPROTO_IPV6 41
#undef IPPROTO_ROUTING
#define IPPROTO_ROUTING 43
#undef IPPROTO_FRAGMENT
#define IPPROTO_FRAGMENT 44
#undef IPPROTO_RSVP
#define IPPROTO_RSVP 46
#undef IPPROTO_GRE
#define IPPROTO_GRE 47
#undef IPPROTO_ESP
#define IPPROTO_ESP 50
#undef IPPROTO_AH
#define IPPROTO_AH 51
#undef IPPROTO_ICMPV6
#define IPPROTO_ICMPV6 58
#undef IPPROTO_NONE
#define IPPROTO_NONE 59
#undef IPPROTO_DSTOPTS
#define IPPROTO_DSTOPTS 60
#undef IPPROTO_MTP
#define IPPROTO_MTP 92
#undef IPPROTO_ENCAP
#define IPPROTO_ENCAP 98
#undef IPPROTO_PIM
#define IPPROTO_PIM 103
#undef IPPROTO_COMP
#define IPPROTO_COMP 108
#undef IPPROTO_SCTP
#define IPPROTO_SCTP 132
#undef IPPROTO_UDPLITE
#define IPPROTO_UDPLITE 136
#undef IPPROTO_RAW
#define IPPROTO_RAW 255
#undef IFF_UP
#define IFF_UP 1
#undef IFF_BROADCAST
#define IFF_BROADCAST 2
#undef IFF_DEBUG
#define IFF_DEBUG 4
#undef IFF_LOOPBACK
#define IFF_LOOPBACK 8
#undef IFF_POINTOPOINT
#define IFF_POINTOPOINT 16
#undef IFF_NOTRAILERS
#define IFF_NOTRAILERS 32
#undef IFF_RUNNING
#define IFF_RUNNING 64
#undef IFF_NOARP
#define IFF_NOARP 128
#undef IFF_PROMISC
#define IFF_PROMISC 256
#undef IFF_ALLMULTI
#define IFF_ALLMULTI 512
#undef IFF_MASTER
#define IFF_MASTER 1024
#undef IFF_SLAVE
#define IFF_SLAVE 2048
#undef IFF_MULTICAST
#define IFF_MULTICAST 4096
#undef IFF_PORTSEL
#define IFF_PORTSEL 8192
#undef IFF_AUTOMEDIA
#define IFF_AUTOMEDIA 16384
#undef RLIMIT_CPU
#define RLIMIT_CPU 0
#undef RLIMIT_FSIZE
#define RLIMIT_FSIZE 1
#undef RLIMIT_CORE
#define RLIMIT_CORE 2
#undef RLIMIT_DATA
#define RLIMIT_DATA 3
#undef RLIMIT_STACK
#define RLIMIT_STACK 4
#undef RLIMIT_RSS
#define RLIMIT_RSS 5
#undef RLIMIT_MEMLOCK
#define RLIMIT_MEMLOCK 6
#undef RLIMIT_NPROC
#define RLIMIT_NPROC 7
#undef RLIMIT_NOFILE
#define RLIMIT_NOFILE 8
#undef RLIMIT_OFILE
#define RLIMIT_OFILE 8
#undef RLIMIT_NLIMITS
#define RLIMIT_NLIMITS 9
#undef RUSAGE_SELF
#define RUSAGE_SELF 0
#undef RUSAGE_CHILDREN
#define RUSAGE_CHILDREN (-1)
#undef _SC_PHYS_PAGES
#define _SC_PHYS_PAGES 27
#undef _SC_NPROCESSORS_ONLN
#define _SC_NPROCESSORS_ONLN 28
#undef _SC_NPROCESSORS_CONF
#define _SC_NPROCESSORS_CONF 29
#endif
