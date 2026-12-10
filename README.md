# Simple Poker

SimplePoker 1.0'ın pixel-art görünümünü koruyan, gerçek bahis mekanikleriyle oynanan heads-up (1'e 1) poker oyunu.
Rakip, elinin gücüne göre bahis yapan basit bir yapay zekâ. Java 21 ve Swing kullanır, harici bağımlılığı yoktur.

![Pre-flop](docs/screenshots/preflop.png)

## Oyun

- **Varyant:** 1.0 ile aynı. Her oyuncuya 2 kapalı kart verilir, masaya 3 ortak kart açılır. En iyi 5 kartlık el kazanır.
- **Bahis:** No-limit, blind'lar 10/20, düğme her elde yer değiştirir.
  - İki bahis turu var: pre-flop ve flop.
  - Aksiyonlar: **Fold / Check / Call / Bet / Raise / All-in**.
  - Minimum raise kuralı uygulanır. All-in durumunda karşılanmayan fazla bahis geri verilir.
  - Pot kazanana gider. Eşit ellerde pot bölünür ve tek kalan fiş düğmede olmayan oyuncuya verilir.
- **Bahis miktarı:** `-` / `+` bir big blind adımla değiştirir. `MIN`, `1/2 POT` ve `POT` hazır miktarlardır.
- **Rakip (Player 2):** Elinin kazanma olasılığını hesaplar.
  - Flop'ta 1.081 olası rakip eli tam olarak sayılır. Pre-flop'ta Monte Carlo tahmini kullanılır.
  - Bu olasılığı pot oranlarıyla karşılaştırır: güçlü elle bet/raise yapar, zayıf elle check/fold yapar.
  - Ara sıra blöf yapar ve sürpriz call verir.
- **Kazanan kombinasyon:** Showdown'da eli oluşturan kartlar 18 px yukarı kalkar ve altın sarısı pixel çerçeveyle vurgulanır. Diğer kartlar soluklaşır.
  - Başlığın altında elin adı ve kartları küçük pixel kartlar olarak gösterilir.
  - Bir oyuncunun kartlarına tıklayınca o oyuncunun kombinasyonu gösterilir.
  - El adları açıklayıcıdır: "Pair of Aces", "Two Pair, Kings and Fives", "Full House, Kings over Fives", "Straight, Five High".
  - Eşit kombinasyonlarda sonucu kicker belirlediyse o kart beyaz çerçeveyle hafifçe kaldırılır ve "King kicker" şeklinde yazılır.

![Kicker](docs/screenshots/kicker.png)
- **Token ekleme (simülasyon):** `+100`, `+500` veya `+ CUSTOM` ile istediğin an fiş eklenir.
  - El sürerken eklenen fişler el bitince bakiyeye geçer.
- **Yeni el:** `NEW HAND` uygulamayı kapatmadan yeni el dağıtır. Deste karılır, bakiyeler korunur.
  - Bakiyen 0 olunca token ekranı otomatik açılır.
  - Rakip batarsa kendiliğinden 1000 fiş alır.

| Showdown | Başka bir eli inceleme |
|---|---|
| ![Two pair](docs/screenshots/showdown-two-pair.png) | ![Inspect](docs/screenshots/inspect-hand.png) |
| **Fişler bitti** | **Token ekranı** |
| ![Out of chips](docs/screenshots/out-of-chips.png) | ![Token dialog](docs/screenshots/token-dialog.png) |

## Derleme ve çalıştırma

JDK 21 veya üzeri gerekir.

```powershell
./build.ps1 -Run
```

```bash
./build.sh --run
```

Komut derler, testleri çalıştırır ve `build/SimplePoker.jar` dosyasını üretir. Jar'ı doğrudan da başlatabilirsin: `java -jar build/SimplePoker.jar`.
`-SkipTests` / `--skip-tests` testleri atlar.

Görsel kontrol için oyun penceresi PNG olarak `build/snapshots/` altına kaydedilebilir:

```bash
java -cp "build/classes;build/test-classes" simplepoker.ui.UiSnapshots build/snapshots
```

Linux ve macOS'ta sınıf yolu ayırıcısı olarak `:` kullan.

## Mimari

```
src/main/java/simplepoker
├── Main.java                 pencereyi kurar, ilk eli dağıtır
├── model/   Card, Suit, Deck                         kart ve deste
├── eval/    HandEvaluator, HandResult, HandCategory  5 kartlık el değerlendirme + kombinasyon kartları
├── engine/  PokerTable, Player, LegalActions,        bahis motoru: blind, turlar, pot, showdown,
│            HandOutcome, Showdown, Stage, ActionType  bölünmüş pot, token kuyruğu
├── ai/      EquityAi, EquityCalculator, Decision     rakip stratejisi (AiStrategy arayüzü)
└── ui/      PokerFrame, TablePanel, ControlBar,      Swing çizimi; GameController motor ile UI'ı bağlar,
             GameController, PixelButton, PixelArt,   rakibin hamlesini Scheduler ile geciktirir
             TokenDialog, CardSprites, Theme, Scheduler
src/main/resources/Cards      1.0'ın orijinal 64×89 kart görselleri
src/test/java                 bağımlılıksız test koşucusu (AllTests)
```

- **Katmanlar:** Oyun mantığı (`engine`, `eval`, `model`) Swing'e bağlı değildir. UI motoru sadece `GameController` üzerinden kullanır.
- **Görünüm:** Renkler (`#3ED264` masa, sarı başlıklar, `#313131` / `#F65252` kart mürekkebi) ve Ink Free yazı tipi 1.0'dan alınmıştır.
  - Kartlar en yakın komşu ölçeklemeyle 2 kat büyütülüp önbelleğe alınır.
  - Butonlar, paneller ve fişler aynı pixel ızgarasıyla çizilir.
- **Performans:**
  - El değerlendirme, sıralanmış rank gruplarından tek bir `int` skor üretir. 1.0'daki ~40 ara alan ve elle yazılmış tie-break zincirleri kaldırılmıştır.
  - Sonuç her repaint'te yeniden hesaplanmaz, el bitince bir kez hesaplanır.
- **Testler:** `AllTests` şunları kapsar:
  - 2.598.960 elin tamamı.
  - Bahis kuralları: blind, min raise, all-in iadesi, bölünmüş pot, token kuyruğu.
  - Fiş korunumu kontrolüyle 3.000 el AI-AI simülasyonu.
  - Controller üzerinden 200 el ve yeni el döngüsü.

1.0 sürümünün analizi ve bulunan hatalar için: [docs/RECOVERY_REPORT.md](docs/RECOVERY_REPORT.md).
