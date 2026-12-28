package vince.merkez;

interface IKomut {
    void destroy() = 16777114;
    String calistir(String komut) = 1;
    boolean panoyuIzle(String etiket, int saniye) = 2;
}
