package vince.hub;

import android.os.IBinder;
import android.os.ParcelFileDescriptor;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Runs in the process Shizuku starts with shell (or root) access. */
public class ShellService extends IShell.Stub {
    @Override public void destroy() { System.exit(0); }

    @Override public String run(String command) { return Shell.exec("timeout", "60", "sh", "-c", command); }

    @Override public ParcelFileDescriptor storageHashes(String after) {
        try {
            ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
            List<Path> roots = new ArrayList<>(List.of(new File("/storage/emulated/0").toPath()));
            File[] cards = new File("/storage").listFiles(f -> f.getName().matches("[0-9A-F]{4}-[0-9A-F]{4}"));
            if (cards != null) Arrays.sort(cards);
            if (cards != null) for (File f : cards) roots.add(f.toPath());
            new Thread(() -> {
                try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])))) {
                    StorageHashes.send(roots, after, out);
                } catch (IOException e) { /* The scan was stopped. */ }
            }, "hashes").start();
            return pipe[0];
        } catch (IOException e) { throw new IllegalStateException(e.toString()); }
    }

    /** User ids without any internet access. */
    @Override public int[] blockedUids() { return (int[]) policy("getUidsWithPolicy", rejectAll()); }

    @Override public void setInternet(int uid, boolean on) { policy(on ? "removeUidPolicy" : "addUidPolicy", uid, rejectAll()); }

    /** LineageOS' own policy behind "Allow network access"; Android has none. */
    private static int rejectAll() {
        try { return Class.forName("android.net.NetworkPolicyManager").getField("POLICY_REJECT_ALL").getInt(null); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException(e.toString()); }
    }

    private static Object policy(String name, int... a) {
        try {
            Object b = Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "netpolicy");
            Object p = Class.forName("android.net.INetworkPolicyManager$Stub").getMethod("asInterface", IBinder.class).invoke(null, b);
            Class<?> k = Class.forName("android.net.INetworkPolicyManager");
            Method m = a.length == 1 ? k.getMethod(name, int.class) : k.getMethod(name, int.class, int.class);
            return a.length == 1 ? m.invoke(p, a[0]) : m.invoke(p, a[0], a[1]);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(String.valueOf(e.getCause() == null ? e : e.getCause())); }
    }
}
