package vince.hub;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Crash records of Android's drop box, without Android: reading them and taking personal data out. */
final class Report {
    static final String[] TAGS = {"system_server_crash", "system_server_anr", "system_server_watchdog", "SYSTEM_LAST_KMSG",
            "system_app_crash", "system_app_anr", "data_app_crash", "data_app_anr", "SYSTEM_TOMBSTONE"};
    private static final int LINES = 60, MOST = 30;

    private static final Pattern HEAD = Pattern.compile("(\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d) (\\w+) \\(.*");
    private static final Pattern PROCESS = Pattern.compile("(?m)^(?:Process|Cmdline): (\\S+)|>>> (\\S+) <<<");
    private static final Pattern CAUSE = Pattern.compile("(?m)^(?:Caused by: )?((?:[\\w$]+\\.)+[\\w$]*(?:Exception|Error|Failure)\\b.*)$|^(signal \\d+ .*)$|^Subject: (.*)$");
    /** From here on a native crash lists memory, open files and the log of the app. */
    private static final Pattern PRIVATE = Pattern.compile("(?m)^\\s*(?:\\S+ \\S+ F DEBUG\\s*: )?(?:memory near|memory map|open files|--------- |registers|\\s*x0 ).*");

    private Report() {}

    record Crash(String time, String kind, String process, String cause, String text) { }

    /** The newest records, cut on the phone: all of them would be too much for one answer. */
    static String readCommand() {
        return "for t in " + String.join(" ", TAGS) + "; do timeout 8 dumpsys dropbox --print $t 2>/dev/null"
                + " | awk '/^=====/{n=0} n++<" + (LINES + 20) + "' | tail -c 25000; echo; done; echo @end";
    }

    /** Newest first; null if the output is incomplete. since: "2026-12-31 00:00:00". */
    static List<Crash> parse(String output, String since) {
        if (output == null || !output.trim().endsWith("@end")) return null;
        List<Crash> l = new ArrayList<>();
        for (String part : output.substring(0, output.lastIndexOf("@end")).split("(?m)^=====+$")) {
            String s = part.strip();
            int line = s.indexOf('\n');
            Matcher h = HEAD.matcher(line < 0 ? s : s.substring(0, line));
            if (!h.matches() || h.group(1).compareTo(since) < 0) continue;
            String text = s.substring(Math.max(line, 0)).strip().replaceAll("(?s)\n(?:Searching for: |Drop box contents: |\\(No entries).*", "");
            Matcher p = PRIVATE.matcher(text);
            if (h.group(2).equals("SYSTEM_TOMBSTONE") && p.find()) text = text.substring(0, p.start()).stripTrailing() + "\n" + backtrace(text);
            Matcher process = PROCESS.matcher(text), cause = CAUSE.matcher(text);
            String why = "";
            // The last one is the root cause.
            while (cause.find()) for (int g = 1; g <= 3; g++) if (cause.group(g) != null) why = cause.group(g);
            boolean named = process.find();
            l.add(new Crash(h.group(1), h.group(2), !named ? "" : process.group(1) != null ? process.group(1) : process.group(2),
                    clean(why), clean(first(text, LINES))));
        }
        l.sort((a, b) -> b.time.compareTo(a.time));
        return l.size() > MOST ? new ArrayList<>(l.subList(0, MOST)) : l;
    }

    private static String backtrace(String text) {
        StringBuilder s = new StringBuilder();
        for (String x : text.split("\n")) if (x.matches(".*#\\d\\d+ pc .*") && s.length() < 4000) s.append(x.strip()).append('\n');
        return s.toString();
    }

    private static String first(String text, int lines) {
        String[] l = text.split("\n");
        return l.length <= lines ? text : String.join("\n", java.util.Arrays.asList(l).subList(0, lines)) + "\n…";
    }

    private static final Object[][] RULES = {
            // Addresses of files, pages, numbers and people. The authority of a content address names only the app.
            {"\\b(content://[\\w.]+)[^\\s\"')}\\]]*", "$1/…"},
            {"\\b(https?|ftp|smb|file|rtsp|wss?)://[^\\s\"')}\\]]+", "$1://…"},
            {"\\b(tel|sms|smsto|mms|mmsto|mailto|geo|voicemail|sip|upi|otpauth):[^\\s\"')}\\]]+", "$1:…"},
            {"[\\w.+%-]+@[\\w-]+(?:\\.[\\w-]+)+", "<e-mail>"},
            // Names of files may contain spaces, so the rest of the line goes too.
            {"/(?:storage|sdcard|mnt/(?:media_rw|user|runtime|pass_through|installer|androidwritable)|data/media)/.*", "/storage/…"},
            {"/data/(data|user/\\d+|user_de/\\d+)/([\\w.]+)/.*", "/data/$1/$2/…"},
            {"(?i)\\b(?:[0-9a-f]{2}:){5}[0-9a-f]{2}\\b", "<mac>"},
            {"(?<![\\w.])(?:(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)\\.){3}(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)(?![\\w.])", "<ip>"},
            {"(?i)(?<![\\w:.])(?:[0-9a-f]{0,4}:){3,7}[0-9a-f]{1,4}(?![\\w:])", "<ip>"},
            {"(?i)(?<![\\w:.])(?=[0-9a-f:]*\\d)[0-9a-f]{1,4}(?::[0-9a-f]{1,4})*::(?:[0-9a-f]{1,4}(?::[0-9a-f]{1,4})*)?(?![\\w:])", "<ip>"},
            // Phone, card and device numbers. A hexadecimal address of a native crash starts with zeros.
            {"(?<![\\w.])(?!0000)\\+?\\d{9,19}(?![\\w.])", "<number>"},
            {"(?<![\\w.])\\+\\d[\\d ()-]{7,}\\d", "<number>"},
            {"(?<![\\w.:-])(?:\\d{4}[ -]){3}\\d{4}(?![\\w.-])", "<number>"},
            {"(?<![\\w.:-])(?:0 ?)?(?:\\(\\d{3}\\)|\\d{3})[ -]?\\d{3}[ -]\\d{2}[ -]?\\d{2}(?![\\w.-])", "<number>"},
            {"(?i)\\b(bearer|basic)\\s+[\\w.+/=~-]{8,}", "$1 …"},
            {"(?i)\\b(cookie|authorization)([\"']?\\s*[=:]\\s*).+", "$1$2…"},
            // Values with spaces: to the closing quote, and the name of a network without quotes to the next comma.
            {"(?i)\\b(ssid|bssid|serial|imei|imsi|iccid|token|password|passwd|secret)([\"']?\\s*[=:]\\s*)(?:\"[^\"\\n]*\"?|'[^'\\n]*'?)", "$1$2…"},
            {"(?i)\\b(ssid)(\\s*[=:]\\s*)(?!…)[^,;\\n]+", "$1$2…"},
            {"(?i)\\b(bssid|serial|imei|imsi|iccid|token|password|passwd|secret)([\"']?\\s*[=:]\\s*)(?!…)\\S+", "$1$2…"},
            // Quoted text that is not the name of something in the code.
            {"\"(?![\\w.$/<>:…-]{1,80}\")[^\"\\n]+\"", "\"…\""},
    };
    static {
        for (Object[] r : RULES) r[0] = Pattern.compile((String) r[0]);
    }

    static String clean(String s) {
        for (Object[] r : RULES) s = ((Pattern) r[0]).matcher(s).replaceAll((String) r[1]);
        return s;
    }

    static String text(String head, List<Crash> crashes) {
        StringBuilder s = new StringBuilder(head);
        for (Crash c : crashes) {
            if (s.length() > 90_000) { s.append("\n…\n"); break; }
            s.append("\n===== ").append(c.time).append(' ').append(c.kind).append(" =====\n").append(c.text).append('\n');
        }
        return s.toString();
    }
}
