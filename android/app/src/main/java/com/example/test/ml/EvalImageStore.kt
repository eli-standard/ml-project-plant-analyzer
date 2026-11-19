package com.example.test.ml

import android.content.Context
import java.io.File

enum class ImageSourceKind {
    DEVICE_PLANTEVAL,
    ASSETS
}

data class EvalImageRef(
    val displayName: String,
    val trueLabel: String?,
    val assetPath: String? = null,
    val filePath: String? = null
)

data class EvalImageInventory(
    val source: ImageSourceKind,
    val rootPath: String,
    val images: List<EvalImageRef>
)

/**
 * Prefers on-device PlantEval images (adb-pushed), falls back to bundled assets.
 *
 * Device path (no runtime permission needed):
 *   /sdcard/Android/data/com.example.test/files/PlantEval/<class_name>/image.jpg
 */
object EvalImageStore {
    const val PLANTEVAL_DIR = "PlantEval"

    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "bmp")

    fun plantEvalDir(context: Context): File =
        File(context.getExternalFilesDir(null), PLANTEVAL_DIR)

    fun listImages(context: Context, maxPerClass: Int = 0): EvalImageInventory {
        val deviceRoot = plantEvalDir(context)
        val deviceImages = scanClassFolders(deviceRoot, maxPerClass) { file, label ->
            EvalImageRef(
                displayName = "${file.parentFile?.name}/${file.name}",
                trueLabel = label,
                filePath = file.absolutePath
            )
        }
        if (deviceImages.isNotEmpty()) {
            return EvalImageInventory(
                source = ImageSourceKind.DEVICE_PLANTEVAL,
                rootPath = deviceRoot.absolutePath,
                images = deviceImages
            )
        }

        val assetImages = scanAssetClassFolders(context, "test_images", maxPerClass)
        return EvalImageInventory(
            source = ImageSourceKind.ASSETS,
            rootPath = "assets/test_images",
            images = assetImages
        )
    }

    private fun scanClassFolders(
        root: File,
        maxPerClass: Int,
        toRef: (File, String) -> EvalImageRef
    ): List<EvalImageRef> {
        if (!root.isDirectory) return emptyList()
        val out = mutableListOf<EvalImageRef>()
        root.listFiles()
            ?.filter { it.isDirectory }
            ?.sortedBy { it.name.lowercase() }
            ?.forEach { classDir ->
                val files = classDir.listFiles()
                    ?.filter { it.isFile && isImageFile(it.name) }
                    ?.sortedBy { it.name.lowercase() }
                    .orEmpty()
                val limited = if (maxPerClass > 0) files.take(maxPerClass) else files
                limited.forEach { file ->
                    out += toRef(file, classDir.name)
                }
            }
        return out
    }

    private fun scanAssetClassFolders(
        context: Context,
        root: String,
        maxPerClass: Int
    ): List<EvalImageRef> {
        val entries = context.assets.list(root)?.toList().orEmpty()
        val out = mutableListOf<EvalImageRef>()
        for (entry in entries.sortedBy { it.lowercase() }) {
            val childPath = "$root/$entry"
            val nested = context.assets.list(childPath)
            if (nested != null) {
                val files = nested.filter { isImageFile(it) }.sortedBy { it.lowercase() }
                val limited = if (maxPerClass > 0) files.take(maxPerClass) else files
                for (file in limited) {
                    out += EvalImageRef(
                        displayName = "$entry/$file",
                        trueLabel = entry,
                        assetPath = "$childPath/$file"
                    )
                }
            } else if (isImageFile(entry)) {
                out += EvalImageRef(
                    displayName = entry,
                    trueLabel = null,
                    assetPath = childPath
                )
            }
        }
        return out
    }

    private fun isImageFile(name: String): Boolean {
        val ext = name.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        return ext in imageExtensions
    }
}
