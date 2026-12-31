# MarketSayar 🛒

Kamerayı market raf etiketine tuttuğunuzda **ürün adını ve fiyatını otomatik okuyup sepete ekleyen** ve anlık toplam tutarı hesaplayan sade Android uygulaması.

## Özellikler
- **Otomatik ("Tak Tak") Kamera Tarama:** Google ML Kit (On-Device) ile tamamen çevrimdışı, hızlı raf etiketi okuma.
- **Kiloluk Ürün Algılama & Hesaplama (v1.1.0):** Etikette `TL/KG`, `KG`, `KİLO` veya `KİLO FİYATI` gördüğünde otomatik olarak ağırlık (kg / gram) sorar, hızlı butonlarla (`250 g`, `500 g`, `1 kg` vb.) tutarı anında hesaplayıp sepete ekler.
- **Çoklu Sepet & Genel Toplam (v1.1.0):** Ayrı ayrı sepetler (`Sepet 1`, `Sepet 2`, ...) oluşturabilir, her sepetin kendi toplamını üstte, tüm sepetlerin **Genel Toplamı**nı altta görebilirsiniz.
- **Türk Market Etiketlerine Özel Ayrıştırıcı:** Virgüllü fiyatları (`44,90 ₺`, `1.249,90 TL`) ve büyük lira + küçük kuruş düzenlerini tanır; paketli ürünlerdeki birim fiyatlarını (`Birim Fiyatı`, `1 KG = ...`), tarihleri ve barkodları eler.
- **Manuel Ekleme & Düzenleme:** Ürün adı, fiyatı, adet veya kilosu manuel eklenebilir ve düzenlenebilir.
- **Yerel Kayıt:** Telefon ekranı kilitlense veya uygulamadan çıksanız bile tüm sepetleriniz korunur.

## Kurulum (APK)
Telefonunuza doğrudan indirip kurmak için:
👉 **[MarketSayar-v1.1.0.apk İndir](https://github.com/alpermsencan/MarketSayar/raw/apk/MarketSayar-v1.1.0.apk)** (Android 7.0+)

## Derleme (Geliştiriciler İçin)
```bash
gradle assembleDebug
```
(Android Studio veya Gradle 8.8+, JDK 17+, Android SDK 35 ile derlenebilir.)
