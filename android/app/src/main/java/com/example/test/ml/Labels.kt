package com.example.test.ml

import android.content.Context

object Labels {
    fun load(context: Context, assetPath: String = "labels.txt"): List<String> =
        context.assets.open(assetPath).bufferedReader().useLines { lines ->
            lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
        }
}
