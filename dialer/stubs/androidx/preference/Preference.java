package androidx.preference;
public class Preference {
    public interface OnPreferenceChangeListener { boolean onPreferenceChange(Preference p, Object o); }
    public interface OnPreferenceClickListener { boolean onPreferenceClick(Preference p); }
    public void setOnPreferenceClickListener(OnPreferenceClickListener l){}
    public Preference(android.content.Context c){}
    public Preference(android.content.Context c, android.util.AttributeSet a){}
    public void setTitle(CharSequence s){}
    public void setSummary(CharSequence s){}
    public void setIconSpaceReserved(boolean b){}
    public void setIntent(android.content.Intent i){}
    public void setOnPreferenceChangeListener(OnPreferenceChangeListener l){}
}
