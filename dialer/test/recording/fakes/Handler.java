package android.os;
import java.util.ArrayList;
import java.util.List;
/** Delayed work runs when the test says so. */
public class Handler {
    private static final List<Runnable> waiting = new ArrayList<>();
    public Handler(Looper looper) {}
    public boolean postDelayed(Runnable work, long delay) { return waiting.add(work); }
    public void removeCallbacksAndMessages(Object token) { waiting.clear(); }
    public static void runWaiting() {
        List<Runnable> now = new ArrayList<>(waiting);
        waiting.clear();
        now.forEach(Runnable::run);
    }
}
