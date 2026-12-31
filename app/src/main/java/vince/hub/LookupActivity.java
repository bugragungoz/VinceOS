package vince.hub;

import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.StringJoiner;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shows what is known about a number. Any app can open it, so opening alone sends nothing: the request needs a tap here,
 * or a tap on the ROM dialer's own button (extra run=true from the verified dialer).
 */
public class LookupActivity extends PageActivity {
    private static final String RUN = "run";
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(), LOCAL = Executors.newSingleThreadExecutor();

    private String number;
    private TextView known, result;
    private Button lookup, source, block;
    private String site;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        show(getIntent());
        if (b == null && number != null && !site.isEmpty() && getIntent().getBooleanExtra(RUN, false) && fromDialer()) runLookup();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        show(i);
    }

    /** The dialer must start this screen with ActivityOptions.setShareIdentityEnabled(true), or the user taps here. */
    private boolean fromDialer() {
        return Build.VERSION.SDK_INT >= 34 && DialerCaller.matches(this, getLaunchedFromPackage(), getLaunchedFromUid());
    }

    /** The address may have been entered meanwhile. */
    @Override protected void onRestart() {
        super.onRestart();
        if (number != null && !site.equals(Reputation.site(this))) show(getIntent());
    }

    private void show(Intent i) {
        site = Reputation.site(this);
        Uri u = i.getData();
        number = u != null && "tel".equals(u.getScheme()) ? PhoneNumber.parse(u.getSchemeSpecificPart(), CallStore.country(this)) : null;
        LinearLayout content = page(R.string.lookup_title);
        scroll.setFilterTouchesWhenObscured(true);
        if (number == null) { Ui.add(content, Ui.muted(this, R.string.lookup_invalid)); return; }

        LinearLayout card = Ui.card(content, R.string.lookup_number);
        Ui.add(card, Ui.text(this, CallRules.display(number), 22, R.color.text, true));
        known = Ui.add(card, Ui.muted(this, R.string.reading));
        showKnown();

        card = Ui.card(content, R.string.lookup_complaints_title);
        boolean ready = !site.isEmpty();
        lookup = Ui.add(card, Ui.button(this, R.string.lookup_run, this::runLookup));
        lookup.setVisibility(ready ? View.VISIBLE : View.GONE);
        if (!ready) Ui.add(card, Ui.button(this, R.string.site_enter, () -> startActivity(new Intent(this, CallFilterActivity.class))));
        Ui.add(card, Ui.text(this, ready ? getString(R.string.lookup_privacy, ComplaintLookup.host(site)) : getString(R.string.lookup_no_site), 14, R.color.muted, false));
        result = Ui.add(card, Ui.muted(this, 0));
        result.setVisibility(View.GONE);
        source = Ui.add(card, Ui.button(this, R.string.lookup_source, () -> { }));
        source.setVisibility(View.GONE);

        card = Ui.card(content, R.string.lookup_actions);
        String n = number;
        Ui.add(card, Ui.button(this, R.string.lookup_browser, () -> browse(ComplaintLookup.webSearch(n))));
        Ui.add(card, Ui.text(this, getString(R.string.lookup_browser_info), 14, R.color.muted, false));
        block = Ui.add(card, Ui.button(this, R.string.block, this::blockNumber));
        if (CallStore.blocked(this).contains(number)) { block.setText(R.string.blocked); block.setEnabled(false); }
    }

    /** Off the main thread: the first check reads the number lists from storage. */
    private void showKnown() {
        String n = number;
        TextView view = known;
        LOCAL.execute(() -> {
            NumberCheck.Result r = NumberCheck.check(this, n);
            runOnUiThread(() -> { if (!isDestroyed()) view.setText(r.level() == NumberCheck.NONE ? getString(R.string.lookup_nothing_known) : r.label()); });
        });
    }

    private void runLookup() {
        String n = number, from = site;
        lookup.setEnabled(false);
        result.setVisibility(View.VISIBLE);
        result.setText(R.string.lookup_running);
        WORKER.execute(() -> {
            ComplaintLookup.Result r = ComplaintLookup.lookup(from, n);
            try { Reputation.get(this).remember(n, r); } catch (IOException e) { /* only the memory of it is lost */ }
            runOnUiThread(() -> { if (!isDestroyed() && n.equals(number)) showResult(r); });
        });
    }

    private void showResult(ComplaintLookup.Result r) {
        result.setText(describe(r));
        boolean failed = r.status() == ComplaintLookup.Status.OPEN_IN_BROWSER;
        lookup.setEnabled(failed);
        source.setVisibility(r.status() == ComplaintLookup.Status.NO_PAGE ? View.GONE : View.VISIBLE);
        source.setOnClickListener(v -> browse(r.url()));
        showKnown();
    }

    private String describe(ComplaintLookup.Result r) {
        switch (r.status()) {
            case BRAND: return getString(R.string.lookup_brand, brandName(r.brand()));
            case NO_PAGE: return getString(R.string.lookup_none);
            case OPEN_IN_BROWSER: return getString(R.string.lookup_failed);
            default:
        }
        StringJoiner s = new StringJoiner("\n\n");
        if (!r.brand().isEmpty()) s.add(getResources().getQuantityString(R.plurals.lookup_mentions, r.count(), r.count(), brandName(r.brand())));
        else {
            String count = getResources().getQuantityString(R.plurals.lookup_count, r.count(), r.count());
            s.add(NumberReputation.suspicious(r, System.currentTimeMillis()) ? getString(R.string.lookup_suspect) + " " + count : count);
        }
        for (String t : r.titles()) s.add(getString(R.string.quoted, t.length() > 160 ? t.substring(0, 160) + "…" : t));
        LocalDate d = r.newest();
        if (d != null) s.add(getString(R.string.lookup_newest, d.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))));
        return s.toString();
    }

    /** "some-bank" -> "Some Bank" */
    private static String brandName(String slug) {
        StringJoiner s = new StringJoiner(" ");
        for (String w : slug.split("-")) if (!w.isEmpty()) s.add(Character.toUpperCase(w.charAt(0)) + w.substring(1));
        return s.toString();
    }

    private void browse(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)); }
        catch (ActivityNotFoundException e) { toast(R.string.no_browser); }
    }

    private void blockNumber() {
        String p = CallRules.pattern(number, CallStore.country(this));
        if (p == null) { toast(R.string.lookup_cannot_block); return; }
        CallStore.add(this, p, false);
        block.setText(R.string.blocked);
        block.setEnabled(false);
        boolean filtering = getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
                && CallStore.isOn(this, CallRules.Rule.BLOCKLIST);
        toast(filtering ? R.string.lookup_blocked : R.string.lookup_blocked_filter_off);
    }
}
