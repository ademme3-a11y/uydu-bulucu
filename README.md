# Uydu Bulucu

Çanak anten ayarı için Android uygulaması. Konumunuza göre seçilen uydunun azimut, elevasyon ve LNB eğim (skew) değerlerini hesaplar; telefonun yön sensörüyle canlı yönlendirme yapar.

## Özellikler

- GPS ile konum (veya elle enlem/boylam girişi)
- Uydu listesi (Türksat 42°D, 31°D, Hotbird 13°D, Astra 19.2°D, 23.5°D, 28.2°D ve diğerleri) ve özel boylam girişi
- Azimut (gerçek kuzey ve pusula için), elevasyon, skew
- Manyetik sapma düzeltmesi (`GeomagneticField`)
- Telefonun arka yüzünün baktığı yöne göre dönen pusula kadranı, "sağa/sola/yukarı/aşağı" yönlendirmesi
- Uydu ufkun altındaysa uyarı

## Nasıl kullanılır?

Telefonun **arka yüzünü** çanağın baktığı yöne doğrultun. Çanağın metal gövdesi pusulayı bozar; ölçümü çanaktan 1-2 m uzakta, aynı yöne bakarak yapın. Uygulama sinyal gücünü ölçemez; ince ayarı alıcının sinyal çubuğuna bakarak yapın.

## APK nasıl alınır?

Depoya her push'ta GitHub Actions APK derler. **Actions** sekmesi → son çalışma → **Artifacts** → `uydu-bulucu-debug-apk` dosyasını indirip telefona kurun (bilinmeyen kaynaklardan kuruluma izin gerekir).

Yerelde derlemek için Android Studio ile projeyi açmanız yeterli.

## Teknoloji

Kotlin, Jetpack Compose, Google Play Services Location, `TYPE_ROTATION_VECTOR` sensörü. minSdk 26.

## Yol haritası

- Kamera (AR) modu: görüntü üstünde uydu konumu
- Daha fazla uydu ve favoriler
