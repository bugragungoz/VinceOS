package vince.dialer;
import android.content.Context;
class Hub {
    static int toasts;
    static void toast(Context context, String message) { toasts++; }
    static String text(String english, String turkish) { return english; }
}
