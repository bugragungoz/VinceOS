package vince.hub;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Runs a command on the computer; Shell itself needs Android. */
final class RealShell {
    private RealShell() {}

    static String run(String command) throws Exception {
        // As input, not as an argument: Windows changes the quotes in those.
        Process p = new ProcessBuilder("sh").redirectErrorStream(true).start();
        try (OutputStream in = p.getOutputStream()) { in.write(command.getBytes(StandardCharsets.UTF_8)); }
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return output;
    }
}
