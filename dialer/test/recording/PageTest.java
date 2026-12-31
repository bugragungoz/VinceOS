package vince.dialer;

import android.content.Context;
import android.net.Uri;

import java.io.IOException;

/** The parts of the recordings page that work without a phone. */
public class PageTest {
    private static int failed;

    private static void check(String what, Object expected, Object found) {
        boolean ok = expected.equals(found);
        if (!ok) failed++;
        System.out.println((ok ? "ok      " : "FAILED  ") + what + (ok ? "" : ": expected " + expected + ", found " + found));
    }

    private static Object cut(String file, boolean full) {
        Context context = new Context();
        context.resolver.full = full;
        try { new Recording(new Uri(), file, file, 5, 60_000, 1).cut(context, 0, 1000); }
        catch (IOException e) { return full ? "refused" : context.resolver.inserted.values.get("_display_name"); }
        catch (RuntimeException e) { return "crash"; }
        return "saved";
    }

    public static void main(String[] args) {
        check("Android refuses a new file: no crash", "refused", cut("1_261231_120000000.m4a", true));
        check("name of a cut", "1_261231_120000000 cut.m4a", cut("1_261231_120000000.m4a", false));
        // Android knows .3gp as video and would add a second ending.
        check("name of a cut, AMR", "1_261231_120000000 cut.3ga", cut("1_261231_120000000.amr", false));
        if (failed > 0) System.exit(1);
    }
}
