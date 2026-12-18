package com.cardpersonality.honor.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Opens an external URL with a consistent failure toast across both UI themes. */
internal fun Context.openExternalUrl(url: String) {
    try {
        startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (t: Throwable) {
        Toast.makeText(
            this,
            "无法打开链接：" + (t.message?.take(80) ?: t.javaClass.simpleName),
            Toast.LENGTH_LONG,
        ).show()
    }
}
