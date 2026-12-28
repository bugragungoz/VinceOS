package vince.hub;

interface IWatcher {
    void destroy() = 16777114;
    void configure(boolean swipe, boolean lock, in String[] packages, long relockMs) = 1;
    void unlocked(String pkg) = 2;
    String[] status() = 3;
}
