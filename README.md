# WebHub (Minecraft 26.3 + Android overlay)

Dari dalam Minecraft (Zalith), tekan tombol -> muncul browser mengambang
(YouTube Music, Spotify, Pinterest, atau situs apa saja) di atas game.

Dua bagian:

1. `mod/`     Mod Fabric untuk Minecraft 26.3 (menu + keybind, kirim perintah ke localhost).
2. `android/` Aplikasi pendamping: jendela WebView mengambang + server lokal (127.0.0.1:8766).

## Build (tanpa PC, lewat GitHub Actions)

1. Buat repo GitHub baru, upload seluruh isi folder ini.
2. Tab **Actions** -> workflow **build** -> tunggu hijau.
3. Unduh artifact `webhub-mod-jar` (file .jar) dan `webhub-overlay-apk` (file .apk).

Build lokal: `cd mod && gradle build` (JDK 25, Gradle 9.7.1) dan
`cd android && gradle assembleDebug` (JDK 17+, Android SDK).

## Pasang

1. Pasang APK, buka **WebHub Overlay**.
2. Tombol 1: izinkan "tampil di atas aplikasi lain". Tombol 2: mulai layanan.
3. Tombol "Tes": harus muncul jendela YouTube Music. Kalau ini gagal, masalahnya di app, bukan di mod.
4. Di Zalith: profil Fabric Loader >= 0.19.5, Minecraft 26.3, taruh Fabric API (0.165.x+26.3) dan
   `webhub-bridge-0.1.0.jar` di folder `mods`.
5. Di editor kontrol Zalith, petakan tombol layar ke **B** (menu WebHub) dan **N** (tampil/sembunyi).

## Cara pakai

- **B**: menu (YouTube Music, Spotify, Pinterest, Browser, ganti mode, sembunyikan).
- **N**: tampil/sembunyi overlay terakhir.
- Bar overlay: `::` geser, `< > R` navigasi, kolom URL/cari, `PC` mode situs desktop,
  `MODE` ganti jendela/penuh/mini, `X` sembunyikan.
- Musik tetap jalan paling aman di mode **mini** (jendela tetap terlihat).

## Batasan yang sudah diketahui (belum diuji di perangkat)

- Kode mod ditulis dari dokumentasi Fabric 26.2/26.3; belum pernah di-compile terhadap Minecraft asli.
  Kalau build gagal, kirim log error-nya.
- Ini overlay Android, bukan render di dalam tekstur Minecraft. Overlay mengambil fokus sentuhan
  dan keyboard saat aktif; apakah Zalith menjeda game saat fokus hilang belum diketahui.
- Login Google di WebView sering diblokir -> YouTube Music mungkin hanya jalan tanpa login.
- Spotify Web (DRM) di WebView belum tentu bisa memutar; tombol Spotify memakai mode situs desktop.
- Menyembunyikan overlay (X / N) bisa menghentikan audio di sebagian perangkat. Pakai mode mini.
- Port 8766 hanya listen di loopback, tapi aplikasi lain di HP bisa mengirim perintah ke sana.
- Matikan optimasi baterai untuk WebHub Overlay supaya layanan tidak dimatikan sistem.
- Minecraft 26.2+ memakai Vulkan: HP harus mendukungnya agar game 26.3 bisa jalan sama sekali.

Kode di folder ini ditulis baru (lisensi MIT) dan tidak memakai kode LyricsZymu maupun WaylandCraft.
