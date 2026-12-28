package vince.merkez;

interface IBekci {
    void destroy() = 16777114;
    void ayarla(boolean ucParmak, boolean kilit, in String[] paketler, long sure) = 1;
    void acildi(String paket) = 2;
    String[] durum() = 3;
}
