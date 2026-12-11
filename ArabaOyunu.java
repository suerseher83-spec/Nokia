import javax.microedition.midlet.MIDlet;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.game.GameCanvas;
import java.util.Random;

public class ArabaOyunu extends MIDlet {
    private OyunEkrani ekran;

    protected void startApp() {
        if (ekran == null) {
            ekran = new OyunEkrani();
            Display.getDisplay(this).setCurrent(ekran);
            ekran.baslat();
        }
    }

    protected void pauseApp() {}

    protected void destroyApp(boolean unconditional) {
        if (ekran != null) {
            ekran.durdur();
        }
    }
}

class OyunEkrani extends GameCanvas implements Runnable {
    private volatile boolean calisiyor;
    private boolean oyunBitti = false;
    private boolean baslangicEkrani = true;

    private int w, h;
    private int yolSol, yolGenislik;
    private int arabaW = 24, arabaH = 40;
    private int arabaX, arabaY;

    private boolean tusSol = false;
    private boolean tusSag = false;

    private int skor = 0;
    private int rekor = 0;
    private int hiz = 4;
    private int seritOffset = 0;

    // Garbage Collector takılmasını önlemek için sabit engel havuzu
    private static final int MAX_ENGEL = 4;
    private int[] engelX = new int[MAX_ENGEL];
    private int[] engelY = new int[MAX_ENGEL];
    private int[] engelRenk = new int[MAX_ENGEL];
    private boolean[] engelAktif = new boolean[MAX_ENGEL];

    private Random rng = new Random();
    private Font kucukFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_SMALL);
    private Font buyukFont = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM);

    public OyunEkrani() {
        super(false);
        setFullScreenMode(true);
    }

    public void baslat() {
        w = getWidth();
        h = getHeight();
        yolGenislik = (w * 3) / 4;
        yolSol = (w - yolGenislik) / 2;
        oyunuSifirla();
        calisiyor = true;
        new Thread(this).start();
    }

    public void durdur() {
        calisiyor = false;
    }

    private void oyunuSifirla() {
        arabaX = w / 2 - arabaW / 2;
        arabaY = h - arabaH - 16;
        skor = 0;
        hiz = 4;
        oyunBitti = false;
        for (int i = 0; i < MAX_ENGEL; i++) {
            engelAktif[i] = false;
        }
        // İlk iki engeli aralıklı yerleştir
        yeniEngel(0, -60);
        yeniEngel(1, -190);
    }

    private void yeniEngel(int idx, int baslangicY) {
        int serit = (rng.nextInt() & 0x7FFFFFFF) % 3;
        int seritGen = yolGenislik / 3;
        engelX[idx] = yolSol + serit * seritGen + (seritGen - arabaW) / 2;
        engelY[idx] = baslangicY;
        int r = (rng.nextInt() & 0x7FFFFFFF) % 3;
        if (r == 0) engelRenk[idx] = 0x3399FF;
        else if (r == 1) engelRenk[idx] = 0xFFCC00;
        else engelRenk[idx] = 0x33CC66;
        engelAktif[idx] = true;
    }

    protected void keyPressed(int keyCode) {
        int action = getGameAction(keyCode);
        if (keyCode == Canvas.KEY_NUM4 || action == Canvas.LEFT) tusSol = true;
        if (keyCode == Canvas.KEY_NUM6 || action == Canvas.RIGHT) tusSag = true;

        if (keyCode == Canvas.KEY_NUM5 || action == Canvas.FIRE) {
            if (baslangicEkrani) {
                baslangicEkrani = false;
            } else if (oyunBitti) {
                oyunuSifirla();
            }
        }
    }

    protected void keyReleased(int keyCode) {
        int action = getGameAction(keyCode);
        if (keyCode == Canvas.KEY_NUM4 || action == Canvas.LEFT) tusSol = false;
        if (keyCode == Canvas.KEY_NUM6 || action == Canvas.RIGHT) tusSag = false;
    }

    public void run() {
        Graphics g = getGraphics();
        while (calisiyor) {
            long t0 = System.currentTimeMillis();

            if (!baslangicEkrani && !oyunBitti) {
                guncelle();
            }
            ciz(g);
            flushGraphics();

            long gecen = System.currentTimeMillis() - t0;
            if (gecen < 33) {
                try {
                    Thread.sleep(33 - gecen);
                } catch (InterruptedException e) {}
            }
        }
    }

    private void guncelle() {
        int tuslar = getKeyStates();
        if (tusSol || (tuslar & LEFT_PRESSED) != 0) {
            arabaX -= 5;
            if (arabaX < yolSol + 4) arabaX = yolSol + 4;
        }
        if (tusSag || (tuslar & RIGHT_PRESSED) != 0) {
            arabaX += 5;
            if (arabaX > yolSol + yolGenislik - arabaW - 4) {
                arabaX = yolSol + yolGenislik - arabaW - 4;
            }
        }

        seritOffset = (seritOffset + hiz) % 40;

        int aktifSayisi = 0;
        int enYukariY = h;
        for (int i = 0; i < MAX_ENGEL; i++) {
            if (engelAktif[i]) {
                aktifSayisi++;
                engelY[i] += hiz;
                if (engelY[i] < enYukariY) enYukariY = engelY[i];

                // Çarpışma kontrolü (hafif toleranslı)
                if (arabaX + 3 < engelX[i] + arabaW - 3 &&
                    arabaX + arabaW - 3 > engelX[i] + 3 &&
                    arabaY + 3 < engelY[i] + arabaH - 3 &&
                    arabaY + arabaH - 3 > engelY[i] + 3) {
                    oyunBitti = true;
                    if (skor > rekor) rekor = skor;
                }

                if (engelY[i] > h) {
                    engelAktif[i] = false;
                    skor += 10;
                    hiz = 4 + (skor / 80);
                    if (hiz > 11) hiz = 11;
                }
            }
        }

        // Yeni engel üret
        if (aktifSayisi < 3 && enYukariY > 95) {
            for (int i = 0; i < MAX_ENGEL; i++) {
                if (!engelAktif[i]) {
                    yeniEngel(i, -arabaH - 10);
                    break;
                }
            }
        }
    }

    private void arabaCiz(Graphics g, int x, int y, int govdeRenk, boolean oyuncuMu) {
        // Tekerlekler
        g.setColor(0x111111);
        g.fillRect(x - 2, y + 6, 3, 8);
        g.fillRect(x + arabaW - 1, y + 6, 3, 8);
        g.fillRect(x - 2, y + arabaH - 14, 3, 8);
        g.fillRect(x + arabaW - 1, y + arabaH - 14, 3, 8);

        // Gövde
        g.setColor(govdeRenk);
        g.fillRoundRect(x, y, arabaW, arabaH, 6, 6);

        // Ön / Arka cam
        g.setColor(0x223344);
        g.fillRect(x + 4, y + 9, arabaW - 8, 9);
        g.fillRect(x + 5, y + arabaH - 13, arabaW - 10, 6);

        // Farlar
        g.setColor(oyuncuMu ? 0xFFFF99 : 0xFF3333);
        int farY = oyuncuMu ? y + 1 : y + arabaH - 3;
        g.fillRect(x + 3, farY, 5, 2);
        g.fillRect(x + arabaW - 8, farY, 5, 2);
    }

    private void ciz(Graphics g) {
        // Çimen
        g.setColor(0x226622);
        g.fillRect(0, 0, w, h);

        // Asfalt
        g.setColor(0x333333);
        g.fillRect(yolSol, 0, yolGenislik, h);

        // Yol kenar çizgileri
        g.setColor(0xFFFFFF);
        g.fillRect(yolSol, 0, 3, h);
        g.fillRect(yolSol + yolGenislik - 3, 0, 3, h);

        // Kesikli şerit çizgileri
        int s1 = yolSol + yolGenislik / 3;
        int s2 = yolSol + (yolGenislik * 2) / 3;
        for (int y = -40 + seritOffset; y < h; y += 40) {
            g.fillRect(s1 - 1, y, 2, 20);
            g.fillRect(s2 - 1, y, 2, 20);
        }

        // Engeller ve oyuncu
        for (int i = 0; i < MAX_ENGEL; i++) {
            if (engelAktif[i]) {
                arabaCiz(g, engelX[i], engelY[i], engelRenk[i], false);
            }
        }
        arabaCiz(g, arabaX, arabaY, 0xEE2222, true);

        // Üst bilgi çubuğu
        g.setColor(0x000000);
        g.fillRect(0, 0, w, 20);
        g.setColor(0xFFFFFF);
        g.setFont(kucukFont);
        g.drawString("SKOR: " + skor, 6, 3, Graphics.TOP | Graphics.LEFT);
        g.drawString("REKOR: " + rekor, w - 6, 3, Graphics.TOP | Graphics.RIGHT);

        if (baslangicEkrani) {
            g.setColor(0x000000);
            g.fillRect(20, h / 2 - 36, w - 40, 72);
            g.setColor(0xFFFFFF);
            g.drawRect(20, h / 2 - 36, w - 40, 72);
            g.setFont(buyukFont);
            g.drawString("ARABA OYUNU", w / 2, h / 2 - 24, Graphics.TOP | Graphics.HCENTER);
            g.setFont(kucukFont);
            g.drawString("Baslamak icin 5 / OK", w / 2, h / 2 + 8, Graphics.TOP | Graphics.HCENTER);
        } else if (oyunBitti) {
            g.setColor(0x000000);
            g.fillRect(20, h / 2 - 40, w - 40, 80);
            g.setColor(0xFF4444);
            g.drawRect(20, h / 2 - 40, w - 40, 80);
            g.setFont(buyukFont);
            g.drawString("CARPTIN!", w / 2, h / 2 - 28, Graphics.TOP | Graphics.HCENTER);
            g.setColor(0xFFFFFF);
            g.setFont(kucukFont);
            g.drawString("Skor: " + skor, w / 2, h / 2 - 4, Graphics.TOP | Graphics.HCENTER);
            g.drawString("Tekrar: 5 / OK", w / 2, h / 2 + 16, Graphics.TOP | Graphics.HCENTER);
        }
    }
}
