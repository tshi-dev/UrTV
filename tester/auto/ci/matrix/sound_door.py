"""For the fake TVs' own build only (s38_adhan_level): the shell's word for the adhan also starts a dua or a preview of ours, moves the TV's volume and mute as a person's remote does, and says what
they are now. The sound is a soft tone of ten minutes made on the TV itself, in the place of the person's own recording: no network. Never run on a released tree."""
P = "android/launcher/src/main/java/sa/urtv/home/tilawah/MusicReceiver.java"
t = open(P, encoding="utf-8").read()
was = '            case "sa.urtv.home.ADHAN": {\n'
assert t.count(was) == 1
t = t.replace(was, was + '''                if (intent.hasExtra("door")) { setResultData(door(context, intent.getStringExtra("door"), intent.getIntExtra("n", 0))); return; }
''')
end = "    private static int catalogIndex("
assert t.count(end) == 1
t = t.replace(end, '''    private static String door(Context c, String what, int n) {
        android.media.AudioManager am = (android.media.AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        final int music = android.media.AudioManager.STREAM_MUSIC;
        java.io.File tone = OwnAdhan.fileOf(c, Prefs.OWN);
        try {
            if (what.equals("tone")) tone(tone);
            else if (what.equals("dua")) MusicService.dua(c, tone.getPath(), "test", n);
            else if (what.equals("preview")) MusicService.adhan(c, Prefs.OWN, null, 300);
            else if (what.equals("mute")) am.adjustStreamVolume(music, n == 1 ? android.media.AudioManager.ADJUST_MUTE : android.media.AudioManager.ADJUST_UNMUTE, 0);
            else if (what.equals("level")) am.setStreamVolume(music, n, 0);
        } catch (Exception e) { return "error: " + e; }
        return "max=" + am.getStreamMaxVolume(music) + "|level=" + am.getStreamVolume(music) + "|muted=" + (am.isStreamMute(music) ? 1 : 0) + "|fixed=" + (am.isVolumeFixed() ? 1 : 0) + "|tone=" + tone.length()
                + "|source=" + MusicService.currentSource() + "|playing=" + (MusicService.isPlaying() ? 1 : 0) + "|pos=" + MusicService.currentPosition() + "|dua=" + (MusicService.duaName() == null ? 0 : 1) + "|live=" + (MusicService.adhanLive() ? 1 : 0);
    }

    private static void tone(java.io.File f) throws java.io.IOException {
        int rate = 8000, n = rate * 600 * 2;
        java.nio.ByteBuffer h = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        h.put("RIFF".getBytes()).putInt(36 + n).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(rate).putInt(rate * 2).putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(n);
        byte[] second = new byte[rate * 2];
        for (int i = 0; i < rate; i++) { short v = (short) (2000 * Math.sin(2 * Math.PI * 220 * i / rate)); second[2 * i] = (byte) v; second[2 * i + 1] = (byte) (v >> 8); }
        try (java.io.OutputStream o = new java.io.FileOutputStream(f)) { o.write(h.array()); for (int i = 0; i < 600; i++) o.write(second); }
    }

''' + end)
open(P, "w", encoding="utf-8").write(t)
print("the sound door is in this build")
