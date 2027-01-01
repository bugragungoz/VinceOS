package vince.hub;

interface IShell {
    void destroy() = 16777114;
    String run(String command) = 1;
    int[] blockedUids() = 2;
    void setInternet(int uid, boolean on) = 3;
    /** Path and hashes of the files in the shared storage, see StorageHashes. After is the last path of a scan that was cut off, or null. */
    ParcelFileDescriptor storageHashes(String after) = 4;
    /** See Hotspot.state(). */
    String[] hotspot() = 5;
    boolean blockClient(String mac, boolean on) = 6;
    /** Several apps may play at the same time. */
    void setSharedSound(boolean on) = 7;
}
