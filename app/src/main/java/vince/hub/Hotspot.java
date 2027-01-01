package vince.hub;

import android.content.Context;
import android.net.MacAddress;
import android.net.wifi.SoftApConfiguration;
import android.net.wifi.WifiManager;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** The devices on the phone's hotspot. Runs in the process of the shell, because Android hides them from apps. */
final class Hotspot {
    private final WifiManager wifi;
    private final CountDownLatch first = new CountDownLatch(1);
    /** Name by address. */
    private volatile Map<String, String> connected = Map.of();

    Hotspot(Context c) throws Exception {
        // Android checks that the package belongs to the user id that asks.
        Context shell = c.createPackageContext("com.android.shell", 0);
        wifi = shell.getSystemService(WifiManager.class);
        Object tethering = shell.getSystemService("tethering");
        Class<?> k = Class.forName("android.net.TetheringManager$TetheringEventCallback");
        Object callback = Proxy.newProxyInstance(k.getClassLoader(), new Class<?>[]{k}, (self, m, a) -> switch (m.getName()) {
            case "onClientsChanged" -> { read((Collection<?>) a[0]); yield null; }
            case "hashCode" -> System.identityHashCode(self);
            case "equals" -> self == a[0];
            case "toString" -> "Hotspot";
            default -> null;
        });
        Class.forName("android.net.TetheringManager").getMethod("registerTetheringEventCallback", java.util.concurrent.Executor.class, k)
                .invoke(tethering, (java.util.concurrent.Executor) Runnable::run, callback);
    }

    private void read(Collection<?> clients) throws ReflectiveOperationException {
        Map<String, String> now = new TreeMap<>();
        for (Object o : clients) {
            // 0 is Wi-Fi; the others are USB and Bluetooth, which the list of blocked devices does not cover.
            if ((Integer) o.getClass().getMethod("getTetheringType").invoke(o) != 0) continue;
            String name = null;
            for (Object i : (List<?>) o.getClass().getMethod("getAddresses").invoke(o)) {
                String n = (String) i.getClass().getMethod("getHostname").invoke(i);
                if (n != null && !n.isEmpty()) name = n;
            }
            now.put(o.getClass().getMethod("getMacAddress").invoke(o).toString(), name == null ? "" : name);
        }
        connected = now;
        first.countDown();
    }

    /** "on" or "off", then a line per device: address, "+" if connected or "-" if blocked, and its name. */
    String[] state() throws Exception {
        first.await(2, TimeUnit.SECONDS);
        List<String> l = new ArrayList<>();
        l.add((Boolean) WifiManager.class.getMethod("isWifiApEnabled").invoke(wifi) ? "on" : "off");
        List<String> blocked = new ArrayList<>();
        for (MacAddress m : blocked(configuration())) blocked.add(m.toString());
        connected.forEach((mac, name) -> { if (!blocked.contains(mac)) l.add(mac + " + " + name.replaceAll("\\p{C}", "")); });
        for (String mac : blocked) l.add(mac + " - ");
        return l.toArray(new String[0]);
    }

    /** False if the phone did not take the change. */
    boolean block(String mac, boolean on) throws Exception {
        MacAddress device = MacAddress.fromString(mac);
        SoftApConfiguration old = configuration();
        List<MacAddress> l = new ArrayList<>(blocked(old));
        l.remove(device);
        if (on) l.add(device);
        Class<?> k = Class.forName("android.net.wifi.SoftApConfiguration$Builder");
        Object b = k.getConstructor(SoftApConfiguration.class).newInstance(old);
        k.getMethod("setBlockedClientList", List.class).invoke(b, l);
        WifiManager.class.getMethod("setSoftApConfiguration", SoftApConfiguration.class).invoke(wifi, k.getMethod("build").invoke(b));
        return blocked(configuration()).contains(device) == on;
    }

    private SoftApConfiguration configuration() throws ReflectiveOperationException {
        return (SoftApConfiguration) WifiManager.class.getMethod("getSoftApConfiguration").invoke(wifi);
    }

    @SuppressWarnings("unchecked") private static List<MacAddress> blocked(SoftApConfiguration c) throws ReflectiveOperationException {
        return (List<MacAddress>) SoftApConfiguration.class.getMethod("getBlockedClientList").invoke(c);
    }
}
