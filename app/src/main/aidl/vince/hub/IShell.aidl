package vince.hub;

interface IShell {
    void destroy() = 16777114;
    String run(String command) = 1;
    int[] blockedUids() = 2;
    void setInternet(int uid, boolean on) = 3;
    /** Path and hashes of the files in the shared storage, see StorageHashes. After is the last path of a scan that was cut off, or null. */
    ParcelFileDescriptor storageHashes(String after) = 4;
}
