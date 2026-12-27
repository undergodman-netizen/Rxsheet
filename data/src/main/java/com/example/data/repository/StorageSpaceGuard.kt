package com.example.data.repository

import android.os.StatFs
import java.io.File

/**
 * Verifies sufficient free internal storage before bulk-indexing the 250k+ Indian medicine database.
 */
internal object StorageSpaceGuard {

    private const val MIN_STORAGE_BYTES_FOR_BUNDLED = 140L * 1024L * 1024L

    fun hasEnoughStorage(dir: File?): Boolean {
        if (dir == null) return true
        return runCatching {
            StatFs(dir.absolutePath).availableBytes >= MIN_STORAGE_BYTES_FOR_BUNDLED
        }.getOrDefault(true)
    }
}
