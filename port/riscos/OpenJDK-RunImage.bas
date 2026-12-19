REM >!RunImage  OpenJDK for RISC OS: its icon bar icon, Info box and Java details
REM Copyright (c) 2026, Andrew Youll. GPLv2 + Classpath Exception, as OpenJDK.
REM Double-clicking !OpenJDK puts it on the icon bar, as RISC OS programs are:
REM Menu gives Info (the Info box), Java details, Licences, Help, the User
REM guide, Quit OpenJDKLink (JDKLink's server, when it runs) and Quit;
REM Select opens the Java details window: what this Java is and can do, and
REM what it finds on this computer (for bug reports: Show as text).
port$ = "@PORT@"
DIM b% 2048, msgs% 16, txt% 16384, val% 64
DIM dl$(40), dv$(40)
msgs%!0 = 0
REM one copy: if OpenJDK is on the icon bar already, leave it at that
IF FNrunning("OpenJDK") THEN END
SYS "Wimp_Initialise", 380, &4B534154, "OpenJDK", msgs% TO , task%
infow% = 0 : detw% = 0 : quit% = FALSE : tp% = 0 : dn% = 0
PROCcds
PROCiconbar
PROCmenu
PROCinfobox
tinfo% = tp%
ON ERROR PROCerror
REPEAT
  SYS "Wimp_Poll", &1831, b% TO reason%
  CASE reason% OF
    WHEN 2 : SYS "Wimp_OpenWindow", , b%
    WHEN 3 : SYS "Wimp_CloseWindow", , b%
    WHEN 6 : PROCclick
    WHEN 9 : PROCmenusel
    WHEN 17, 18 : IF b%!16 = 0 THEN quit% = TRUE
  ENDCASE
UNTIL quit%
SYS "Wimp_CloseDown", task%, &4B534154
END

REM Class data sharing (faster start-up): the archive of OpenJDK's own
REM classes is made (in a TaskWindow, a few seconds) only when there isn't
REM one, or it's older than lib.modules (after an update it no longer fits)
DEF PROCcds
LOCAL a$, m$
a$ = "<OpenJDK$Dir>.lib.server.classes/jsa"
m$ = "<OpenJDK$Dir>.lib.modules"
IF FNnewer(m$, a$) THEN SYS "Wimp_StartTask", "TaskWindow ""<OpenJDK$Dir>.bin.java -Xshare:dump"" -wimpslot 4000K -name ""OpenJDK: preparing"" -quit"
ENDPROC

REM TRUE if a$ is newer than b$, or b$ isn't there
DEF FNnewer(a$, b$)
LOCAL ta%, la%, tb%, lb%, ea%, eb%
SYS "XOS_File", 17, a$ TO ta%, , la%, ea%
SYS "XOS_File", 17, b$ TO tb%, , lb%, eb%
IF tb% <> 1 THEN =TRUE
IF ta% <> 1 THEN =FALSE
IF (la% AND &FF) <> (lb% AND &FF) THEN =(la% AND &FF) > (lb% AND &FF)
=(ea% EOR &80000000) > (eb% EOR &80000000)

DEF PROCerror
LOCAL e%
e% = b% + 1024
!e% = ERR
$(e% + 4) = REPORT$ + " (line " + STR$ERL + ")" + CHR$0
SYS "Wimp_ReportError", e%, 3, "OpenJDK" TO , r%
IF r% = 2 THEN SYS "Wimp_CloseDown", task%, &4B534154 : END
ENDPROC

DEF PROCiconbar
LOCAL i%
i% = b% + 256
!i% = -1
i%!4 = 0 : i%!8 = 0 : i%!12 = 68 : i%!16 = 68
i%!20 = &17003002
$(i% + 24) = "!openjdk"
SYS "Wimp_CreateIcon", , i% TO ibar%
ENDPROC

REM ---- text kept for icons (indirected), in txt% ----
DEF FNt(s$)
LOCAL p%
IF tp% + LEN(s$) + 1 > 16384 THEN tp% = 0
p% = txt% + tp%
$p% = s$
tp% += LEN(s$) + 1
=p%

DEF FNwidth(s$)
LOCAL w%
$val% = LEFT$(s$, 60)
SYS "XWimp_TextOp", 1, val%, 0 TO w% ;f%
IF f% AND 1 THEN w% = 16 * LEN(s$)
=w%

REM ---- the icon bar menu ----
DEF PROCmenu
DIM menu% 28 + 24 * 7
$menu% = "OpenJDK"
menu%?12 = 7 : menu%?13 = 2 : menu%?14 = 7 : menu%?15 = 0
menu%!16 = 280 : menu%!20 = 44 : menu%!24 = 0
PROCitem(0, 0, "Info")
PROCitem(1, 0, "Java details...")
PROCitem(2, 0, "Licences...")
PROCitem(3, 0, "Help")
PROCitem(4, 2, "User guide")
PROCitem(5, 0, "Quit OpenJDKLink")
PROCitem(6, &80, "Quit")
ENDPROC

DEF PROCitem(n%, f%, t$)
LOCAL p%
p% = menu% + 28 + 24 * n%
p%!0 = f% : p%!4 = -1
IF LEN(t$) < 12 THEN
  p%!8 = &07000021 : $(p% + 12) = t$
ELSE
  REM longer than a menu item holds: indirected
  p%!8 = &07000121 : p%!12 = FNt(t$) : p%!16 = -1 : p%!20 = LEN(t$) + 1
ENDIF
ENDPROC

DEF PROCclick
LOCAL x%, but%, win%, icon%
x% = b%!0 : but% = b%!8 : win% = b%!12 : icon% = b%!16
IF win% = -2 THEN
  IF but% = 2 THEN PROCopenmenu(x%) ELSE PROCdetails(-1, -1)
  ENDPROC
ENDIF
IF win% = detw% AND detw% <> 0 THEN
  IF icon% = showi% THEN PROCastext
  IF icon% = legali% THEN OSCLI("Filer_OpenDir <OpenJDK$Dir>.legal")
ENDIF
ENDPROC

DEF PROCopenmenu(x%)
PROCinfobox
menu%!(28 + 4) = infow%
REM Quit OpenJDKLink is shaded when it isn't running
IF FNtask("OpenJDKLink") <> 0 THEN menu%!(28 + 24 * 5 + 8) = menu%!(28 + 24 * 5 + 8) AND NOT (1 << 22) ELSE menu%!(28 + 24 * 5 + 8) = menu%!(28 + 24 * 5 + 8) OR (1 << 22)
SYS "Wimp_CreateMenu", , menu%, x% - 64, 96 + 44 * 7
ENDPROC

DEF PROCmenusel
LOCAL adj%, px%, py%, sel%
sel% = b%!0
SYS "Wimp_GetPointerInfo", , b% + 1024
px% = b%!1024 : py% = b%!1028
adj% = (b%!(1024 + 8) AND 1) <> 0
CASE sel% OF
  WHEN 1 : PROCdetails(px%, py%)
  WHEN 2 : OSCLI("Filer_OpenDir <OpenJDK$Dir>.legal")
  WHEN 3 : OSCLI("Filer_Run <OpenJDK$Dir>.!Help")
  WHEN 4 : PROCguide
  WHEN 5 : PROCquitlink
  WHEN 6 : quit% = TRUE
ENDCASE
IF adj% AND NOT quit% THEN SYS "Wimp_CreateMenu", , menu%, 0, 0
ENDPROC

REM ---- the Info box, as RISC OS programs have ----
REM The User Guide (for OpenJDK and RiscJAR): a web page, opened in the
REM browser the Filer knows for HTML
DEF PROCguide
LOCAL e%
IF NOT FNexists("<OpenJDK$Dir>.Guide.index/html") THEN PROCtell("The User Guide isn't in this copy of !OpenJDK (it should be in !OpenJDK.Guide).") : ENDPROC
IF NOT FNvarexists("Alias$@RunType_FAF") THEN PROCtell("To read the User Guide, a web browser (NetSurf, for example) must have been seen by the Filer. Its file is !OpenJDK.Guide.index/html.") : ENDPROC
OSCLI("Filer_Run <OpenJDK$Dir>.Guide.index/html")
ENDPROC

DEF PROCtell(t$)
LOCAL e%
e% = b% + 1536
!e% = 0
$(e% + 4) = t$ + CHR$0
SYS "Wimp_ReportError", e%, 1, "OpenJDK"
ENDPROC

DEF PROCinfobox
IF infow% <> 0 THEN ENDPROC
LOCAL l$(), v$()
DIM l$(5), v$(5)
l$(0) = "Name:" : v$(0) = "OpenJDK"
l$(1) = "Purpose:" : v$(1) = "Java for RISC OS"
l$(2) = "Author:" : v$(2) = "Oracle and contributors; RISC OS port: Andrew Youll"
l$(3) = "Licence:" : v$(3) = "GPL 2 with the Classpath Exception"
l$(4) = "Version:" : v$(4) = FNrelease("JAVA_VERSION") + ", RISC OS port " + port$
infow% = FNrows("About this program", l$(), v$(), 5, 0, -1, -1)
ENDPROC

REM A window of rows: a right-aligned label, a grey slabbed value. Labels
REM that end without ":" and have no value are section headings. With
REM buttons% the window has a close icon and the two buttons at the foot.
DEF FNrows(title$, l$(), v$(), n%, buttons%, px%, py%)
LOCAL w%, ic%, i%, wid%, lw%, h%, y1%, f%, x%, d%, sw%, sh%, xe%, ye%, vf%
lw% = 152 : wid% = 0
FOR i% = 0 TO n% - 1
  x% = FNwidth(v$(i%))
  IF x% > wid% THEN wid% = x%
  IF v$(i%) <> "" OR RIGHT$(l$(i%), 1) = ":" THEN
    x% = FNwidth(l$(i%)) + 24
    IF x% > lw% THEN lw% = x%
  ENDIF
NEXT
x% = lw% + 8 + wid% + 32 + 12
IF x% < 480 THEN x% = 480
h% = 52 * n% + 16
IF buttons% THEN h% += 72
w% = b%
REM centred on px%, py% (or the screen), kept clear of the edges and the icon
REM bar (an Info box opens where the Wimp puts its submenu)
SYS "OS_ReadModeVariable", -1, 11 TO , , sw%
SYS "OS_ReadModeVariable", -1, 4 TO , , xe%
SYS "OS_ReadModeVariable", -1, 12 TO , , sh%
SYS "OS_ReadModeVariable", -1, 5 TO , , ye%
sw% = (sw% + 1) << xe% : sh% = (sh% + 1) << ye%
IF px% < 0 THEN px% = sw% DIV 2 : py% = sh% DIV 2
w%!0 = px% - x% DIV 2 : w%!4 = py% - h% DIV 2
IF w%!0 + x% > sw% - 40 THEN w%!0 = sw% - 40 - x%
IF w%!0 < 0 THEN w%!0 = 0
IF w%!4 + h% > sh% - 40 THEN w%!4 = sh% - 40 - h%
IF w%!4 < 96 + 40 THEN w%!4 = 96 + 40
w%!8 = w%!0 + x% : w%!12 = w%!4 + h%
w%!16 = 0 : w%!20 = 0 : w%!24 = -1
IF buttons% THEN w%!28 = &87000012 ELSE w%!28 = &84000012
w%?32 = 7 : w%?33 = 2 : w%?34 = 7 : w%?35 = 1 : w%?36 = 3 : w%?37 = 1 : w%?38 = 12 : w%?39 = 0
w%!40 = 0 : w%!44 = -h% : w%!48 = x% : w%!52 = 0
w%!56 = &119
w%!60 = 3 << 12
w%!64 = 1 : w%!68 = 0
w%!72 = FNt(title$) : w%!76 = -1 : w%!80 = LEN(title$) + 1
ic% = w% + 88 : d% = 0
FOR i% = 0 TO n% - 1
  y1% = -8 - 52 * i%
  IF v$(i%) = "" AND RIGHT$(l$(i%), 1) <> ":" THEN
    REM a section heading, across the window
    PROCicon(ic%, 16, y1% - 44, x% - 12, y1%, &17000111, l$(i%), "")
    ic% += 32 : d% += 1
  ELSE
    PROCicon(ic%, 8, y1% - 44, lw%, y1%, &17000311, l$(i%), "")
    ic% += 32 : d% += 1
    IF buttons% THEN vf% = &17000135 ELSE vf% = &1700013D
    PROCicon(ic%, lw% + 8, y1% - 44, x% - 12, y1%, vf%, v$(i%), "R2")
    ic% += 32 : d% += 1
  ENDIF
NEXT
IF buttons% THEN
  y1% = -h% + 72
  showi% = d%
  PROCicon(ic%, x% - 476, y1% - 56, x% - 248, y1% - 8, &1700313D, "Show as text", "R5,3")
  ic% += 32 : d% += 1
  legali% = d%
  PROCicon(ic%, x% - 236, y1% - 56, x% - 16, y1% - 8, &1700313D, "Licences...", "R5,3")
  ic% += 32 : d% += 1
ENDIF
w%!84 = d%
SYS "Wimp_CreateWindow", , w% TO f%
=f%

DEF PROCicon(p%, x0%, y0%, x1%, y1%, f%, t$, v$)
p%!0 = x0% : p%!4 = y0% : p%!8 = x1% : p%!12 = y1% : p%!16 = f%
p%!20 = FNt(t$)
IF v$ = "" THEN p%!24 = -1 ELSE p%!24 = FNt(v$)
p%!28 = LEN(t$) + 1
ENDPROC

REM ---- Java details: what this Java is, and what it finds here ----
REM Style Guide: a dialogue box chosen from a menu opens centred on the
REM pointer (kept on the screen); from the icon bar icon, centred on the screen
DEF PROCdetails(px%, py%)
LOCAL s$
tp% = tinfo% : dn% = 0
PROCrow("Java", "")
PROCrow("Version:", FNrelease("JAVA_VERSION") + ", RISC OS port " + port$)
PROCrow("Virtual machine:", "HotSpot, C1 compiler, Serial garbage collector")
PROCrow("Modules:", STR$FNmodules + " (java.base, java.desktop, javac, jshell...)")
IF FNexists("<OpenJDK$Dir>.lib.server.classes/jsa") THEN s$ = "Ready" ELSE s$ = "Not made: double-click !OpenJDK"
PROCrow("Class sharing:", s$)
IF FNexists("<OpenJDK$Dir>.bin.javagl") THEN
  IF FNvar("MesaLibs$Dir") <> "" THEN s$ = "JOGL 2.5, bin.javagl (with !MesaLibs)" ELSE s$ = "JOGL 2.5: needs !MesaLibs"
ELSE
  s$ = "Not included"
ENDIF
PROCrow("OpenGL:", s$)
IF FNmodule("MWC") = "" THEN s$ = "First core only (MWC isn't loaded)" ELSE IF FNvar("OpenJDK$MWC") <> "" AND FNvar("OpenJDK$MWC") <> "0" THEN s$ = "On (OpenJDK$MWC), MWC " + FNmodule("MWC") ELSE s$ = "Off (set OpenJDK$MWC 1), MWC " + FNmodule("MWC")
PROCrow("Worker cores:", s$)
PROClinkrows
PROCrow("Fonts", "")
s$ = STR$FNfiles("<Choices$Write>.GTK.FontCache") + " converted desktop fonts"
PROCrow("Desktop fonts:", s$)
IF FNvar("UnixFC$Dir") <> "" THEN s$ = "FontConfig (UnixFC)" ELSE IF FNvar("UnixFont$Dir") <> "" THEN s$ = "UnixFont (no FontConfig)" ELSE s$ = "None"
PROCrow("Other fonts:", s$)
IF FNexists("<OpenJDK$Dir>.lib.fonts.NotoEmoji-Regular/ttf") THEN s$ = "Noto Emoji" ELSE s$ = "None"
PROCrow("Emoji:", s$)
PROCrow("This computer", "")
PROCrow("RISC OS:", FNosversion)
PROCrow("Memory:", FNmemory)
PROCrow("Screen:", FNscreen)
PROCrow("Alphabet:", FNalphabet)
PROCrow("SharedUnixLibrary:", FNmodule("SharedUnixLibrary"))
PROCrow("ARMEABISupport:", FNmodule("ARMEABISupport"))
PROCrow("SOManager:", FNmodule("SOManager"))
PROCrow("VFPSupport:", FNmodule("VFPSupport"))
IF FNexists("SharedLibs:lib.ld-riscos-eabihf/so") THEN s$ = "ld-riscos/so/2 found" ELSE s$ = "No ld-riscos/so/2: OpenJDK needs it"
PROCrow("!SharedLibs:", s$)
IF detw% <> 0 THEN b%!1024 = detw% : SYS "Wimp_DeleteWindow", , b% + 1024
detw% = FNrows("OpenJDK: Java details", dl$(), dv$(), dn%, TRUE, px%, py%)
b%!0 = detw%
SYS "Wimp_GetWindowState", , b%
b%!28 = -1
SYS "Wimp_OpenWindow", , b%
ENDPROC

REM JDKLink's server (OpenJDKLink): it writes <Wimp$ScrapDir>.OpenJDK.Link_status
DEF PROClinkrows
LOCAL s$, a%, l%
PROCrow("Java link (OpenJDKLink)", "")
IF FNtask("OpenJDKLink") = 0 THEN PROCrow("Status:", "Not running: it starts when a program (GNU Octave, say) asks for Java") : ENDPROC
IF FNstatus("port") = "" THEN PROCrow("Status:", "Running") : ENDPROC
PROCrow("Status:", "Running since " + FNstatus("started") + ", port " + FNstatus("port"))
s$ = FNstatus("programs")
IF s$ = "" THEN
  l% = VAL(FNstatus("linger"))
  IF l% = 0 THEN s$ = "No programs (it stays until it's quit)" ELSE s$ = "No programs: it quits " + STR$l% + " s after the last one goes"
ENDIF
PROCrow("Used by:", s$)
a% = VAL(FNstatus("average_us"))
PROCrow("Requests:", FNstatus("requests") + ", " + STR$(a% DIV 1000) + "." + RIGHT$("00" + STR$((a% MOD 1000) DIV 10), 2) + " ms each in Java")
PROCrow("Java heap:", FNstatus("heap_mb") + " MB in use of " + FNstatus("heap_max_mb") + " MB")
ENDPROC

REM a line KEY=value of Link_status ("" if there's none)
DEF FNstatus(k$)
LOCAL f%, s$, r$
f% = OPENIN("<Wimp$ScrapDir>.OpenJDK.Link_status")
IF f% = 0 THEN =""
WHILE NOT EOF#f% AND r$ = ""
  s$ = GET$#f%
  IF LEFT$(s$, LEN(k$) + 1) = k$ + "=" THEN r$ = MID$(s$, LEN(k$) + 2)
ENDWHILE
CLOSE#f%
=r$

REM Quit OpenJDKLink: asks first while programs use it, then sends Message_Quit
REM (which it obeys without asking again)
DEF PROCquitlink
LOCAL h%, p$, e%, r%
h% = FNtask("OpenJDKLink")
IF h% = 0 THEN ENDPROC
p$ = FNstatus("programs")
IF p$ <> "" THEN
  e% = b% + 1536
  !e% = 0
  $(e% + 4) = LEFT$("Java is in use by: " + p$, 200) + ". Quit OpenJDKLink anyway? They lose Java until they start it again." + CHR$0
  SYS "Wimp_ReportError", e%, 1 OR 2 OR 16, "OpenJDK" TO , r%
  IF r% <> 1 THEN ENDPROC
ENDIF
e% = b% + 1800
e%!0 = 20 : e%!12 = 0 : e%!16 = 0
SYS "Wimp_SendMessage", 17, e%, h%
ENDPROC

DEF PROCrow(a$, c$)
dl$(dn%) = a$ : dv$(dn%) = c$ : dn% += 1
ENDPROC

DEF PROCastext
LOCAL f%, i%
OSCLI("CDir <Wimp$ScrapDir>.OpenJDK")
f% = OPENOUT("<Wimp$ScrapDir>.OpenJDK.Info")
IF f% = 0 THEN ENDPROC
BPUT#f%, "OpenJDK for RISC OS: Java details"
FOR i% = 0 TO dn% - 1
  IF dv$(i%) = "" THEN BPUT#f%, "" : BPUT#f%, dl$(i%) ELSE BPUT#f%, "  " + dl$(i%) + " " + dv$(i%)
NEXT
CLOSE#f%
SYS "OS_File", 18, "<Wimp$ScrapDir>.OpenJDK.Info", &FFF
OSCLI("Filer_Run <Wimp$ScrapDir>.OpenJDK.Info")
ENDPROC

REM ---- what's found ----
DEF FNrelease(k$)
LOCAL f%, s$, r$
f% = OPENIN("<OpenJDK$Dir>.release")
IF f% = 0 THEN ="?"
WHILE NOT EOF#f% AND r$ = ""
  s$ = GET$#f%
  IF LEFT$(s$, LEN(k$) + 1) = k$ + "=" THEN r$ = MID$(s$, LEN(k$) + 2)
ENDWHILE
CLOSE#f%
IF LEFT$(r$, 1) = CHR$34 THEN r$ = MID$(r$, 2, LEN(r$) - 2)
IF r$ = "" THEN r$ = "?"
=r$

REM a task's handle, by its name (0 if it isn't running)
DEF FNtask(name$)
LOCAL n%, e%, p%, a%, s$, h%
n% = 0 : h% = 0
REPEAT
  SYS "TaskManager_EnumerateTasks", n%, b%, 1024 TO n%, e%
  FOR p% = b% TO e% - 16 STEP 16
    a% = p%!4 : s$ = ""
    WHILE ?a% >= 32 : s$ += CHR$?a% : a% += 1 : ENDWHILE
    IF s$ = name$ THEN h% = !p%
  NEXT
UNTIL n% < 0
=h%

DEF FNrunning(name$)
LOCAL n%, e%, p%, a%, s$, found%
n% = 0 : found% = FALSE
REPEAT
  SYS "TaskManager_EnumerateTasks", n%, b%, 1024 TO n%, e%
  FOR p% = b% TO e% - 16 STEP 16
    a% = p%!4 : s$ = ""
    WHILE ?a% >= 32 : s$ += CHR$?a% : a% += 1 : ENDWHILE
    IF s$ = name$ THEN found% = TRUE
  NEXT
UNTIL n% < 0
=found%

REM the modules in the release file's MODULES line (longer than a BASIC string)
DEF FNmodules
LOCAL f%, s$, c%, k%
f% = OPENIN("<OpenJDK$Dir>.release")
IF f% = 0 THEN =0
REPEAT
  s$ = "" : k% = 0
  REPEAT
    c% = BGET#f%
    IF c% >= 32 AND LEN(s$) < 8 THEN s$ += CHR$c%
    IF c% = 32 AND LEFT$(s$, 8) = "MODULES=" THEN k% += 1
  UNTIL c% = 10 OR EOF#f%
  IF LEFT$(s$, 8) = "MODULES=" THEN CLOSE#f% : =k% + 1
UNTIL EOF#f%
CLOSE#f%
=0

DEF FNcount(s$)
LOCAL c%, i%
IF s$ = "?" OR s$ = "" THEN =0
c% = 1
FOR i% = 1 TO LEN(s$) : IF MID$(s$, i%, 1) = " " THEN c% += 1
NEXT
=c%

DEF FNexists(f$)
LOCAL t%
SYS "XOS_File", 17, f$ TO t% ;fl%
IF fl% AND 1 THEN =FALSE
=t% <> 0

DEF FNvar(v$)
LOCAL l%, f%
SYS "XOS_ReadVarVal", v$, val%, 63, 0, 3 TO , , l% ;f%
IF f% AND 1 THEN =""
val%?l% = 13
=$val%

REM a variable is set (any length): OS_ReadVarVal with R2 < 0 gives NOT its length
DEF FNvarexists(v$)
LOCAL l%
SYS "XOS_ReadVarVal", v$, 0, -1, 0, 0 TO , , l%
=l% <> 0

DEF FNfiles(d$)
LOCAL c%, n%, r%, f%
c% = 0 : r% = 0
REPEAT
  SYS "XOS_GBPB", 9, d$, b% + 1024, 64, r%, 512, 0 TO , , , n%, r% ;f%
  IF f% AND 1 THEN =c%
  c% += n%
UNTIL r% = -1
=c%

REM a module's version and date, from its help string ("Name<tab>1.23 (01 Jan 2026)")
DEF FNmodule(m$)
LOCAL base%, h%, s$, f%
SYS "XOS_Module", 18, m$ TO , , , base% ;f%
IF f% AND 1 THEN =""
h% = base%!&14
IF h% = 0 THEN ="loaded"
h% += base%
WHILE ?h% >= 32 OR ?h% = 9 : s$ += CHR$?h% : h% += 1 : ENDWHILE
WHILE INSTR(s$, CHR$9) : s$ = MID$(s$, INSTR(s$, CHR$9) + 1) : ENDWHILE
WHILE LEFT$(s$, 1) = " " : s$ = MID$(s$, 2) : ENDWHILE
REM the version and date only, not the copyright after them
IF INSTR(s$, ")") THEN s$ = LEFT$(s$, INSTR(s$, ")"))
=s$

DEF FNosversion
LOCAL e%, f%
SYS "XOS_Byte", 0, 0 TO e% ;f%
IF (f% AND 1) = 0 THEN ="?"
=FNstr(e% + 4)

DEF FNstr(p%)
LOCAL s$
WHILE ?p% >= 32 AND LEN(s$) < 200 : s$ += CHR$?p% : p% += 1 : ENDWHILE
=s$

DEF FNmemory
LOCAL pg%, np%, free%
SYS "OS_ReadMemMapInfo" TO pg%, np%
SYS "Wimp_SlotSize", -1, -1 TO , , free%
=STR$(pg% DIV 1024 * np% DIV 1024) + " MB, " + STR$(free% DIV 1048576) + " MB free"

DEF FNscreen
LOCAL x%, y%, l2%
SYS "OS_ReadModeVariable", -1, 11 TO , , x%
SYS "OS_ReadModeVariable", -1, 12 TO , , y%
SYS "OS_ReadModeVariable", -1, 9 TO , , l2%
=STR$(x% + 1) + " x " + STR$(y% + 1) + ", " + STR$(1 << l2%) + " bits per pixel"

DEF FNalphabet
LOCAL a%
SYS "OS_Byte", 71, 127 TO , a%
a% = a% AND &FF
CASE a% OF
  WHEN 101 : ="Latin1 (with Acorn's characters)"
  WHEN 102 : ="Latin2"
  WHEN 103 : ="Latin3"
  WHEN 104 : ="Latin4"
  WHEN 105 : ="Cyrillic"
  WHEN 106 : ="Greek"
  WHEN 107 : ="Hebrew"
  WHEN 108 : ="Latin5"
  WHEN 111 : ="UTF8"
  WHEN 112 : ="Latin9"
  WHEN 113 : ="Latin6"
ENDCASE
="Alphabet " + STR$a%
