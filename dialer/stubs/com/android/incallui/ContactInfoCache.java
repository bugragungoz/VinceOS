package com.android.incallui;
public class ContactInfoCache {
    public class ContactCacheEntry {
        public android.net.Uri lookupUri;
        public boolean isEmergencyNumber;
        public boolean isVoicemailNumber;
        public boolean isLocalContact(){return false;}
    }
}
