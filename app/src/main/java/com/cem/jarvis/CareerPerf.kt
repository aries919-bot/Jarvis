package com.cem.jarvis

/** GECICI olcum yardimcisi (S-20). Is bitince silinecek. */
object CareerPerf {
    @Volatile var log: String = ""
    @Volatile private var last: Long = 0L

    fun start() {
        last = System.nanoTime()
        log = ""
    }

    /** Bir onceki isaretten bu yana gecen ms, [name] ile yazilir. */
    fun mark(name: String) {
        val now = System.nanoTime()
        log += "$name=${(now - last) / 1_000_000} "
        last = now
    }
}
