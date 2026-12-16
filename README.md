# TikNot Ortak — Android + iPhone Ortak Hatırlatma & Widget

Eşinle aynı listede birbirinize ve kendinize görev atayabileceğiniz, tamamen ücretsiz (Supabase + GitHub) ortak hatırlatma sistemi.

## İçindekiler
- `supabase/schema.sql` — Veritabanı tablosu ve oda bazlı güvenlik kuralı (RLS)
- `android/` — Android uygulaması (Jetpack Compose + Glance Ana Ekran Widget'ı + Room + WorkManager + Supabase Sync)
- `pwa/` — iPhone için Safari'den "Ana Ekrana Ekle" ile kurulan mobil web uygulaması
- `ios-widget/TikNotWidget.js` — iPhone ana ekranı için ücretsiz Scriptable widget kodu

---

## Adım 1: Ücretsiz Supabase Kurulumu (3 Dakika)
1. [supabase.com](https://supabase.com) üzerinden ücretsiz hesap aç ve yeni bir proje oluştur.
2. Sol menüden **SQL Editor → New Query** aç, `supabase/schema.sql` dosyasının içeriğini yapıştırıp **Run** butonuna bas.
3. Sol menüden **Project Settings → API** sayfasına git ve şu iki değeri kopyala:
   - **Project URL** (ör. `https://xxxxx.supabase.co`)
   - **anon / public key**
4. Kendiniz için tahmin edilmesi zor bir **Ortak Oda Kodu** belirleyin (ör. `evimiz-2026-x9k2`).

---

## Adım 2: Android APK Alma (GitHub Actions)
1. GitHub'da yeni bir repo oluştur (ör. `tiknot-ortak`) ve bu arşivin içindeki tüm klasörleri (`.github`, `android`, `pwa`, `supabase`, `ios-widget`) klasör yapısını koruyarak yükle.
2. **Actions** sekmesinde **Build TikNot Ortak APK** tamamlanınca alttaki **Artifacts** kısmından `TikNot-Ortak-debug-apk` dosyasını indirip Android telefonuna kur.
3. Uygulamayı aç, sağ üstteki **Ayarlar (dişli)** simgesinden `Supabase URL`, `Anon Key`, `Ortak Oda Kodu` gir ve rolünü **Kişi A** olarak kaydet.

---

## Adım 3: iPhone Uygulamasını (PWA) Yayınlama (Ücretsiz — GitHub Pages)
1. Aynı GitHub reposunda **Settings → Pages** menüsüne gir.
2. **Source** olarak `Deploy from a branch`, dal olarak `main` ve klasör olarak `/ (root)` seçip **Save** de.
3. 1 dakika sonra uygulaman şu adreste yayında olur:
   `https://KULLANICI_ADIN.github.io/REPO_ADIN/pwa/`
4. Eşin iPhone'da **Safari** ile bu adresi açsın, alttaki **Paylaş → Ana Ekrana Ekle** desin.
5. Uygulama ayarlarında aynı `Supabase URL`, `Anon Key`, `Ortak Oda Kodu` girip rolünü **Kişi B** seçsin (veya kendi telefonundaki **"Davet Linki Kopyala"** ile tek tıkla eşleştir).

---

## Adım 4: iPhone Ana Ekran Widget'ı (Scriptable — Ücretsiz)
1. Eşinin iPhone'una App Store'dan ücretsiz **Scriptable** uygulamasını indir.
2. Scriptable'da sağ üst **`+`** ile yeni betik aç, `ios-widget/TikNotWidget.js` içeriğini yapıştır.
3. En üstteki 4 satıra kendi `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `ROOM_CODE` ve `PWA_URL` bilgilerini yaz (`MY_ROLE = "B"` kalsın).
4. iPhone ana ekranına uzun bas → **`+`** → **Scriptable** (Orta boy widget) ekle → Widget'a uzun basıp **Widget'ı Düzenle** → **Script** olarak oluşturduğun betiği seç.
