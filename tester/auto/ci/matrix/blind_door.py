"""For the fake TVs' own build only (s37_blind_made): a word from adb makes the home's window believe the TV's screen is off, exactly the state of the owner's TV (R-1725). Never run on a released tree."""
P = "android/launcher/src/main/java/sa/urtv/home/MainActivity.java"
t = open(P, encoding="utf-8").read()
was = "screenTold = ScreenTold.in(this);"
assert t.count(was) == 1
t = t.replace(was, was + """
        blindDoor = new android.content.BroadcastReceiver() {
            @Override public void onReceive(android.content.Context c, android.content.Intent i) {
                try {
                    if (i.hasExtra("plain")) { blindAt = android.os.SystemClock.elapsedRealtime() - 35000; }
                    java.lang.reflect.Field f = View.class.getDeclaredField("mAttachInfo"); f.setAccessible(true);
                    Object info = f.get(getWindow().getDecorView());
                    java.lang.reflect.Field s = info.getClass().getDeclaredField("mDisplayState"); s.setAccessible(true);
                    s.setInt(info, 1);
                    java.lang.reflect.Method m = View.class.getDeclaredMethod("dispatchScreenStateChanged", int.class); m.setAccessible(true);
                    m.invoke(getWindow().getDecorView(), 0);
                    android.util.Log.w("UrTVHome", "BLINDDOOR blind now");
                    if (i.hasExtra("plain")) recreate();
                } catch (Throwable e) { android.util.Log.w("UrTVHome", "BLINDDOOR failed", e); }
            }
        };
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(blindDoor, new android.content.IntentFilter("sa.urtv.test.BLIND"), 2);
        else registerReceiver(blindDoor, new android.content.IntentFilter("sa.urtv.test.BLIND"));""")
end = "    private ScreenTold screenTold;\n"
assert t.count(end) == 1
t = t.replace(end, end + "    private android.content.BroadcastReceiver blindDoor;\n    @Override public void onDetachedFromWindow() { super.onDetachedFromWindow(); android.util.Log.w(\"UrTVHome\", \"BLINDDOOR window out\"); }\n")
d = "    @Override\n    protected void onDestroy() {\n" if "    @Override\n    protected void onDestroy() {\n" in t else "    protected void onDestroy() {\n"
assert t.count(d) == 1
t = t.replace(d, d + "        try { unregisterReceiver(blindDoor); } catch (RuntimeException ignored) { }\n")
open(P, "w", encoding="utf-8").write(t)
