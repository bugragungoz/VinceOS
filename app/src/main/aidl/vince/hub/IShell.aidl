package vince.hub;

interface IShell {
    void destroy() = 16777114;
    String run(String command) = 1;
    boolean watchClipboard(String label, int seconds) = 2;
}
