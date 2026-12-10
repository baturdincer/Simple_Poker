# <img src="docs/icon.png" alt="" width="40"> Simple Poker

SimplePoker 1.0'ın pixel-art görünümünü koruyan Texas Hold'em oyunu. Sen ve 3 bot aynı masada oynarsınız.
Kartlar pixel-art animasyonlarla dağıtılır ve açılır. Her hamlenin üstte animasyonlu bir zaman barı vardır.
Java 21 ve Swing kullanır, harici bağımlılığı yoktur.

![Pre-flop](docs/screenshots/preflop.png)

## Oyun

- **Kurallar:** No-limit Texas Hold'em, blind'lar 10/20.
  - Her oyuncuya 2 kapalı kart verilir. Masaya 3 kart flop, 1 kart turn ve 1 kart river açılır.
  - Dört bahis turu oynanır: pre-flop, flop, turn, river. Showdown'da 7 karttan en iyi 5'li el kazanır.
  - Düğme her elde saat yönünde ilerler.
    - Small blind düğmenin solundadır. Pre-flop'ta big blind'dan sonraki oyuncu başlar.
    - Flop'tan sonra düğmeden sonraki ilk oyuncu başlar.
    - İki kişi kalınca heads-up kuralları geçerlidir.
  - Kartlar düğmenin solundan başlayarak birer birer, iki tur halinde dağıtılır. Her sokaktan önce bir kart yakılır.
- **Aksiyonlar:** **Fold / Check / Call / Bet / Raise / All-in**.
  - Minimum raise kuralı uygulanır.
  - Tam raise sayılmayan kısa all-in, daha önce oynamış oyunculara yeniden raise hakkı vermez.
  - Karşılanmayan bahis geri verilir.
- **Yan potlar:** Farklı miktarlarla all-in olunca ana pot ve yan potlar ayrı ayrı hesaplanıp dağıtılır.
  - Eşit ellerde pot bölünür. Tek kalan fiş, düğmeden sonraki ilk kazanana verilir.
- **Bahis miktarı:** `-` / `+` bir big blind adımla değiştirir. `MIN`, `1/2 POT` ve `POT` hazır miktarlardır.

### Botlar

| Bot | Tarz | Davranış |
|---|---|---|
| Rocky | Tight | Az el oynar, blöfü nadirdir |
| Blaze | Aggressive | Sık bet ve raise yapar, daha çok blöf yapar |
| Lucky | Loose | Çok el oynar, kolay call verir |

- **Karar:** Her bot elinin kazanma olasılığını rakip sayısına göre Monte Carlo ile hesaplar (500 deneme).
  - Bu olasılığa biraz rastgele gürültü eklenir, sonra pot oranlarıyla karşılaştırılır.
  - Aynı durumda aynı bot her zaman aynı kararı vermez.
- **Blöf ve yavaş oynama:** Botlar ara sıra zayıf elle bet veya raise ile blöf yapar. Blöf oranı river'da artar, kalabalık potta azalır.
  - Bazen güçlü eli check ile saklarlar (slowplay).
  - Bazen şüpheyle call verirler (hero call).
  - Büyük bahislere karşı daha güçlü el ararlar.
- **Düşünme süresi:** Her bot hamlesini 0 ile 10 saniye arasında rastgele bir sürede yapar.
- **Fişler:** Bir bot batarsa sonraki elde kendiliğinden 1000 fiş alır.

### Zaman sınırı

- Her hamle için 10 saniye vardır.
- Masanın üstündeki pixel zaman barı kimin sırası olduğunu gösterir ve segment segment azalır.
  - Renk sarıdan turuncuya ve kırmızıya döner. Son 2 saniyede bar yanıp söner, yanında pixel kum saati durur.
- Süre biterse **TIME'S UP!** yazar. Check mümkünse otomatik check yapılır, değilse fold yapılır.

![Time's up](docs/screenshots/times-up.png)

### Animasyonlar

- **Dağıtma:** Kartlar desteden oyunculara pixel adımlarla zıplayarak uçar.
- **Açılma:** Kart kenarından daralıp genişleyerek 8 karede döner. Yere inerken etrafında pixel kıvılcımlar çıkar.
  - Flop'un 3 kartı sırayla açılır.
  - Sen kartlarını dağıtım biter bitmez görürsün. Botların kartları showdown'da açılır.
  - Herkes all-in olduysa eller river beklenmeden açılır.
- **Showdown:** Önce kartlar açılır, sonuç ondan sonra görünür.
  - Kazanan, kazanılan fişler ve log satırları kartlar açılana kadar gizli kalır.

![Flop](docs/screenshots/flop.png)

### Kazanan kombinasyon

- Showdown'da eli oluşturan kartlar yukarı kalkar ve altın sarısı pixel çerçeveyle vurgulanır. Diğer kartlar soluklaşır.
- Başlığın altında elin adı ve kartları küçük pixel kartlar olarak gösterilir.
- Bir oyuncunun kartlarına tıklayınca o oyuncunun kombinasyonu gösterilir.
- El adları açıklayıcıdır: "Pair of Aces", "Two Pair, Kings and Fives", "Full House, Kings over Fives", "Straight, Five High".
- Eşit kombinasyonlarda sonucu kicker belirlediyse o kart beyaz çerçeveyle hafifçe kaldırılır ve "King kicker" şeklinde yazılır.

| Showdown | Kicker |
|---|---|
| ![Showdown](docs/screenshots/showdown.png) | ![Kicker](docs/screenshots/kicker.png) |
| **Başka bir eli inceleme** | **Token ekranı** |
| ![Inspect](docs/screenshots/inspect-hand.png) | ![Token dialog](docs/screenshots/token-dialog.png) |

### Token ve yeni el

- **Token ekleme (simülasyon):** `+100`, `+500` veya `+ CUSTOM` ile istediğin an fiş eklenir.
  - El sürerken eklenen fişler el bitince bakiyeye geçer.
- **Yeni el:** `NEW HAND` uygulamayı kapatmadan yeni el dağıtır. Deste karılır, bakiyeler korunur.
  - Bakiyen 0 olunca token ekranı otomatik açılır.

## Derleme ve çalıştırma

JDK 21 veya üzeri gerekir. Komutları `Simple_Poker` klasöründe çalıştır.

```powershell
./build.ps1 -Run
```

```bash
./build.sh --run
```

Komut derler, testleri çalıştırır ve `build/SimplePoker.jar` dosyasını üretir.
- Jar'ı doğrudan da başlatabilirsin: `java -jar build/SimplePoker.jar`.
- `-SkipTests` / `--skip-tests` testleri atlar.

Görsel kontrol için oyun penceresi PNG olarak `build/snapshots/` altına kaydedilebilir. Animasyonların ortasındaki kareler de dahildir.

```bash
java -cp "build/classes;build/test-classes" simplepoker.ui.UiSnapshots build/snapshots
```

Linux ve macOS'ta sınıf yolu ayırıcısı olarak `:` kullan.

## Mimari

```
src/main/java/simplepoker
├── Main.java                 masayı kurar (sen + 3 bot), ilk eli dağıtır
├── model/   Card, Suit, Deck                         kart ve deste
├── eval/    HandEvaluator, HandResult, HandCategory  5-7 kart arası el değerlendirme + kombinasyon kartları
├── engine/  PokerTable, Player, LegalActions,        2-9 oyunculu Hold'em motoru: blind, 4 sokak, yan potlar,
│            HandOutcome, Showdown, Stage, ActionType  showdown, token kuyruğu
├── ai/      BotAi, Personality, EquityCalculator,    bot stratejisi (AiStrategy arayüzü)
│            AiStrategy, Decision
└── ui/      PokerFrame, TablePanel, ControlBar,      Swing çizimi ve animasyonlar; GameController motoru UI'a
             GameController, PixelButton, PixelArt,   bağlar: zaman sınırı, bot düşünme süresi, dağıtma ve
             TokenDialog, CardSprites, Theme, Scheduler  açılma zamanlaması
src/main/resources/Cards      1.0'ın orijinal 64×89 kart görselleri
src/test/java                 bağımlılıksız test koşucusu (AllTests)
```

- **Katmanlar:** Oyun mantığı (`engine`, `eval`, `model`) Swing'e bağlı değildir. UI motoru sadece `GameController` üzerinden kullanır.
- **Aşamalı motor:** Bahis turu kapanınca motor bir sonraki kartları kendisi açmaz, `dealNext()` çağrısını bekler.
  - Böylece controller önce animasyonları oynatır, sonra masayı ilerletir.
- **Zaman:** `GameController` saat ve zamanlayıcıyı dışarıdan alır.
  - Oyunda Swing zamanlayıcısı kullanılır. Testlerde sanal saat kullanılır, böylece 10 saniyelik süreler anında test edilir.
  - Pencere animasyonlar için saniyede ~30 kez yeniden çizilir.
- **Görünüm:** Renkler (`#3ED264` masa, sarı başlıklar, `#313131` / `#F65252` kart mürekkebi) ve Ink Free yazı tipi 1.0'dan alınmıştır.
  - Kartlar en yakın komşu ölçeklemeyle büyütülüp önbelleğe alınır: senin kartların 2 kat, botlarınki 1 kat.
  - Butonlar, paneller, fişler ve zaman barı aynı pixel ızgarasıyla çizilir.
- **Performans:** El değerlendirme tek bir `int` skor üretir.
  - Botların olasılık hesabı için nesne üretmeyen hızlı bir 7 kart yolu (`bestScore`) vardır.
  - Bir bot kararı birkaç milisaniye sürer.
- **Testler:** `AllTests` şunları kapsar:
  - 2.598.960 elin tamamı ve 20.000 rastgele 7 kartlık el (hızlı yol ile tam değerlendirme aynı sonucu vermeli).
  - Hold'em kuralları: pozisyonlar, dağıtım sırası, 4 sokak, min raise, kısa all-in, yan potlar, tek fişli bölünmüş pot, heads-up.
  - Fiş korunumu kontrolüyle 1.500 el, 4 botlu simülasyon.
  - Controller üzerinden:
    - Botların 0-10 saniyelik düşünme süreleri.
    - 10 saniyede otomatik check/fold.
    - Açılma sırası, gecikmeli sonuç.
    - Yeni el döngüsü ve 150 el.

1.0 sürümünün analizi ve bulunan hatalar için: [docs/RECOVERY_REPORT.md](docs/RECOVERY_REPORT.md).
