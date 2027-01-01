package vince.dialer;

import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.ContactsContract.PhoneLookup;
import android.provider.MediaStore;
import android.util.Log;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One recorded call. title is the contact, the number or the name the user gave the file. */
record Recording(Uri uri, String file, String title, long time, long length, long size) {
    static final String FOLDER = "Recordings/Call recordings";
    private static final Uri AUDIO = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
    /** The recorder's file names: number, date, time. Copies carry a remark at the end. */
    private static final Pattern NAME = Pattern.compile("(.+?)_(\\d{6}_\\d{9})(.*)");

    /** Newest first, or null if they cannot be read. The Dialer may only see files it recorded itself. Not for the main thread. */
    static List<Recording> all(Context context) {
        List<Recording> found = new ArrayList<>();
        Map<String, String> names = new HashMap<>();
        String[] columns = {"_id", "_display_name", "datetaken", "date_added", "duration", "_size"};
        try (Cursor c = context.getContentResolver().query(AUDIO, columns, "relative_path=?", new String[] {FOLDER + "/"},
                "date_added DESC, _id DESC")) {
            if (c == null) return null;
            while (c.moveToNext()) {
                String file = Objects.requireNonNullElse(c.getString(1), "");
                long taken = c.getLong(2);
                found.add(new Recording(ContentUris.withAppendedId(AUDIO, c.getLong(0)), file,
                        title(context, base(file), names),
                        time(base(file), taken > 0 ? taken : c.getLong(3) * 1000), c.getLong(4), c.getLong(5)));
            }
        } catch (RuntimeException e) {
            Log.w("VinceDialer", "recordings cannot be read", e);
            return null;
        }
        found.sort((a, b) -> Long.compare(b.time, a.time));
        return found;
    }

    /** When the recording began. Android's own date is the one inside the file: the end of the recording, or when a part was cut out. */
    static long time(String base, long otherwise) {
        Matcher m = NAME.matcher(base);
        if (!m.matches()) return otherwise;
        SimpleDateFormat format = new SimpleDateFormat("yyMMdd_HHmmssSSS", Locale.ROOT);
        format.setLenient(false);
        Date date = format.parse(m.group(2), new ParsePosition(0));
        return date == null ? otherwise : date.getTime();
    }

    private static String title(Context context, String base, Map<String, String> names) {
        Matcher m = NAME.matcher(base);
        if (!m.matches()) return base;
        return names.computeIfAbsent(m.group(1), number -> name(context, number)) + m.group(3);
    }

    private static String name(Context context, String number) {
        if (number.equals("unknown")) return Hub.text("Hidden number", "Gizli numara");
        Uri uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
        try (Cursor c = context.getContentResolver().query(uri, new String[] {PhoneLookup.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null) return c.getString(0);
        } catch (RuntimeException e) {
            // Contacts cannot be read: the number will do.
        }
        return number;
    }

    static String base(String file) { return file.contains(".") ? file.substring(0, file.lastIndexOf('.')) : file; }

    private String extension() { return file.substring(base(file).length()); }

    private boolean amr() { return !extension().equalsIgnoreCase(".m4a"); }

    boolean rename(Context context, String name) {
        String clean = clean(name);
        if (clean.isEmpty()) return false;
        ContentValues values = new ContentValues();
        values.put("_display_name", clean + extension());
        try { return context.getContentResolver().update(uri, values, null, null) == 1; }
        catch (RuntimeException e) { return false; }
    }

    /** A name without signs that files may not have, or an empty one. Dots at the start would hide the file. */
    static String clean(String name) { return shorten(name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").replaceFirst("^[.\\s]+", "").strip()); }

    private static String shorten(String name) {
        if (name.length() <= 80) return name;
        // An emoji takes two places and must not be cut in half.
        return name.substring(0, Character.isHighSurrogate(name.charAt(79)) ? 79 : 80).strip();
    }

    boolean delete(Context context) {
        try { return context.getContentResolver().delete(uri, null, null) == 1; }
        catch (RuntimeException e) { return false; }
    }

    void share(Context context) {
        Intent send = new Intent(Intent.ACTION_SEND).setType(amr() ? "audio/*" : "audio/mp4").putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newRawUri(null, uri));
        context.startActivity(Intent.createChooser(send, null));
    }

    /** A part of a part gets no second ending; Android numbers equal names. */
    static String cutName(String base, String ending) {
        String name = base.replaceFirst(" \\(\\d+\\)$", "");
        return shorten(name.endsWith(ending) ? name.substring(0, name.length() - ending.length()) : name) + ending;
    }

    /** Saves the part between two times (ms) as a new file, without encoding it again. Not for the main thread. */
    void cut(Context context, long from, long to) throws IOException {
        // On a full disk MediaMuxer may end without an error and leave a file that cannot be played.
        if (AutoRecord.room() < size) throw new IOException("no room");
        ContentResolver resolver = context.getContentResolver();
        ContentValues values = new ContentValues();
        values.put("_display_name", cutName(base(file), Hub.text(" cut", " kesit")) + (amr() ? ".3ga" : ".m4a"));
        values.put("mime_type", amr() ? "audio/3gpp" : "audio/mp4");
        values.put("relative_path", FOLDER);
        values.put("datetaken", time);
        values.put("is_pending", 1);
        Uri copy;
        // Android gives up after 32 files with the same name, for example.
        try { copy = resolver.insert(AUDIO, values); }
        catch (RuntimeException e) { throw new IOException(e); }
        if (copy == null) throw new IOException("no new file");
        boolean done = false;
        try {
            try (ParcelFileDescriptor in = resolver.openFileDescriptor(uri, "r"); ParcelFileDescriptor out = resolver.openFileDescriptor(copy, "rw")) {
                copy(in, out, from * 1000, to * 1000);
            }
            ContentValues ready = new ContentValues();
            ready.put("is_pending", 0);
            done = resolver.update(copy, ready, null, null) == 1;
        } catch (RuntimeException e) {
            throw new IOException(e);
        } finally {
            if (!done) {
                try { resolver.delete(copy, null, null); }
                catch (RuntimeException e) { Log.w("VinceDialer", "unfinished part stays", e); }
            }
        }
        if (!done) throw new IOException("not saved");
    }

    private void copy(ParcelFileDescriptor in, ParcelFileDescriptor out, long from, long to) throws IOException {
        MediaExtractor source = new MediaExtractor();
        MediaMuxer target = null;
        try {
            source.setDataSource(in.getFileDescriptor());
            int track = 0;
            while (track < source.getTrackCount() && !String.valueOf(source.getTrackFormat(track).getString(MediaFormat.KEY_MIME)).startsWith("audio/")) track++;
            if (track == source.getTrackCount()) throw new IOException("no sound");
            source.selectTrack(track);
            source.seekTo(from, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
            target = new MediaMuxer(out.getFileDescriptor(),
                    amr() ? MediaMuxer.OutputFormat.MUXER_OUTPUT_3GPP : MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int written = target.addTrack(source.getTrackFormat(track));
            target.start();
            ByteBuffer sample = ByteBuffer.allocate(256 << 10);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long first = -1;
            for (int n; (n = source.readSampleData(sample, 0)) >= 0 && source.getSampleTime() <= to; source.advance()) {
                if (first < 0) first = source.getSampleTime();
                info.set(0, n, source.getSampleTime() - first, MediaCodec.BUFFER_FLAG_KEY_FRAME);
                target.writeSampleData(written, sample, info);
            }
            if (first < 0) throw new IOException("nothing between these times");
            target.stop();
        } finally {
            source.release();
            if (target != null) target.release();
        }
    }
}
