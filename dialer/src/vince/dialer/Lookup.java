package vince.dialer;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.telecom.TelecomManager;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import com.android.dialer.app.calllog.CallLogListItemViewHolder;
import com.android.dialer.phonenumbercache.ContactInfo;
import com.android.dialer.phonenumberutil.PhoneNumberHelper;
import com.android.dialer.util.UriUtils;
import com.android.incallui.ContactInfoCache;
import com.android.incallui.call.DialerCall;

/** "Look up" for numbers that are not in contacts; Vince does the search. */
public final class Lookup {
    private static final String TAG = "VinceLookup";
    private static final String ROW_TAG = "vince.lookup";
    private static final String ICON = "quantum_ic_search_vd_theme_24";

    private Lookup() {}

    public static void addNotificationAction(
            Notification.Builder builder, ContactInfoCache.ContactCacheEntry contact, DialerCall call) {
        // Runs while the phone rings: a button less is better than no call notification.
        try {
            addAction(builder, contact, call);
        } catch (RuntimeException e) {
            Log.w(TAG, "no lookup button", e);
        }
    }

    private static void addAction(
            Notification.Builder builder, ContactInfoCache.ContactCacheEntry contact, DialerCall call) {
        Context context = call.context;
        String number = call.getNumber();
        if (!SpamCheck.isRinging(call) || TextUtils.isEmpty(number)
                || call.getNumberPresentation() != TelecomManager.PRESENTATION_ALLOWED
                || contact.isLocalContact() || isContact(contact.lookupUri)
                || contact.isEmergencyNumber || call.isEmergencyCall() || call.isVoiceMailNumber()
                || !Hub.isTrusted(context)) return;
        PendingIntent intent = PendingIntent.getActivity(context, 0, Hub.lookupIntent(number),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE, Hub.shareIdentity());
        builder.addAction(new Notification.Action.Builder(
                Icon.createWithResource(context, id(context, "drawable", ICON)), Hub.text("Look up", "Sorgula"), intent).build());
    }

    /** Adds the row above "Call details". Holders are recycled, so visibility is set every time. */
    public static void bindCallLogAction(CallLogListItemViewHolder holder) {
        try {
            bindRow(holder);
        } catch (RuntimeException e) {
            Log.w(TAG, "no lookup row", e);
            // A reused row would still look up the number it had before.
            View row = holder.actionsView == null ? null : holder.actionsView.findViewWithTag(ROW_TAG);
            if (row != null) row.setVisibility(View.GONE);
        }
    }

    private static void bindRow(CallLogListItemViewHolder holder) {
        ViewGroup actions = (ViewGroup) holder.actionsView;
        Context context = holder.context;
        String number = holder.number;
        boolean show = !TextUtils.isEmpty(number) && !isContact(holder.info)
                && holder.numberPresentation == TelecomManager.PRESENTATION_ALLOWED
                && !PhoneNumberHelper.isEmergencyNumber(context, number) && Hub.isTrusted(context);
        View row = actions.findViewWithTag(ROW_TAG);
        if (row == null) {
            if (!show) return;
            row = createRow(actions);
            actions.addView(row, actions.indexOfChild(holder.detailsButtonView));
        }
        row.setVisibility(show ? View.VISIBLE : View.GONE);
        row.setOnClickListener(v -> Hub.open(context, Hub.lookupIntent(number)));
    }

    /** Borrows the "Call details" row from a second copy of the layout to match the other rows. */
    private static View createRow(ViewGroup actions) {
        Context context = actions.getContext();
        ViewGroup copy = (ViewGroup) LayoutInflater.from(context)
                .inflate(id(context, "layout", "call_log_list_item_actions"), actions, false);
        ViewGroup row = copy.findViewById(id(context, "id", "details_action"));
        copy.removeView(row);
        row.setId(View.NO_ID);
        row.setTag(ROW_TAG);
        ((ImageView) row.getChildAt(0)).setImageResource(id(context, "drawable", ICON));
        ((TextView) row.getChildAt(1)).setText(Hub.text("Look up number", "Numarayı sorgula"));
        return row;
    }

    static boolean isContact(ContactInfo info) {
        return info != null && isContact(info.lookupUri);
    }

    /** Numbers known only from the call log or a directory have an "encoded" URI. */
    private static boolean isContact(Uri lookupUri) {
        return lookupUri != null && !UriUtils.isEncodedContactUri(lookupUri);
    }

    private static int id(Context context, String type, String name) {
        return context.getResources().getIdentifier(name, type, "com.android.dialer");
    }
}
