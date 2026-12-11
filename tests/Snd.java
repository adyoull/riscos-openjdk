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

import javax.sound.sampled.*;
import javax.sound.midi.*;

public class Snd {
  static int fails = 0;
  static void ok(boolean c, String what) { System.out.println((c ? "ok   " : "FAIL ") + what); System.out.flush(); if (!c) fails++; }

  public static void main(String[] a) throws Exception {
    String step = a[0];
    Thread dog = new Thread(() -> {
      try { Thread.sleep(30000); } catch (InterruptedException e) { return; }
      System.out.println("TIMEOUT in step " + step); System.out.flush(); Runtime.getRuntime().halt(3);
    });
    dog.setDaemon(true); dog.start();
    long t0 = System.currentTimeMillis();
    try { run(step); } catch (Throwable t) { ok(false, step + ": " + t); t.printStackTrace(System.out); }
    System.out.println((fails == 0 ? "SND STEP " + step + " OK" : "SND STEP " + step + " FAILED") + " (" + (System.currentTimeMillis() - t0) + " ms)");
    System.exit(fails == 0 ? 0 : 1);
  }

  // stereo 16-bit LE samples: a tone gliding from f0 to f1
  static byte[] glide(float rate, double secs, double f0, double f1, double vol) {
    int n = (int) (rate * secs);
    byte[] b = new byte[n * 4];
    double ph = 0;
    for (int i = 0; i < n; i++) {
      double f = f0 + (f1 - f0) * i / n;
      ph += 2 * Math.PI * f / rate;
      double env = Math.min(1, Math.min(i, n - i) / (rate * 0.02));
      short s = (short) (Math.sin(ph) * vol * env * 32767);
      b[4 * i] = (byte) s; b[4 * i + 1] = (byte) (s >> 8); b[4 * i + 2] = (byte) s; b[4 * i + 3] = (byte) (s >> 8);
    }
    return b;
  }

  static void run(String step) throws Exception {
    AudioFormat fmt = new AudioFormat(44100f, 16, 2, true, false);
    switch (step) {
      case "list" -> {
        for (Mixer.Info m : AudioSystem.getMixerInfo()) System.out.println("  mixer: " + m.getName() + " / " + m.getVendor() + " / " + m.getDescription());
        for (MidiDevice.Info m : MidiSystem.getMidiDeviceInfo()) System.out.println("  midi: " + m.getName() + " / " + m.getVendor() + " / " + m.getDescription());
        ok(AudioSystem.isLineSupported(new DataLine.Info(SourceDataLine.class, fmt)), "a SourceDataLine for 44.1 kHz 16-bit stereo");
      }
      case "tone" -> {
        SourceDataLine line = AudioSystem.getSourceDataLine(fmt);
        line.open(fmt, 44100);
        System.out.println("  line " + line.getClass().getSimpleName() + ", buffer " + line.getBufferSize() + " bytes");
        line.start();
        byte[] b = glide(44100f, 2.0, 440, 880, 0.3);
        long t = System.nanoTime();
        int off = 0;
        while (off < b.length) off += line.write(b, off, Math.min(8192, b.length - off));
        line.drain();
        long ms = (System.nanoTime() - t) / 1000000;
        System.out.println("  2.0 s of sound took " + ms + " ms to play out; position " + line.getMicrosecondPosition() / 1000 + " ms");
        line.close();
        ok(ms > 1500 && ms < 3500, "SourceDataLine plays in real time");
      }
      case "clip" -> {
        Clip clip = AudioSystem.getClip();
        byte[] b = glide(44100f, 1.0, 660, 660, 0.25);
        clip.open(fmt, b, 0, b.length);
        long t = System.nanoTime();
        clip.start();
        Thread.sleep(200);
        while (clip.isRunning()) Thread.sleep(20);
        long ms = (System.nanoTime() - t) / 1000000;
        clip.close();
        System.out.println("  1.0 s clip ran " + ms + " ms");
        ok(ms > 700 && ms < 2500, "Clip");
      }
      case "midi" -> {
        MidiDevice dev = null;
        for (MidiDevice.Info i : MidiSystem.getMidiDeviceInfo())
          if (i.getName().equals("RISC OS MIDI")) dev = MidiSystem.getMidiDevice(i);
        ok(dev != null, "the RISC OS MIDI device is listed");
        if (dev == null) return;
        dev.open();
        Receiver r = dev.getReceiver();
        r.send(new ShortMessage(ShortMessage.PROGRAM_CHANGE, 0, 0, 0), -1);
        for (int note : new int[] {60, 64, 67, 72}) {
          r.send(new ShortMessage(ShortMessage.NOTE_ON, 0, note, 90), -1);
          Thread.sleep(250);
          r.send(new ShortMessage(ShortMessage.NOTE_OFF, 0, note, 0), -1);
        }
        dev.close();
        ok(true, "MIDI notes sent (C E G C)");
      }
      default -> ok(false, "unknown step " + step);
    }
  }
}
