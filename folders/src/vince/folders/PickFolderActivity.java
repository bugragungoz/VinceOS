package vince.folders;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Answers "choose a folder" with Material Files instead of Android's own picker. Material Files only says which folder
 * it was; this app asks the user and hands the folder out, with the rules of Android's storage provider.
 */
public class PickFolderActivity extends Activity {
    private static final String FILES = "me.zhanghai.android.files", ANDROID = "com.android.documentsui";
    private static final String STORAGE = "com.android.externalstorage.documents";
    private static final int PICK = 1;
    private static final int ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION;

    /** What the open question is about: a folder, or "" for one that is refused. */
    private String asked;
    private Dialog dialog;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setHideOverlayWindows(true);
        // The app that gets the answer, also if another one passed the request on.
        String caller = getCallingPackage();
        if (caller == null) finish();
        else if (b != null) {
            asked = b.getString("asked");
            if (asked != null) ask();
        }
        // Material Files itself asks for a folder to add a place from another app, for example a cloud.
        else if (caller.equals(FILES) || !isOn()) android();
        else pick();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("asked", asked);
    }

    @Override protected void onDestroy() {
        if (dialog != null) dialog.dismiss();
        super.onDestroy();
    }

    /** Follows the switch for files in Vince. */
    private boolean isOn() {
        PackageManager pm = getPackageManager();
        try {
            if ((pm.getApplicationInfo(FILES, 0).flags & ApplicationInfo.FLAG_SYSTEM) == 0) return false;
            return pm.getComponentEnabledSetting(new ComponentName("vince.hub", "vince.hub.PickFileActivity"))
                    != PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
        } catch (PackageManager.NameNotFoundException | IllegalArgumentException e) { return false; }
    }

    private void pick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).setClassName(FILES, FILES + ".filelist.FileListActivity")
                .putExtra(Intent.EXTRA_LOCAL_ONLY, true);
        String start = start();
        if (start != null) i.putExtra(FILES + ".extra.PATH_URI", start);
        try { startActivityForResult(i, PICK); }
        catch (ActivityNotFoundException | SecurityException e) { android(); }
    }

    private void android() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).setPackage(ANDROID).addFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT)
                .putExtra(Intent.EXTRA_LOCAL_ONLY, getIntent().getBooleanExtra(Intent.EXTRA_LOCAL_ONLY, false));
        Uri first = first();
        if (first != null) i.putExtra(DocumentsContract.EXTRA_INITIAL_URI, first);
        try { startActivity(i); } catch (ActivityNotFoundException e) { /* the app gets "cancelled" */ }
        finish();
    }

    private Uri first() {
        try { return getIntent().getParcelableExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.class); }
        catch (RuntimeException e) { return null; }
    }

    /** Address of the folder the app wants to begin in, or null. */
    private String start() {
        Uri u = first();
        if (u == null || !STORAGE.equals(u.getAuthority())) return null;
        try {
            String id = FolderId.wanted(u.getPathSegments());
            if (id == null) return null;
            String address = address(id);
            // For a file, begin in its folder.
            if (address == null && (id = FolderId.parent(id)) != null) address = address(id);
            return address;
        } catch (RuntimeException e) { return null; /* not an address of a folder */ }
    }

    /** Address of a folder for Material Files, or null if it is none. */
    private String address(String id) {
        for (Map.Entry<String, String> v : volumes().entrySet()) {
            if (!id.startsWith(v.getValue() + ":")) continue;
            // Material Files crashes if a letter outside ASCII is not encoded.
            String address = new File(v.getKey(), id.substring(v.getValue().length() + 1)).toURI().toASCIIString();
            String clean = FolderId.of("/" + address, volumes());
            if (clean != null && flags(clean) >= 0) return address;
        }
        return null;
    }

    private Map<String, String> volumes() {
        Map<String, String> all = new HashMap<>();
        for (StorageVolume v : getSystemService(StorageManager.class).getStorageVolumes()) {
            String name = v.isPrimary() ? "primary" : v.getUuid();
            if (v.getDirectory() != null && name != null) all.put(v.getDirectory().getPath(), name);
        }
        return all;
    }

    /** What the storage provider says about a folder, or -1 if it is none. */
    private int flags(String id) {
        try (Cursor c = getContentResolver().query(DocumentsContract.buildDocumentUri(STORAGE, id),
                new String[] {Document.COLUMN_MIME_TYPE, Document.COLUMN_FLAGS}, null, null, null)) {
            return c != null && c.moveToFirst() && Document.MIME_TYPE_DIR.equals(c.getString(0)) ? c.getInt(1) : -1;
        } catch (RuntimeException e) { return -1; }
    }

    private boolean mayShare(String id) {
        int flags = flags(id);
        return flags >= 0 && (flags & Document.FLAG_DIR_BLOCKS_OPEN_DOCUMENT_TREE) == 0;
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        Uri u = request == PICK && result == RESULT_OK && data != null ? data.getData() : null;
        if (u == null || !"content".equals(u.getScheme())) { finish(); return; }
        // A place of another app that was added to Material Files. Only Android's picker can hand it out.
        if (!(FILES + ".file_provider").equals(u.getAuthority())) { android(); return; }
        String id = FolderId.of(Uri.decode(u.getPath()), volumes());
        asked = id != null && mayShare(id) ? id : "";
        ask();
    }

    private void ask() {
        String id = asked;
        AlertDialog.Builder d = new AlertDialog.Builder(this).setOnCancelListener(x -> finish())
                .setNegativeButton(android.R.string.cancel, (x, w) -> finish());
        if (id.isEmpty()) {
            d.setTitle(R.string.refused).setMessage(R.string.refused_info).setPositiveButton(R.string.another, (x, w) -> { asked = null; pick(); });
        } else {
            PackageManager pm = getPackageManager();
            String name = getCallingPackage();
            try {
                ApplicationInfo app = pm.getApplicationInfo(name, 0);
                d.setIcon(pm.getApplicationIcon(app));
                name = clean(pm.getApplicationLabel(app).toString(), name);
            } catch (PackageManager.NameNotFoundException e) { /* the package name will do */ }
            String folder = id.startsWith("primary:") ? id.substring(8) : id.replaceFirst(":", "/");
            d.setTitle(getString(R.string.ask, name)).setMessage(getString(R.string.ask_info, clean(folder, id)))
                    .setPositiveButton(R.string.allow, (x, w) -> give(id));
        }
        dialog = d.create();
        dialog.setCanceledOnTouchOutside(false);
        // No other app may cover the question or see to it that the user taps something else than they see.
        dialog.getWindow().setHideOverlayWindows(true);
        dialog.getWindow().getDecorView().setFilterTouchesWhenObscured(true);
        dialog.show();
    }

    /** Without signs that cannot be seen or turn the text around. */
    private static String clean(String text, String otherwise) {
        String s = text.replaceAll("[\\p{Cntrl}\\p{Cf}\\p{Zl}\\p{Zp}]", "").strip();
        return s.isEmpty() ? otherwise : s.length() > 120 ? s.substring(0, 60) + "…" + s.substring(s.length() - 59) : s;
    }

    private void give(String id) {
        // Asked again, because the folder may have changed while the question was open.
        if (mayShare(id)) setResult(RESULT_OK, new Intent().setData(DocumentsContract.buildTreeDocumentUri(STORAGE, id)).addFlags(ACCESS));
        finish();
    }
}
