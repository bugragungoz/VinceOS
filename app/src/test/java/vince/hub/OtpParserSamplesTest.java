package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** One test per line of the sample files. */
@RunWith(Parameterized.class)
public class OtpParserSamplesTest {
    @Parameterized.Parameters(name = "{index}: {0} {1}")
    public static List<Object[]> samples() throws IOException {
        List<Object[]> l = new ArrayList<>();
        for (String file : new String[]{"/sms_samples.txt", "/sms_samples_2.txt"})
            try (BufferedReader r = new BufferedReader(new InputStreamReader(OtpParserSamplesTest.class.getResourceAsStream(file), StandardCharsets.UTF_8))) {
                for (String s; (s = r.readLine()) != null; ) if (!s.isBlank() && !s.startsWith("#")) l.add(s.split("\\|", 3));
            }
        return l;
    }

    @Parameterized.Parameter(0) public String code;
    @Parameterized.Parameter(1) public String purpose;
    @Parameterized.Parameter(2) public String message;

    @Test public void parses() {
        OtpParser k = OtpParser.parse(message);
        if (code.equals("-")) { assertNull(message, k); return; }
        assertNotNull(message, k);
        assertEquals(message, code, k.code);
        assertEquals(message, purpose, k.purpose.name());
    }
}
