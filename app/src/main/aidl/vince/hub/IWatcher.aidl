package vince.hub;

import android.os.Bundle;

interface IWatcher {
    void destroy() = 16777114;
    /** allowed: package names by the name of the Guard; null if the guard is off. A missing one is not guarded yet. */
    void configure(boolean swipe, boolean lock, in String[] packages, long relockMs, in Bundle allowed, boolean newApps) = 1;
    void unlocked(String pkg) = 2;
    String[] status() = 3;
}
