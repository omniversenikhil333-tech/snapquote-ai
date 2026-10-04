package com.example.pdf

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.BuildConfig
import java.io.File

object PdfShareUtils {

    fun getFileUri(context: Context, file: File): Uri {
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, file)
    }

    fun buildShareIntent(uri: Uri, quoteLabel: String): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("", uri)
            putExtra(Intent.EXTRA_SUBJECT, "Estimate $quoteLabel")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun createShareChooserIntent(context: Context, file: File, quoteLabel: String): Intent {
        val uri = getFileUri(context, file)
        val shareIntent = buildShareIntent(uri, quoteLabel)
        return Intent.createChooser(shareIntent, "Share Quote PDF")
    }
}
