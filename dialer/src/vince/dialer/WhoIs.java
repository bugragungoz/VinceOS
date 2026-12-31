package vince.dialer;

import android.content.ContentProviderClient;
import android.content.Context;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.RemoteException;
import android.telecom.Call;
import android.telecom.TelecomManager;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.dialer.phonenumberutil.PhoneNumberHelper;
import com.android.incallui.call.CallList;
import com.android.incallui.call.DialerCall;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** "Who is it?" on the call screen: what others wrote about an unknown caller, looked up by Vince. */
public final class WhoIs {
    private static final String TAG = "VinceWhoIs";
    private static final String VIEW_TAG = "vince.whois";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService WORKER = Executors.newCachedThreadPool();

    /** Callers that can be asked about. Main thread only, like the views. */
    private static final Map<DialerCall, State> calls = new WeakHashMap<>();
    /** Name views of the open call screens. */
    private static final Set<TextView> names = Collections.newSetFromMap(new WeakHashMap<>());

    private static final class State {
        boolean asked;
        String answer;
    }

    private WhoIs() {}

    /** Vince starts its automatic lookup here, if the user turned it on. */
    static void onIncomingCall(Context context, DialerCall call) {
        String number = call.getNumber();
        if (TextUtils.isEmpty(number) || call.getNumberPresentation() != TelecomManager.PRESENTATION_ALLOWED
                || call.isEmergencyCall() || call.isVoiceMailNumber()
                || call.hasProperty(Call.Details.PROPERTY_EMERGENCY_CALLBACK_MODE)) return;
        WORKER.execute(() -> {
            try {
                if (!Hub.isTrusted(context) || PhoneNumberHelper.isEmergencyNumber(context, number)
                        || SpamCheck.isInContacts(context, number) || ask(context, number, false) == null) return;
                MAIN.post(() -> {
                    if (call.getState() == 9 || call.getState() == 10) return; // DISCONNECTING, DISCONNECTED
                    calls.put(call, new State());
                    refresh();
                });
            } catch (Exception e) {
                Log.w(TAG, "no lookup on the call screen: " + e);
            }
        });
    }

    /** Runs every time the call screen shows its caller. */
    public static void bind(TextView name) {
        try {
            names.add(name);
            show(name);
        } catch (RuntimeException e) {
            Log.w(TAG, "no button", e);
        }
    }

    private static void refresh() {
        for (TextView name : List.copyOf(names)) if (name.isAttachedToWindow()) bind(name);
    }

    private static DialerCall current() {
        CallList list = CallList.getInstance();
        DialerCall call = list.getIncomingCall();
        // A call that is being made is on the screen, not the one on hold.
        if (call == null) call = list.getPendingOutgoingCall();
        if (call == null) call = list.getOutgoingCall();
        return call != null ? call : list.getActiveOrBackgroundCall();
    }

    private static void show(TextView name) {
        if (!(name.getParent() instanceof LinearLayout grid)) return;
        TextView view = grid.findViewWithTag(VIEW_TAG);
        DialerCall call = current();
        State state = call == null ? null : calls.get(call);
        if (state == null) {
            if (view != null) {
                view.setVisibility(View.GONE);
                view.setOnClickListener(null); // it holds the call
            }
            return;
        }
        if (view == null) grid.addView(view = create(name), position(grid, name));
        view.setVisibility(View.VISIBLE);
        view.setText(state.answer != null ? state.answer
                : state.asked ? Hub.text("Looking up…", "Aranıyor…") : Hub.text("Who is it?", "Numara kim?"));
        view.setOnClickListener(state.asked ? null : v -> {
            state.asked = true;
            state.answer = null;
            refresh();
            Context context = v.getContext().getApplicationContext();
            String number = call.getNumber();
            WORKER.execute(() -> {
                String answer = null;
                try { answer = ask(context, number, true); } catch (Exception e) { Log.w(TAG, "no answer: " + e); }
                String text = TextUtils.isEmpty(answer) ? Hub.text("No answer. Tap to try again.", "Yanıt yok. Yeniden denemek için dokun.") : answer;
                boolean failed = TextUtils.isEmpty(answer);
                MAIN.post(() -> {
                    state.answer = text;
                    state.asked = !failed;
                    refresh();
                });
            });
        });
        view.setClickable(!state.asked);
    }

    /** Below the row with the number and the timer. */
    private static int position(LinearLayout grid, TextView name) {
        int id = name.getResources().getIdentifier("contactgrid_bottom_row", "id", "com.android.dialer");
        View row = grid.findViewById(id);
        return grid.indexOfChild(row != null && row.getParent() == grid ? row : name) + 1;
    }

    private static TextView create(TextView name) {
        Context context = name.getContext();
        float density = context.getResources().getDisplayMetrics().density;
        int color = name.getCurrentTextColor(), side = Math.round(20 * density), top = Math.round(12 * density);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color & 0xffffff | 0x29000000);
        shape.setCornerRadius(24 * density);
        TextView view = new TextView(context);
        view.setTag(VIEW_TAG);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(color & 0xffffff | 0x33000000), shape, null));
        view.setTextColor(color);
        view.setTextSize(15);
        view.setTypeface(Typeface.create("google-sans-text-medium", Typeface.NORMAL));
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(Math.round(48 * density));
        view.setMaxLines(6);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setPadding(side, top, side, top);
        view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        place.gravity = Gravity.CENTER_HORIZONTAL;
        place.setMargins(side, top, side, 0);
        view.setLayoutParams(place);
        return view;
    }

    /** Null if there is no address to ask, an empty text if it was not waited for. */
    private static String ask(Context context, String number, boolean wait) throws RemoteException {
        Uri uri = new Uri.Builder().scheme("content").authority(SpamCheck.AUTHORITY).path("ask")
                .appendQueryParameter("number", number).appendQueryParameter("wait", wait ? "1" : "0").build();
        // Unstable client: a crash in Vince must not take the Dialer down.
        try (ContentProviderClient client = context.getContentResolver().acquireUnstableContentProviderClient(SpamCheck.AUTHORITY)) {
            if (client == null) return null;
            try (Cursor cursor = client.query(uri, null, null, null, null)) {
                if (cursor == null || !cursor.moveToFirst() || cursor.getInt(cursor.getColumnIndexOrThrow("ready")) == 0) return null;
                return cursor.getString(cursor.getColumnIndexOrThrow("text"));
            }
        }
    }
}
