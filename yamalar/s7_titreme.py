import sys
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
old = """            refreshExpandedExtras(currentExtraBody)
            body.addView(expandedBoxSlot)
            if (currentExtraBody.isBlank() && !ioExecutor.isShutdown) {
                runCatching {
                    ioExecutor.execute {
                        val storedBody = runCatching {
                            CareerLocalStore.getListingBodyText(applicationContext, hit.url, hit.title)
                        }.getOrNull().orEmpty()
                        if (storedBody.isNotBlank()) {
                            runOnUiThread {
                                if (!isFinishing && !isDestroyed && dlg.isShowing) {
                                    refreshExpandedExtras(storedBody)
                                }
                            }
                        }
                    }
                }
            }
"""
new = """            // S7: govde bossa uygunluk kutusunu bos govdeyle cizip sonra yeniden cizme (titreme); govde gelince bir kez ciz.
            val deferExpanded = currentExtraBody.isBlank() && !ioExecutor.isShutdown
            if (deferExpanded) {
                expandedBoxSlot.addView(label("Uygunluk hazırlanıyor…", 12f, false, muted), params(-1, -2, 0, 4, 0, 10))
            } else {
                refreshExpandedExtras(currentExtraBody)
            }
            body.addView(expandedBoxSlot)
            if (deferExpanded) {
                runCatching {
                    ioExecutor.execute {
                        val storedBody = runCatching {
                            CareerLocalStore.getListingBodyText(applicationContext, hit.url, hit.title)
                        }.getOrNull().orEmpty()
                        runOnUiThread {
                            if (!isFinishing && !isDestroyed && dlg.isShowing) {
                                refreshExpandedExtras(storedBody)
                            }
                        }
                    }
                }.onFailure { refreshExpandedExtras(currentExtraBody) }
            }
"""
n = s.count(old)
if n != 1:
    sys.exit("DURDU: parca %d kez bulundu (1 olmali). Dosya DEGISMEDI." % n)
open(p, "w", encoding="utf-8").write(s.replace(old, new))
print("TAMAM: S7 uygulandi")
