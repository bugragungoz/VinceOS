package vince.hub;

import java.nio.charset.StandardCharsets;

/** Runs a command on the computer; Shell itself needs Android. */
final class RealShell {
    private RealShell() {}

    static String run(String command) throws Exception {
        Process p = new ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start();
        p.getOutputStream().close();
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return output;
    }
}
