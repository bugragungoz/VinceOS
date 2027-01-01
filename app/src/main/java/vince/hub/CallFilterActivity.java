package vince.hub;

import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.io.IOException;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.Set;

/** Also opened from the dialer's settings. It is exported, so the intent is never read. */
public class CallFilterActivity extends PageActivity {
    private TextView status, phoneBlockStatus, siteStatus;
    private Button roleButton, removeKey, removeSite;
    private Switch automatic;
    private EditText input, keyInput, siteInput;
    private LinearLayout blocked, allowed, recent;
    private View allowedCard;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.call_filter);
        scroll.setFilterTouchesWhenObscured(true);

        LinearLayout card = Ui.card(content, R.string.status);
        status = Ui.add(card, Ui.muted(this, 0));
        roleButton = Ui.add(card, Ui.button(this, 0, this::requestRole));

        card = Ui.card(content, R.string.rules);
        Ui.add(card, note(R.string.rules_info));
        for (CallRules.Rule r : CallRules.Rule.values()) addRule(card, r);

        card = Ui.card(content, R.string.blocklist);
        Ui.add(card, note(R.string.blocklist_info));
        input = field(R.string.blocklist_hint, InputType.TYPE_CLASS_PHONE);
        input.setId(R.id.number_input);
        addInput(card, input, R.string.block, this::block);
        blocked = Ui.add(card, Ui.column(this));

        card = Ui.card(content, R.string.allowed_numbers);
        allowedCard = card;
        allowed = Ui.add(card, Ui.column(this));

        card = Ui.card(content, R.string.site);
        Ui.add(card, note(R.string.site_info));
        siteInput = field(R.string.site_hint, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        siteInput.setId(R.id.site_input);
        addInput(card, siteInput, R.string.save, this::saveSite);
        siteStatus = Ui.add(card, note(0));
        automatic = Ui.toggle(Ui.row(card, getString(R.string.site_auto), getString(R.string.site_auto_info)), getString(R.string.site_auto),
                on -> CallerLookup.setAutomatic(this, on));
        removeSite = Ui.add(card, Ui.button(this, R.string.site_remove, () -> setSite("")));

        card = Ui.card(content, R.string.phoneblock);
        Ui.add(card, note(R.string.phoneblock_info));
        keyInput = field(R.string.phoneblock_hint, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyInput.setTypeface(android.graphics.Typeface.create("google-sans-text", android.graphics.Typeface.NORMAL)); // a password field is monospace
        keyInput.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        keyInput.setSaveEnabled(false);
        addInput(card, keyInput, R.string.save, this::saveKey);
        phoneBlockStatus = Ui.add(card, note(0));
        removeKey = Ui.add(card, Ui.button(this, R.string.phoneblock_remove, this::removeKey));

        card = Ui.card(content, R.string.recent_calls);
        Ui.add(card, note(R.string.recent_calls_info));
        recent = Ui.add(card, Ui.column(this));
    }

    private TextView note(int text) { return Ui.text(this, text == 0 ? "" : getString(text), 14, R.color.muted, false); }

    private EditText field(int hint, int type) {
        EditText e = new EditText(this);
        e.setInputType(type);
        e.setHint(hint);
        Ui.field(e);
        return e;
    }

    private void addInput(LinearLayout card, EditText e, int button, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(e, Ui.stretch());
        row.addView(Ui.button(this, button, action), Ui.end(this));
        Ui.add(card, row);
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override protected void onActivityResult(int code, int result, Intent data) { refresh(); }

    private void refresh() {
        RoleManager r = getSystemService(RoleManager.class);
        boolean available = r.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING), held = available && r.isRoleHeld(RoleManager.ROLE_CALL_SCREENING);
        status.setText(String.join(" ", getString(!available ? R.string.filter_unsupported : held ? R.string.filter_on : R.string.filter_off),
                getString(R.string.filter_scope)));
        roleButton.setText(held ? R.string.filter_change : R.string.filter_turn_on);
        roleButton.setVisibility(available ? View.VISIBLE : View.GONE);
        list(blocked, CallStore.blocked(this), false);
        Set<String> allow = CallStore.allowed(this);
        allowedCard.setVisibility(allow.isEmpty() ? View.GONE : View.VISIBLE);
        list(allowed, allow, true);
        showRecent(allow);
        refreshSite();
        refreshPhoneBlock();
    }

    private void requestRole() {
        RoleManager r = getSystemService(RoleManager.class);
        try {
            if (r.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
            else startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), 1);
        } catch (ActivityNotFoundException e) { toast(R.string.settings_failed); }
    }

    private void addRule(LinearLayout card, CallRules.Rule r) {
        Switch s = Ui.toggle(Ui.row(card, getString(r.label), getString(r.description)), getString(r.label), null);
        s.setChecked(CallStore.isOn(this, r));

        LinearLayout choice = new LinearLayout(this);
        Button[] b = new Button[2];
        Runnable paint = () -> {
            boolean reject = CallStore.action(this, r) == CallRules.Action.REJECT;
            Ui.select(b[0], !reject);
            Ui.select(b[1], reject);
        };
        b[0] = Ui.button(this, R.string.silence, () -> { CallStore.action(this, r, CallRules.Action.SILENCE); paint.run(); });
        b[1] = Ui.button(this, R.string.reject, () -> { CallStore.action(this, r, CallRules.Action.REJECT); paint.run(); });
        for (Button x : b) x.setContentDescription(getString(r.label) + ", " + x.getText());
        Ui.connect(b);
        paint.run();
        choice.addView(b[0], Ui.stretch());
        LinearLayout.LayoutParams p = Ui.stretch();
        p.setMarginStart(Ui.dp(this, 2));
        choice.addView(b[1], p);
        choice.setVisibility(s.isChecked() ? View.VISIBLE : View.GONE);
        Ui.add(card, choice);
        s.setOnCheckedChangeListener((v, on) -> {
            CallStore.setOn(this, r, on);
            choice.setVisibility(on ? View.VISIBLE : View.GONE);
        });
    }

    private void block() {
        String p = CallRules.pattern(input.getText().toString(), CallStore.country(this));
        if (p == null) { toast(R.string.pattern_invalid); return; }
        CallStore.add(this, p, false);
        input.setText("");
        refresh();
    }

    private String display(String number) { return number.isEmpty() ? getString(R.string.hidden_number) : CallRules.display(number); }

    private void list(LinearLayout l, Set<String> patterns, boolean inAllowed) {
        l.removeAllViews();
        if (patterns.isEmpty()) l.addView(Ui.muted(this, R.string.list_empty));
        for (String p : patterns)
            Ui.rowButton(Ui.row(l, display(p), null), display(p), R.string.remove, () -> { CallStore.remove(this, p, inAllowed); refresh(); });
    }

    private void showRecent(Set<String> allow) {
        recent.removeAllViews();
        List<CallStore.Entry> l = CallStore.recent(this);
        if (l.isEmpty()) { recent.addView(Ui.muted(this, R.string.no_calls)); return; }
        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
        for (CallStore.Entry e : l) {
            int what = switch (e.action()) { case ALLOW -> R.string.call_allowed; case SILENCE -> R.string.call_silenced; case REJECT -> R.string.call_rejected; };
            LinearLayout row = Ui.row(recent, display(e.number()),
                    format.format(new Date(e.time())) + "\n" + getString(what) + ": " + getString(e.reason().label));
            if (!e.number().isEmpty() && e.action() != CallRules.Action.ALLOW && !allow.contains(e.number()))
                Ui.rowButton(row, display(e.number()), R.string.allow, () -> { CallStore.add(this, e.number(), true); refresh(); });
        }
        Ui.add(recent, Ui.button(this, R.string.clear_log, () -> { CallStore.clearLog(this); refresh(); }));
    }

    private void refreshPhoneBlock() {
        boolean set = !Reputation.apiKey(this).isEmpty();
        removeKey.setVisibility(set ? View.VISIBLE : View.GONE);
        if (!set) { phoneBlockStatus.setText(R.string.phoneblock_off); return; }
        Shell.background(() -> {
            try { return Reputation.get(this).size(); } catch (IOException e) { return 0; }
        }, size -> {
            boolean failed = Reputation.prefs(this).getBoolean("failed", false);
            phoneBlockStatus.setText(failed ? getString(R.string.phoneblock_failed)
                    : size == 0 ? getString(R.string.phoneblock_waiting)
                    : getResources().getQuantityString(R.plurals.phoneblock_size, size, size));
        });
    }

    private void refreshSite() {
        String site = Reputation.site(this);
        siteStatus.setText(site.isEmpty() ? getString(R.string.site_off) : getString(R.string.site_on, site.replace("%s", "05001234567")));
        removeSite.setVisibility(site.isEmpty() ? View.GONE : View.VISIBLE);
        automatic.setEnabled(!site.isEmpty());
        automatic.setChecked(!site.isEmpty() && CallerLookup.isAutomatic(this));
    }

    private void saveSite() {
        String site = ComplaintLookup.site(siteInput.getText().toString());
        if (site == null) { toast(R.string.site_invalid); return; }
        siteInput.setText("");
        setSite(site);
    }

    private void setSite(String site) {
        Reputation.prefs(this).edit().putString("site", site).apply();
        if (site.isEmpty()) CallerLookup.setAutomatic(this, false);
        refreshSite();
    }

    private void saveKey() {
        String key = keyInput.getText().toString().trim();
        // Sent as an HTTP header, so only visible ASCII is accepted.
        if (!key.matches("[\\x21-\\x7e]{8,512}")) { toast(R.string.phoneblock_invalid); return; }
        Reputation.prefs(this).edit().putString("api_key", key).remove("failed").apply();
        keyInput.setText("");
        PhoneBlockJob.schedule(this);
        refreshPhoneBlock();
    }

    private void removeKey() {
        Reputation.prefs(this).edit().remove("api_key").remove("failed").apply();
        PhoneBlockJob.schedule(this);
        Shell.background(() -> {
            try { Reputation.get(this).clear(); } catch (IOException e) { /* nothing stored */ }
            return null;
        }, done -> refreshPhoneBlock());
    }
}
