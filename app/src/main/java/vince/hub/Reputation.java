package vince.hub;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.IOException;

/** The app's single NumberReputation and the PhoneBlock key. */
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
}
