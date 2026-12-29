package vince.hub;

interface IShell {
    void destroy() = 16777114;
    String run(String command) = 1;
    int[] blockedUids() = 2;
    void setInternet(int uid, boolean on) = 3;
}
