package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

/** A wrong placeholder in one language ends the app only on phones with that language. */
public class StringsTest {
    private static final Pattern PLACE = Pattern.compile("%(\\d+)\\$[\\d.]*([a-z])");

    /** Texts with formatted="false": a % in them is meant to be seen. */
    private static final TreeSet<String> LITERAL = new TreeSet<>();

    /** Name, for plurals with the quantity, to text. */
    private static Map<String, String> read(String folder) throws Exception {
        Map<String, String> m = new TreeMap<>();
        Element root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File("src/main/res/" + folder + "/strings.xml")).getDocumentElement();
        for (String tag : new String[]{"string", "item"}) {
            NodeList l = root.getElementsByTagName(tag);
            for (int i = 0; i < l.getLength(); i++) {
                Element e = (Element) l.item(i);
                if (e.getAttribute("translatable").equals("false")) continue;
                String name = tag.equals("item") ? ((Element) e.getParentNode()).getAttribute("name") + "/" + e.getAttribute("quantity") : e.getAttribute("name");
                if (e.getAttribute("formatted").equals("false")) LITERAL.add(name);
                m.put(name, e.getTextContent());
            }
        }
        return m;
    }

    private static TreeSet<String> places(String text) {
        TreeSet<String> s = new TreeSet<>();
        for (Matcher m = PLACE.matcher(text); m.find(); ) s.add(m.group(1) + m.group(2));
        return s;
    }

    @Test public void bothLanguagesMatch() throws Exception {
        Map<String, String> english = read("values"), turkish = read("values-tr");
        assertTrue(english.size() > 400);
        assertEquals(english.keySet(), turkish.keySet());
        english.forEach((name, text) -> assertEquals(name, places(text), places(turkish.get(name))));
    }

    /** Android drops an apostrophe without a backslash, and two placeholders without numbers cannot change places in a translation. */
    @Test public void placeholdersAndQuotesAreWhole() throws Exception {
        for (String folder : new String[]{"values", "values-tr"}) read(folder).forEach((name, text) -> {
            String rest = PLACE.matcher(text.replace("%%", "")).replaceAll("");
            if (!rest.equals(text.replace("%%", ""))) assertFalse(name + ": " + text, rest.contains("%"));
            assertFalse(name + ": " + text, !LITERAL.contains(name) && Pattern.compile("%[0-9]*\\$|%[a-z]").matcher(rest).find());
            assertFalse(name + ": " + text, !text.startsWith("\"") && Pattern.compile("(^|[^\\\\])'").matcher(text).find());
        });
    }

    /** The call screen of the phone app has room for 40 characters. */
    @Test public void callScreenTextsAreShort() throws Exception {
        for (String folder : new String[]{"values", "values-tr"}) read(folder).forEach((name, text) -> {
            if (name.startsWith("check_complaints/")) assertTrue(text, text.replace("%1$d", "9999").length() <= 40);
            if (name.startsWith("category_")) assertTrue(text, text.length() <= 40);
        });
    }
}
