# MarketSayar 🛒

Kamerayı market raf etiketine tuttuğunuzda **ürün adını ve fiyatını otomatik okuyup sepete ekleyen** ve anlık toplam tutarı hesaplayan sade Android uygulaması.

## Özellikler
- **Otomatik ("Tak Tak") Kamera Tarama:** Google ML Kit (On-Device) ile tamamen çevrimdışı, hızlı raf etiketi okuma.
- **Türk Market Etiketlerine Özel Ayrıştırıcı:** Virgüllü fiyatları (`44,90 ₺`, `1.249,90 TL`) ve büyük lira + küçük kuruş düzenlerini tanır; birim fiyatları (`/kg`, `/lt`), tarihleri ve barkodları eler.
- **Çift Okuma Koruması:** Aynı etikete tutmaya devam ettiğinizde ürünü tekrar eklemez, yeni etikete geçtiğinizde anında okur.
- **Manuel Ekleme & Düzenleme:** Ürün adı ve fiyatı manuel eklenebilir, listedeki herhangi bir ürüne dokunarak fiyat/isim/adet düzenlenebilir.
- **Yerel Kayıt:** Telefon ekranı kilitlense veya uygulamadan çıksanız bile sepetiniz korunur.

## Kurulum (APK)
Telefonunuza doğrudan indirip kurmak için:
👉 **[MarketSayar-v1.0.0.apk İndir](https://github.com/alpermsencan/MarketSayar/raw/apk/MarketSayar-v1.0.0.apk)** (Android 7.0+)

## Derleme (Geliştiriciler İçin)
```bash
./gradlew assembleDebug
```
(Android Studio veya Gradle 8.8+, JDK 17+, Android SDK 35 ile derlenebilir.)
