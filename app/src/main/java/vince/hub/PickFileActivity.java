package vince.hub;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;

/**
 * Answers "choose a file", "save a file" and "show downloads" with Material Files instead of Android's own picker.
 * Has no screen: it passes the request on and the answer goes straight back to the app that asked.
 */
public class PickFileActivity extends Activity {
    private static final String FILES = BundledApp.MATERIAL_FILES.pkg, ANDROID = "com.android.documentsui";

    static boolean isOn(Context c) {
        return c.getPackageManager().getComponentEnabledSetting(name(c)) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
    }

    static void setOn(Context c, boolean on) {
        c.getPackageManager().setComponentEnabledSetting(name(c), on ? PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                : PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
    }

    private static ComponentName name(Context c) { return new ComponentName(c, PickFileActivity.class); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent asked = getIntent();
        String action = asked.getAction();
        if (DownloadManager.ACTION_VIEW_DOWNLOADS.equals(action)) {
            if (!open(new Intent(FILES + ".intent.action.VIEW_DOWNLOADS").setClassName(FILES, FILES + ".filelist.FileListActivity")))
                open(new Intent(action).setPackage(ANDROID));
        } else if (Intent.ACTION_GET_CONTENT.equals(action) || Intent.ACTION_OPEN_DOCUMENT.equals(action)
                || Intent.ACTION_CREATE_DOCUMENT.equals(action)) {
            // Android shows its photo picker for these.
            boolean photos = Intent.ACTION_GET_CONTENT.equals(action) && onlyPhotos(asked.getType(), asked.getStringArrayExtra(Intent.EXTRA_MIME_TYPES));
            Intent i = copy(asked).addFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT);
            if (photos || !open(i.setClassName(FILES, FILES + ".filelist.FileListActivity"))) open(i.setComponent(null).setPackage(ANDROID));
        }
        finish();
    }

    /** Only what describes the request; nothing else the caller put into the intent is passed on. */
    private static Intent copy(Intent asked) {
        Intent i = new Intent(asked.getAction()).setType(asked.getType() == null ? "*/*" : asked.getType());
        if (asked.hasCategory(Intent.CATEGORY_OPENABLE)) i.addCategory(Intent.CATEGORY_OPENABLE);
        String[] types = asked.getStringArrayExtra(Intent.EXTRA_MIME_TYPES);
        if (types != null) i.putExtra(Intent.EXTRA_MIME_TYPES, types);
        String title = asked.getStringExtra(Intent.EXTRA_TITLE);
        if (title != null) i.putExtra(Intent.EXTRA_TITLE, title);
        return i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, asked.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false))
                .putExtra(Intent.EXTRA_LOCAL_ONLY, asked.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY, false));
    }

    static boolean onlyPhotos(String type, String[] types) {
        if (types == null || types.length == 0) return photo(type);
        for (String t : types) if (!photo(t)) return false;
        return true;
    }

    private static boolean photo(String type) { return type != null && (type.startsWith("image/") || type.startsWith("video/")); }

    private boolean open(Intent i) {
        try { startActivity(i); return true; }
        catch (ActivityNotFoundException | SecurityException e) { return false; }
    }
}
