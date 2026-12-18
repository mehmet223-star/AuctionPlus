# Açık Artırma (Fabric, Minecraft 1.21.11)

Yayıncılar için istemci modu. Sohbetten teklifleri okur, sağ üstte panel gösterir.

## Derleme
1. JDK 21 kur.
2. Bu klasörde `gradle wrapper` çalıştır (Gradle kuruluysa), sonra `./gradlew build`.
   IntelliJ IDEA ile klasörü açarsan Gradle'ı kendisi kurar.
3. `build/libs/acik-artirma-1.0.0.jar` dosyasını `.minecraft/mods` içine at. Fabric API de mods içinde olmalı.

Sürüm numaraları (gradle.properties) hata verirse https://fabricmc.net/develop adresinden 1.21.11 için güncel değerleri al.

## Kullanım
- J tuşu: ayar menüsü (eşya, süre, minimum, worth, tema, başlat).
- /acik start, end, reset, esya (elindeki eşya), min 1k, worth 500k, sure 120, tema yilbasi
- /acik bid Steve 1.5m: elle teklif. /acik sil: son teklifi sil. /acik duyur: sonucu sohbete yaz.
- Sohbette "Steve: 1.5m", "<Steve> 1.5m" veya "Steve » bid 2m" biçimleri teklif sayılır.
  Sunucunun sohbet biçimi farklıysa AuctionMod.java içindeki CHAT_BID satırını değiştir.

## GitHub ile derleme
Depoyu GitHub'a yükleyince `.github/workflows/build.yml` her push'ta modu kendisi derler.
Jar dosyasını Actions sekmesinde, çalışan işin altındaki "Artifacts" bölümünden indirirsin.
`git tag v1.0.0 && git push --tags` yazarsan jar, Releases sayfasına da eklenir.
