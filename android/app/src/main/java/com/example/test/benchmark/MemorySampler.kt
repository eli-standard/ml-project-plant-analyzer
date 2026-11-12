package com.example.test.benchmark

import android.os.Debug

data class MemorySample(
    val javaUsedMb: Double,
    val nativeHeapMb: Double,
    val totalPssMb: Double
)

object MemorySampler {
    fun sample(): MemorySample {
        val runtime = Runtime.getRuntime()
        val javaUsed = (runtime.totalMemory() - runtime.freeMemory()) / (1024.0 * 1024.0)
        val nativeHeap = Debug.getNativeHeapAllocatedSize() / (1024.0 * 1024.0)
        val memInfo = Debug.MemoryInfo()
        Debug.getMemoryInfo(memInfo)
        val pss = memInfo.totalPss / 1024.0
        return MemorySample(
            javaUsedMb = javaUsed,
            nativeHeapMb = nativeHeap,
            totalPssMb = pss
        )
    }
}
