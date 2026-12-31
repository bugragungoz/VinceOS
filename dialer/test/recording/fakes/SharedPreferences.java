package android.content;
import java.util.HashMap;
import java.util.Map;
public class SharedPreferences {
    public final Map<String, Object> values = new HashMap<>();
    public boolean contains(String key) { return values.containsKey(key); }
    public boolean getBoolean(String key, boolean fallback) { return (Boolean) values.getOrDefault(key, fallback); }
    public Editor edit() { return new Editor(); }
    public class Editor {
        public Editor putBoolean(String key, boolean value) { values.put(key, value); return this; }
        public Editor putString(String key, String value) { values.put(key, value); return this; }
        public boolean commit() { return true; }
    }
}
