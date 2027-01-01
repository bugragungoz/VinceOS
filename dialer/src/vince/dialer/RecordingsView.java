package vince.dialer;

import android.app.AlertDialog;
import android.content.Context;
import android.database.ContentObserver;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.InputType;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;

/** Recorded calls by day. A tap opens a call: listen, share, cut, rename, delete. */
final class RecordingsView extends FrameLayout {
    static final String TAG = "vince_recordings_view";
    // Icons of the ROM's Dialer.
    private static final int PLAY = 0x7f08016a, PAUSE = 0x7f080160, SHARE = 0x7f08004f, MIC = 0x7f08015d;
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();

    private final Colors colors;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AudioManager audio;
    private final AudioAttributes voice = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
    private final AudioFocusRequest focus;
    private final ListView list;
    private final TextView empty;
    /** Headings (String), recordings and, last, the place they are kept in. */
    private final List<Object> rows = new ArrayList<>();
    private final Rows adapter = new Rows();
    private final ContentObserver changes = new ContentObserver(main) {
        @Override public void onChange(boolean self) {
            main.removeCallbacks(load);
            main.postDelayed(load, 300);
        }
    };
    private final Runnable load = this::load;

    private Recording open;
    private long position;
    /** Part to keep while the open recording is being cut, else null. */
    private long[] part;
    private boolean endActive;
    private MediaPlayer player;
    private TimeBar bar;
    private TextView times;

    RecordingsView(Context context) {
        super(context);
        colors = new Colors(context);
        audio = context.getSystemService(AudioManager.class);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(voice)
                .setOnAudioFocusChangeListener(change -> { if (change < 0) pause(); }).build();
        setTag(TAG);
        list = new ListView(context);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setPadding(dp(16), dp(4), dp(16), dp(96));
        list.setClipToPadding(false);
        list.setAdapter(adapter);
        addView(list, MATCH, MATCH);
        empty = text("", 16, colors.muted, false);
        empty.setGravity(Gravity.CENTER);
        empty.setCompoundDrawablesWithIntrinsicBounds(0, MIC, 0, 0);
        empty.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(colors.muted));
        empty.setCompoundDrawablePadding(dp(16));
        empty.setVisibility(GONE);
        addView(empty, new LayoutParams(MATCH, WRAP, Gravity.CENTER));
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getContext().getContentResolver().registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, changes);
        load();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        getContext().getContentResolver().unregisterContentObserver(changes);
        stop();
        main.removeCallbacksAndMessages(null);
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE) pause();
    }

    /** Leaves cutting, then closes the open recording. */
    boolean back() {
        if (part != null) part = null;
        else if (open != null) { stop(); open = null; }
        else return false;
        adapter.notifyDataSetChanged();
        return true;
    }

    private void load() {
        WORKER.execute(() -> {
            List<Recording> all = Recording.all(getContext());
            main.post(() -> show(all));
        });
    }

    private void show(List<Recording> all) {
        if (!isAttachedToWindow()) return;
        // Do not pull the bar from under a finger.
        if (bar != null && bar.dragging) { main.postDelayed(load, 1000); return; }
        if (all == null) {
            // What is on the page may still be there.
            empty.setText(Hub.text("The recordings could not be read", "Kayıtlar okunamadı"));
            empty.setVisibility(rows.isEmpty() ? VISIBLE : GONE);
            return;
        }
        rows.clear();
        String day = "";
        Recording same = null;
        for (Recording r : all) {
            String d = day(r.time());
            if (!d.equals(day)) rows.add(day = d);
            rows.add(r);
            if (open != null && r.uri().equals(open.uri())) same = r;
        }
        if (same == null) { stop(); part = null; }
        open = same;
        if (!all.isEmpty()) rows.add(Hub.text("Kept on the phone in ", "Telefondaki yeri: ") + Recording.FOLDER);
        empty.setText(Hub.text("No recordings yet.\nRecorded calls appear here.", "Henüz kayıt yok.\nKaydedilen görüşmeler burada görünür."));
        empty.setVisibility(all.isEmpty() ? VISIBLE : GONE);
        adapter.notifyDataSetChanged();
    }

    private String day(long time) {
        boolean near = DateUtils.isToday(time) || DateUtils.isToday(time + DateUtils.DAY_IN_MILLIS);
        return near ? DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS).toString()
                : DateUtils.formatDateTime(getContext(), time, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_WEEKDAY);
    }

    // Player

    private boolean playing() { return player != null && player.isPlaying(); }

    private void toggle(Recording r) {
        if (!r.equals(open)) {
            stop();
            part = null;
            position = 0;
            open = r;
            play();
        } else if (playing()) pause();
        else play();
        adapter.notifyDataSetChanged();
    }

    private void play() {
        long end = part == null ? open.length() : part[1];
        if (part != null && (position < part[0] || position >= end - 100)) position = part[0];
        if (part == null && position >= end - 100) position = 0;
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            Hub.toast(getContext(), Hub.text("Not possible during a call", "Görüşme sırasında dinlenemez"));
            return;
        }
        try {
            if (player == null) {
                player = new MediaPlayer();
                player.setAudioAttributes(voice);
                player.setDataSource(getContext(), open.uri());
                player.setOnCompletionListener(p -> { position = open == null ? 0 : open.length(); pause(); });
                player.prepare();
            }
            player.seekTo(position, MediaPlayer.SEEK_CLOSEST);
            player.start();
            setKeepScreenOn(true);
            main.post(tick);
        } catch (IOException | RuntimeException e) {
            stop();
            Hub.toast(getContext(), Hub.text("This recording cannot be played", "Bu kayıt oynatılamıyor"));
        }
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!playing()) return;
            position = player.getCurrentPosition();
            if (part != null && position >= part[1]) { pause(); return; }
            showPosition();
            main.postDelayed(this, 50);
        }
    };

    private void pause() {
        boolean was = player != null;
        if (playing()) player.pause();
        audio.abandonAudioFocusRequest(focus);
        setKeepScreenOn(false);
        main.removeCallbacks(tick);
        if (was) adapter.notifyDataSetChanged();
    }

    private void stop() {
        if (player != null) player.release();
        player = null;
        audio.abandonAudioFocusRequest(focus);
        setKeepScreenOn(false);
        main.removeCallbacks(tick);
    }

    private void showPosition() {
        if (bar == null || open == null) return;
        if (!bar.dragging) bar.show(position);
        times.setText(part == null ? clock(position) + " / " + clock(open.length())
                : tenths(part[0]) + " – " + tenths(part[1]) + "  (" + tenths(part[1] - part[0]) + ")");
    }

    private void moved(boolean finished) {
        if (part != null) {
            part[0] = bar.from;
            part[1] = bar.to;
            endActive = bar.endActive;
        } else {
            position = bar.position;
            if (finished && player != null) player.seekTo(position, MediaPlayer.SEEK_CLOSEST);
        }
        showPosition();
    }

    private void nudge(long by) {
        bar.move((endActive ? part[1] : part[0]) + by);
        moved(true);
    }

    // Changes to the files

    private void change(BooleanSupplier work, String failed) {
        WORKER.execute(() -> {
            if (!work.getAsBoolean()) main.post(() -> Hub.toast(getContext(), failed));
            main.post(load);
        });
    }

    private void cut(Recording r) {
        long from = part[0], to = part[1];
        pause();
        part = null;
        adapter.notifyDataSetChanged();
        Context app = getContext().getApplicationContext(); // the tab may be gone when it is done
        change(() -> {
            try {
                r.cut(app, from, to);
                main.post(() -> Hub.toast(app, Hub.text("Saved as a new recording", "Yeni kayıt olarak kaydedildi")));
                return true;
            } catch (IOException e) { return false; }
        }, Hub.text("The part could not be saved", "Kesit kaydedilemedi"));
    }

    private void rename(Recording r) {
        AlertDialog.Builder dialog = Colors.dialog(getContext());
        EditText input = new EditText(dialog.getContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setSingleLine(true);
        input.setText(r.title());
        input.setSelectAllOnFocus(true);
        Colors.show(dialog.setTitle(Hub.text("Rename", "Adını değiştir")).setView(Colors.padded(input))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(Hub.text("Save", "Kaydet"), (d, w) -> {
                    String name = input.getText().toString();
                    if (!name.strip().equals(r.title())) change(() -> r.rename(getContext(), name), Hub.text("This name cannot be used", "Bu ad kullanılamıyor"));
                }), true);
    }

    private void delete(Recording r) {
        Colors.show(Colors.dialog(getContext()).setTitle(Hub.text("Delete this recording?", "Bu kayıt silinsin mi?"))
                .setMessage(r.title() + "\n" + Hub.text("It cannot be brought back.", "Geri getirilemez."))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(Hub.text("Delete", "Sil"), (d, w) -> {
                    stop();
                    change(() -> r.delete(getContext()), Hub.text("It could not be deleted", "Silinemedi"));
                }), false);
    }

    // Views

    private int dp(float v) { return colors.dp(v); }

    private static String clock(long ms) { return DateUtils.formatElapsedTime(ms / 1000); }

    private static String tenths(long ms) { return clock(ms) + Hub.text(".", ",") + ms / 100 % 10; }

    private TextView text(CharSequence s, int size, int color, boolean strong) {
        TextView t = new TextView(getContext());
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(strong ? "google-sans-text-medium" : "google-sans-text", Typeface.NORMAL));
        return t;
    }

    private ImageView icon(int image, int color, int background, String label, Runnable action) {
        ImageView v = new ImageView(getContext());
        v.setImageResource(image);
        v.setColorFilter(color);
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setBackground(colors.round(background, 24));
        v.setForceDarkAllowed(false);
        v.setContentDescription(label);
        v.setOnClickListener(x -> action.run());
        return v;
    }

    private void button(LinearLayout row, String label, boolean filled, Runnable action) {
        TextView b = text(label, 14, filled ? colors.onPrimary : colors.onButton, true);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setAutoSizeTextTypeUniformWithConfiguration(9, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setBackground(colors.round(filled ? colors.primary : colors.button, 24));
        b.setForceDarkAllowed(false);
        b.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
        b.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), 1);
        if (row.getChildCount() > 0) p.setMarginStart(dp(8));
        row.addView(b, p);
    }

    private LinearLayout buttons(LinearLayout card) {
        LinearLayout row = new LinearLayout(getContext());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.topMargin = dp(8);
        card.addView(row, p);
        return row;
    }

    private View card(Recording r) {
        boolean isOpen = r.equals(open), plays = isOpen && playing();
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(colors.round(colors.card, 20));
        card.setForceDarkAllowed(false);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));

        LinearLayout top = new LinearLayout(getContext());
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(icon(plays ? PAUSE : PLAY, isOpen ? colors.onPrimary : colors.onButton, isOpen ? colors.primary : colors.button,
                plays ? Hub.text("Pause", "Duraklat") : Hub.text("Play", "Oynat"), () -> toggle(r)), dp(48), dp(48));
        LinearLayout names = new LinearLayout(getContext());
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(dp(12), 0, dp(8), 0);
        TextView title = text(r.title(), 16, colors.text, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        names.addView(title);
        names.addView(text(DateFormat.getTimeFormat(getContext()).format(new Date(r.time())) + " · " + clock(r.length()) + " · "
                + Formatter.formatShortFileSize(getContext(), r.size()), 14, colors.muted, false));
        top.addView(names, new LinearLayout.LayoutParams(0, WRAP, 1));
        top.addView(icon(SHARE, colors.muted, 0, Hub.text("Share", "Paylaş"), () -> r.share(getContext())), dp(48), dp(48));
        card.addView(top, MATCH, WRAP);
        card.setOnClickListener(v -> {
            if (isOpen) { stop(); open = null; part = null; }
            else { stop(); open = r; position = 0; part = null; }
            adapter.notifyDataSetChanged();
        });
        if (isOpen) details(card, r);
        return card;
    }

    private void details(LinearLayout card, Recording r) {
        bar = new TimeBar(getContext(), colors, r.length(), part != null, this::moved);
        bar.position = position;
        if (part != null) { bar.from = part[0]; bar.to = part[1]; bar.endActive = endActive; }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.topMargin = dp(8);
        card.addView(bar, p);
        times = text("", 14, colors.muted, false);
        times.setGravity(Gravity.CENTER);
        card.addView(times, MATCH, WRAP);
        showPosition();

        LinearLayout row = buttons(card);
        if (part == null) {
            button(row, Hub.text("Cut", "Kes"), false, () -> {
                if (r.length() <= TimeBar.SHORTEST) { Hub.toast(getContext(), Hub.text("Too short to cut", "Kesmek için çok kısa")); return; }
                pause();
                part = new long[] {0, r.length()};
                endActive = false;
                adapter.notifyDataSetChanged();
            });
            button(row, Hub.text("Rename", "Adlandır"), false, () -> rename(r));
            button(row, Hub.text("Delete", "Sil"), false, () -> delete(r));
            return;
        }
        button(row, Hub.text("−1 s", "−1 sn"), false, () -> nudge(-1000));
        button(row, Hub.text("+1 s", "+1 sn"), false, () -> nudge(1000));
        button(row, playing() ? Hub.text("Pause", "Duraklat") : Hub.text("Listen", "Dinle"), false, () -> toggle(r));
        row = buttons(card);
        button(row, Hub.text("Cancel", "Vazgeç"), false, this::back);
        button(row, Hub.text("Save a copy", "Kopyasını kaydet"), true, () -> cut(r));
    }

    private final class Rows extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int i) { return rows.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public boolean areAllItemsEnabled() { return false; }
        @Override public boolean isEnabled(int i) { return false; }

        /** Rows are few and light, so they are built anew each time. */
        @Override public View getView(int i, View old, ViewGroup parent) {
            FrameLayout row = new FrameLayout(getContext());
            if (rows.get(i) instanceof Recording r) {
                row.addView(card(r), MATCH, WRAP);
                row.setPadding(0, 0, 0, dp(4));
                return row;
            }
            boolean last = i == rows.size() - 1;
            TextView t = text((String) rows.get(i), 14, last ? colors.muted : colors.primary, !last);
            t.setPadding(dp(4), dp(16), dp(4), dp(8));
            if (!last) t.setAccessibilityHeading(true);
            row.addView(t, MATCH, WRAP);
            return row;
        }
    }
}
