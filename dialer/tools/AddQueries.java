import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Adds {@code <queries><package android:name="..."/></queries>} to a binary AndroidManifest.xml, in place. */
public class AddQueries {
    static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";
    static final int POOL = 0x0001, RESOURCE_MAP = 0x0180, START = 0x0102, END = 0x0103, ATTR_NAME = 0x01010003;

    static ByteBuffer in;
    static int strings, stringsStart;

    public static void main(String[] args) throws Exception {
        Path file = Path.of(args[0]);
        in = ByteBuffer.wrap(Files.readAllBytes(file)).order(ByteOrder.LITTLE_ENDIAN);
        int pool = 8, poolSize = in.getInt(pool + 4), map = pool + poolSize;
        strings = in.getInt(pool + 8);
        stringsStart = pool + in.getInt(pool + 20);
        check(in.getShort(pool) == POOL && in.getInt(pool + 12) == 0 && in.getInt(pool + 16) == 0, "unexpected string pool");
        check(in.getShort(map) == RESOURCE_MAP, "no resource map");
        check(find("queries") < 0, "manifest already has <queries>");

        int name = -1;
        for (int i = 0; i < (in.getInt(map + 4) - 8) / 4; i++) if (in.getInt(map + 8 + 4 * i) == ATTR_NAME) name = i;
        int ns = find(ANDROID_NS), usesSdk = find("uses-sdk");
        check(name >= 0 && ns >= 0 && usesSdk >= 0, "missing android:name or <uses-sdk>");

        String[] added = {"queries", "package", args[1]};
        int queries = strings, pkg = strings + 1, value = strings + 2;
        ByteArrayOutputStream text = new ByteArrayOutputStream();
        int dataSize = pool + poolSize - stringsStart;
        ByteBuffer offsets = buffer(4 * added.length);
        for (int i = 0; i < added.length; i++) {
            offsets.putInt(dataSize + text.size());
            text.write(buffer(2).putShort((short) added[i].length()).array());
            text.write(added[i].getBytes(StandardCharsets.UTF_16LE));
            text.write(new byte[2]);
        }
        while (text.size() % 4 != 0) text.write(0);

        int insert = map;
        while (!(in.getShort(insert) == END && in.getInt(insert + 20) == usesSdk)) insert += in.getInt(insert + 4);
        insert += in.getInt(insert + 4);

        int offsetsEnd = pool + 28 + 4 * strings;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(in.array(), 0, offsetsEnd);
        out.write(offsets.array());
        out.write(in.array(), offsetsEnd, pool + poolSize - offsetsEnd);
        out.write(text.toByteArray());
        out.write(in.array(), map, insert - map);
        out.write(node(START, queries, 0).array());
        out.write(node(START, pkg, 1).putInt(ns).putInt(name).putInt(value).putInt(0x03000008).putInt(value).array());
        out.write(node(END, pkg, 0).array());
        out.write(node(END, queries, 0).array());
        out.write(in.array(), insert, in.capacity() - insert);

        ByteBuffer result = ByteBuffer.wrap(out.toByteArray()).order(ByteOrder.LITTLE_ENDIAN);
        result.putInt(4, result.capacity());
        result.putInt(pool + 4, poolSize + offsets.capacity() + text.size());
        result.putInt(pool + 8, strings + added.length);
        result.putInt(pool + 20, stringsStart - pool + offsets.capacity());
        Files.write(file, result.array());
    }

    static ByteBuffer node(int type, int name, int attributes) {
        int size = type == END ? 24 : 36 + 20 * attributes;
        ByteBuffer b = buffer(size).putShort((short) type).putShort((short) 16).putInt(size)
                .putInt(0).putInt(-1).putInt(-1).putInt(name);
        if (type == START) b.putShort((short) 20).putShort((short) 20).putShort((short) attributes).position(36);
        return b;
    }

    static ByteBuffer buffer(int size) {
        return ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
    }

    static int find(String wanted) {
        for (int i = 0; i < strings; i++) {
            int at = stringsStart + in.getInt(8 + 28 + 4 * i), length = in.getShort(at);
            if (length == wanted.length()
                    && new String(in.array(), at + 2, 2 * length, StandardCharsets.UTF_16LE).equals(wanted)) return i;
        }
        return -1;
    }

    static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }
}
