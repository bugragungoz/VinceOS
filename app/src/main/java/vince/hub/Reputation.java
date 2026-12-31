package vince.hub;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.IOException;

/** The app's single NumberReputation, the PhoneBlock key and the address for lookups. */
final class Reputation {
    private static NumberReputation instance;

    private Reputation() {}

    /** Reads small local files on first use. */
    static synchronized NumberReputation get(Context c) throws IOException {
        if (instance == null) instance = new NumberReputation(c.getNoBackupFilesDir().toPath());
        return instance;
    }

    /** Excluded from backup in res/xml/data_extraction_rules.xml. */
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("phoneblock", Context.MODE_PRIVATE); }

    static String apiKey(Context c) { return prefs(c).getString("api_key", ""); }

    /** Page address for lookups, see ComplaintLookup.site. Empty until the user enters one. */
    static String site(Context c) { return prefs(c).getString("site", ""); }
}
