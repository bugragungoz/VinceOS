package vince.hub;

interface IWatcher {
    void destroy() = 16777114;
    void configure(boolean swipe, boolean lock, in String[] packages, long relockMs, boolean guard,
            in String[] sms, in String[] notifications, in String[] screen, boolean newApps) = 1;
    void unlocked(String pkg) = 2;
    String[] status() = 3;
}
