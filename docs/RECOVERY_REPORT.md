# SimplePoker 1.0 — Derlenmiş Paket Analizi ve Kaynak Doğrulaması

Bu rapor, dağıtılan `SimplePoker` paketinin (jpackage ile hazırlanmış Windows uygulaması)
incelenmesini ve bu repodaki kaynak koduyla karşılaştırılmasını özetler.

## Paket yapısı

| Dosya | İçerik |
|---|---|
| `SimplePoker.exe` | jpackage'ın standart başlatıcısı; uygulama kodu içermez |
| `app/SimplePoker.cfg` | `app.mainclass=Main`, `jpackage.app-version=1.0` |
| `app/SimplePoker.jar` | 6 sınıf (default package) + 54 kart görseli (`Cards/*.png`) |
| `runtime/` | Gömülü Temurin JDK 21.0.13 imajı (152 MB) |

Jar manifest'i: `Main-Class: Main`, `Created-By: 21.0.13 (Eclipse Adoptium)`.
Tüm sınıflar class dosyası sürümü 65 (Java 21) ile derlenmiş. Obfuscation yok; satır numarası
tabloları var, yerel değişken tabloları yok.

## Kurtarma ve doğrulama

1. **Envanter:** REA `inspect_artifact` ile jar'ın envanteri çıkarıldı. 64 giriş var, bütünlük çelişkisi yok.
2. **Decompile:** Vineflower 1.12.0 ile yapıldı. Sonra yerel değişkenler adlandırıldı ve kontrol akışı
   orijinal biçime (erken `return`/`throw`) getirildi.
3. **Kurtarılan kodun doğrulanması:** Kurtarılan 6 sınıf `javac --release 21` ile derlendi. `javap -c -p -constants`
   çıktısı orijinal jar ile **birebir aynı**: komutlar, dallanma hedefleri, sabitler ve çözülmüş referanslar.
4. **Repo kaynağının doğrulanması:** Bu repodaki `src/*.java` (commit `275f0be`) aynı yöntemle derlendi.
   6 sınıfın 6'sı dağıtılan jar ile birebir aynı. `src/Cards/*.png` dosyaları da jar'daki görsellerle bayt bayt aynı.

Sonuç: repodaki kaynak, dağıtılan 1.0 sürümünün tam kaynağıdır. Sonraki geliştirmeler bu kaynak üzerine yapıldı.

## Orijinal mimari

```
Main ──> Gui (JFrame, paint) ──> Game ──> Deck ──> Card (görseli kendisi yükler)
                                   └────> Hand ×7 (player1hand, player2hand, krupiye, p1f, p2f, tie)
```

- **Kurulum:** Yapıcı içinde tek el oynanır. Desteden oyunculara 3'er kart dağıtılır, sadece 2'si kullanılır; krupiyeye 3 kart.
  Her oyuncunun 5 kartlık eli = kendi 2 kartı + krupiyenin 3 kartı.
- **El değerlendirme:** Her kategori için ayrı metot var (`royalFlush` … `highcard`). Her metot eli sıralayıp sabit indekslerle
  desen arıyor, ~40 alanda ara değer tutuyor ve elle yazılmış tie-break zincirleri kullanıyor. As `1` olarak saklanıyor.
- **UI:** `Gui.paint` her çizimde `wincheck()` metnini ve 7 kartı çiziyor. Yeni el için uygulamanın yeniden başlatılması gerekiyor.
- **Görseller:** Kartlar 64×89 piksel, 2 renkli pixel-art (`#FFFFFF`, `#313131`, `#F65252`). Masa zemini `#3ED264`,
  yazılar sarı "Ink Free" kalın. Kart arkaları (`backR`, `backB`) pakette var ama kullanılmıyor.

## 1.0 sürümünde tespit edilen hatalar

Her hata, kurtarılan kod ve orijinal jar üzerinde aynı test elleriyle tekrar üretildi.

| # | Yer | Sorun | Örnek |
|---|---|---|---|
| 1 | `fullhouse()` | Kartlar `getValue()` yerine `==` ile, yani nesne olarak karşılaştırılıyor | K-K-K-5-5 full house hiç tanınmıyor |
| 2 | `threeoak()` | Oyuncu 2'nin üçlü değeri `p1f`'den okunuyor | 5-5-5 vs Q-Q-Q → "Player 1 wins" |
| 3 | `twopair()` | Oyuncu 2 için bir desen dalı kopyalanmış | P2'nin 4-4-7-9-9 eli tanınmıyor |
| 4 | `straight()` | Tie-break sadece son karta bakıyor; A-2-3-4-5 tanınmıyor | A-10-J-Q-K vs 9-K → "tie wins" |
| 5 | Tüm tie-break'ler | As'ı yükseltmek için yazılan `== 1` kontrolleri tutarsız | A-A-K-K vs A-A-Q-Q → P2 kazanıyor |
| 6 | `wincheck()` | Beraberlikte `tie` elinin adı yazılıyor | "tie wins" |

Bu hatalar `refactor` commit'inde yazılan yeni `HandEvaluator` ile giderildi. Değerlendirici, 52 kartla oluşabilecek
2.598.960 elin tamamında her kategorinin sayısını ve 7.462 farklı el gücünü doğru üretiyor.
