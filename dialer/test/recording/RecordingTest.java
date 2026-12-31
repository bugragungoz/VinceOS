package vince.dialer;

import android.content.Context;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.StatFs;

import com.android.dialer.callrecord.CallRecording;
import com.android.incallui.call.CallList;
import com.android.incallui.call.CallRecorder;
import com.android.incallui.call.DialerCall;

import java.util.List;

public class RecordingTest {
    static CallRecorder recorder;
    static int failed;

    static void begin() {
        CallList.getInstance().calls.clear();
        if (recorder != null) AutoRecord.onLastCallEnded(recorder);
        recorder = CallRecorder.reset();
    }

    static DialerCall ring(String id, String number) {
        DialerCall call = new DialerCall(id, number);
        CallList.getInstance().calls.put(id, call);
        return call;
    }

    /** Makes this call the active one; the others are on hold. Null puts all on hold. */
    static void activate(DialerCall active) {
        CallList.getInstance().calls.values().forEach(call -> call.active = call == active);
        recorder.onCallListChange();
    }

    static void end(DialerCall call) {
        CallList.getInstance().calls.remove(call.id);
        recorder.onDisconnect(call);
        recorder.onCallListChange();
    }

    static DialerCall merge(DialerCall... calls) {
        DialerCall conference = ring("conference", null);
        conference.children = List.of(calls[0].id, calls[1].id);
        // Calls in a conference are neither active nor on hold.
        for (DialerCall call : calls) CallList.getInstance().calls.remove(call.id);
        conference.active = true;
        recorder.onCallListChange();
        return conference;
    }

    static void check(String name, List<String> files, boolean recording) {
        boolean ok = recorder.files.equals(files) && recorder.isRecording() == recording;
        System.out.println((ok ? "ok      " : "FAILED  ") + name + "  " + recorder.files);
        if (!ok) failed++;
    }

    public static void main(String[] args) {
        begin();
        DialerCall a = ring("a", "1");
        recorder.onCallListChange();
        check("nothing while it rings", List.of(), false);
        activate(a);
        activate(a);
        check("one file per call", List.of("1"), true);
        end(a);
        check("ends with the call", List.of("1"), false);

        begin();
        a = ring("a", "1");
        activate(a);
        DialerCall b = ring("b", "2");
        recorder.onCallListChange();
        end(b);
        check("a waiting call that is turned down changes nothing", List.of("1"), true);
        b = ring("b", "2");
        activate(b);
        activate(a);
        end(a);
        check("a new file after every change of call", List.of("1", "2", "1"), false);
        activate(b);
        check("the call that was on hold is recorded again", List.of("1", "2", "1", "2"), true);

        begin();
        a = ring("a", null);
        activate(a);
        b = ring("b", null);
        // The Dialer compares numbers, so it takes the end of one hidden caller for the other.
        recorder.onDisconnect(b);
        check("a second hidden caller gives up", java.util.Arrays.asList("null", "null"), true);

        begin();
        a = ring("a", "1");
        activate(a);
        b = ring("b", "2");
        activate(b);
        merge(a, b);
        check("the recording goes on in a conference", List.of("1", "2"), true);
        recorder.onDisconnect(b);
        check("one party leaves the conference", List.of("1", "2", "null"), true);

        begin();
        a = ring("a", "1");
        activate(a);
        recorder.userStops();
        activate(null);
        activate(a);
        check("stopped by hand stays off", List.of("1"), false);
        b = ring("b", "2");
        activate(b);
        recorder.userStops();
        DialerCall conference = ring("conference", null);
        conference.children = List.of("a", "b");
        activate(conference);
        check("also in a conference of that call", List.of("1", "2"), false);

        begin();
        recorder.failures = 9;
        activate(ring("a", "1"));
        for (int i = 0; i < 9; i++) Handler.runWaiting();
        check("four tries if it does not start", List.of("failed", "failed", "failed", "failed"), false);

        begin();
        recorder.failures = 1;
        a = ring("a", "1");
        activate(a);
        end(a);
        Handler.runWaiting();
        check("no try after the call", List.of("failed"), false);

        begin();
        recorder.failures = 9;
        recorder.context.microphoneAllowed = false;
        activate(ring("a", "1"));
        Handler.runWaiting();
        recorder.onCallListChange();
        check("one try without the permission", List.of("failed"), false);

        begin();
        AutoRecord.setEnabled(recorder.context, false);
        activate(ring("a", "1"));
        check("turned off", List.of(), false);
        AutoRecord.setEnabled(recorder.context, true);

        begin();
        MediaRecorder broken = new MediaRecorder();
        broken.failStop = true;
        Context full = new Context();
        full.resolver.full = true;
        AutoRecord.finish(full, broken, new CallRecording("1"));
        AutoRecord.finish(full, new MediaRecorder(), null);
        check("a full disk frees the microphone", List.of(), !broken.released);

        begin();
        Context context = new Context();
        AutoRecord.finish(context, broken, new CallRecording("1"));
        AutoRecord.finish(context, new MediaRecorder(), new CallRecording("1"));
        check("a file that cannot be played is deleted", List.of(), context.resolver.deleted != 1 || context.resolver.completed != 1);

        begin();
        StatFs.free = 100L << 20;
        a = ring("a", "1");
        activate(a);
        recorder.onCallListChange();
        check("a full storage is said once", List.of(), Hub.toasts != 1);

        begin();
        StatFs.free = 105L << 20;
        activate(ring("a", "1"));
        MediaRecorder small = new MediaRecorder();
        AutoRecord.setQuality(recorder.context, small, 1);
        check("the file may fill what is free", List.of("1"), small.limit == 5L << 20 && Hub.toasts == 1);
        small.listener.onInfo(small, MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED, 0);
        recorder.onCallListChange();
        check("says that the storage is full", List.of("1"), Hub.toasts == 2);
        StatFs.free = 1L << 30;

        if (failed > 0) System.exit(1);
    }
}
