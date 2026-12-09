# S79 durum (7 Aralık 2026)

- S78 APK'sı (temiz sürüm) doğrulandı: 7 Aralık altında 22 hareket, Son Günler 24, Kaydedilenler 8; liste açılışı ~6 sn (önceden 38-42 sn).
- Kalan ~6.5 sn dağılımı (S77 ölçümü): dash 2.6, filt 1.8, kartlar ~2.1. `matchesTargetMode` hafif (metin birleştirip contains), paylaştırmak sayıları kaydırabilir, yapılmadı.
- S79 (`b513c3e` CareerPerf.kt, `f44f2fb` işaretler; dal `is/nitelik-yas-iptal`): GEÇİCİ ince ölçüm. `CareerPerf.mark` ile aşama süreleri Toast'ta: pre, merge, rich, filtRich, buckets, urgent, today, classify, cityFilt, sector, sort, cards (ms). İş bitince CareerPerf.kt ve 13 işaret satırı kaldırılacak.
- Olay: Termux deposu `~/Jarvis` başka bir oturum tarafından `is/aries-media-policy` dalına geçirilmişti (medya politikası, PR #105 ile `is/nitelik-yas-iptal`'e birleşti). S79 commit'i yanlış dalda yapıldı, rebase ile doğru tabana oturtulup `HEAD:is/nitelik-yas-iptal` olarak gönderildi. Aynı klasörde ikinci bir işlem çalıştırılmamalı.
- Sıradaki: derle, uygulamayı kapatıp aç, Toast'taki aşama sürelerini yaz; en büyük aşama düzeltilecek.
