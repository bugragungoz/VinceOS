package vince.hub;

import android.content.ClipDescription;

/** Runs in the process Shizuku starts with shell (or root) access. */
public class ShellService extends IShell.Stub {
    private static final String CLIPBOARD = "android.content.IClipboard", CALLER = "com.android.shell";
    private volatile String watched;

    /** Also called when the app dies; clears at once so the code does not stay on the clipboard. */
    @Override public void destroy() {
        String w = watched;
        try { if (w != null && isOurs(w)) clear(); } catch (Throwable ignored) { }
        System.exit(0);
    }

    @Override public String run(String command) { return Shell.exec("timeout", "60", "sh", "-c", command); }

    /**
     * Clears the clipboard after the given time unless something else was copied. An app without focus cannot see
     * whose clip it is, the shell can. Only the label is checked, never the content.
     */
    @Override public boolean watchClipboard(String label, int seconds) {
        try {
            if (!isOurs(label)) return true;
        } catch (Throwable t) { return false; }
        watched = label;
        new Thread(() -> {
            try {
                for (int s = 0; s < seconds; s += 5) {
                    Thread.sleep(5000);
                    if (!label.equals(watched)) return;
                    if (!isOurs(label)) { watched = null; return; }
                }
                clear();
                watched = null;
            } catch (Throwable ignored) { }
        }).start();
        return true;
    }

    /** The description is null while the phone is locked. Nothing can be copied then, so the last known state holds. */
    private static boolean isOurs(String label) throws Exception {
        ClipDescription d = (ClipDescription) call("getPrimaryClipDescription");
        return d == null || label.contentEquals(d.getLabel() == null ? "" : d.getLabel());
    }

    private static void clear() throws Exception { call("clearPrimaryClip"); }

    private static Object call(String method) throws Exception {
        Object b = Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "clipboard");
        Object p = Class.forName(CLIPBOARD + "$Stub").getMethod("asInterface", android.os.IBinder.class).invoke(null, b);
        return Class.forName(CLIPBOARD).getMethod(method, String.class, String.class, int.class, int.class).invoke(p, CALLER, null, 0, 0);
    }
}
