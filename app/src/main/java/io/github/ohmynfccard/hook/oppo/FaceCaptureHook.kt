package io.github.ohmynfccard.hook.oppo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.View
import android.widget.ImageView
import io.github.ohmynfccard.hook.CardIdentity
import io.github.ohmynfccard.hook.FaceCapture
import io.github.ohmynfccard.hook.HLog
import io.github.ohmynfccard.hook.oppo.bridge.OppoBridge
import java.io.File

// ===== 卡面来源 =====

internal fun HookState.handleFaceSource(identity: CardIdentity, faceUrl: String) {
    val norm = normalizeUrl(faceUrl) ?: return
    // 钱包原生卡面发生变化或重置时，丢弃已经过期的原图快照
    val previous = lastFaceSource.put(identity.fileKey, norm)
    if (previous != null && previous != norm) {
        OppoBridge.invalidateOriginal(identity.type, identity.id)
        FaceCapture.invalidate(identity.type, identity.id)
    }
    if (!isHttpUrl(norm)) {
        worker.execute { readLocalFaceAndSend(identity, norm) }
    }
}

internal fun HookState.readLocalFaceAndSend(identity: CardIdentity, path: String) {
    try {
        if (!OppoBridge.originalNeeded(identity.type, identity.id)) return
        val file = File(path)
        if (!file.isFile) {
            bumpSource("none")
            return
        }
        val raw = file.readBytes()
        if (raw.isEmpty() || raw.size > MAX_LOCAL_BYTES) {
            bumpSource("none")
            return
        }
        val bytes = shrink(raw) ?: run {
            val bitmap = BitmapFactory.decodeFile(path) ?: return
            val out = encodeJpeg(bitmap, 85)
            bitmap.recycle()
            out
        }
        if (bytes == null || bytes.isEmpty()) {
            bumpSource("none")
            return
        }
        if (OppoBridge.saveOriginal(identity.type, identity.id, bytes)) {
            captureCount.incrementAndGet()
            bumpSource("file")
            OppoBridge.sendOriginal(identity.type, identity.id, bytes)
            OppoBridge.oplog("oppo", "local-file-captured", "${HLog.maskKey(identity.fileKey)} ${bytes.size}B")
        } else {
            bumpSource("none")
        }
    } catch (t: Throwable) {
        OppoBridge.oplog("oppo", "local-file-fail", t.javaClass.simpleName)
        bumpSource("none")
    }
}

/**
 * 从自绘容器 Fin* 或任意根 View 通过 draw(Canvas) 抓取当前渲染的卡面
 */
internal fun HookState.scheduleRootCapture(view: View?, identity: CardIdentity, source: String) {
    view ?: return
    try {
        if (!OppoBridge.originalNeeded(identity.type, identity.id) &&
            viewCapturedHash.containsKey(identity.fileKey)
        ) {
            return
        }
        reflectBitmapField(view)?.let { bmp ->
            persistViewCapture(identity, bmp, "$source-field")
            return
        }
        // 等后面的帧布局完成后再绘制根视图
        view.postDelayed({
            try {
                val w = view.width
                val h = view.height
                if (w <= 0 || h <= 0 || !view.isAttachedToWindow) {
                    val miss = rootCaptureMiss.incrementAndGet()
                    if (miss <= MAX_URL_LOGS) {
                        OppoBridge.oplog("oppo", "capture-root-miss", "${HLog.maskKey(identity.fileKey)} w=$w h=$h")
                    }
                } else {
                    val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(bitmap)
                    view.draw(canvas)
                    persistViewCapture(identity, bitmap, source)
                }
            } catch (t: Throwable) {
                val miss = rootCaptureMiss.incrementAndGet()
                if (miss <= MAX_URL_LOGS) {
                    OppoBridge.oplog("oppo", "capture-root-miss", "${HLog.maskKey(identity.fileKey)} ${t.javaClass.simpleName}")
                }
            }
        }, 48L)
    } catch (t: Throwable) {
        OppoBridge.oplog("oppo", "capture-root-miss", t.javaClass.simpleName)
    }
}

/** 在自绘容器的类层级中查找 android.graphics.Bitmap 字段 */
private fun reflectBitmapField(view: View): Bitmap? {
    return try {
        var cls: Class<*>? = view.javaClass
        var depth = 0
        while (cls != null && depth < 8) {
            for (field in cls.declaredFields) {
                if (field.type != Bitmap::class.java) continue
                field.isAccessible = true
                val value = field.get(view) as? Bitmap ?: continue
                if (!value.isRecycled && value.width > 0 && value.height > 0) return value
            }
            cls = cls.superclass
            depth++
        }
        null
    } catch (_: Throwable) {
        null
    }
}

internal fun HookState.scheduleViewFaceCapture(view: ImageView?, identity: CardIdentity, source: String) {
    view ?: return
    try {
        if (!OppoBridge.originalNeeded(identity.type, identity.id) &&
            viewCapturedHash.containsKey(identity.fileKey)
        ) {
            return
        }
        viewCaptureAttempts.incrementAndGet()
        val listener = object : android.view.ViewTreeObserver.OnPreDrawListener {
            private var frames = 0
            override fun onPreDraw(): Boolean {
                frames++
                if (frames > 40 || !view.isAttachedToWindow) {
                    remove()
                    return true
                }
                val drawable = view.drawable ?: return true
                val hash = System.identityHashCode(drawable)
                if (hash == viewCapturedHash[identity.fileKey]) return true
                view.post {
                    try {
                        val drawableNow = view.drawable ?: return@post
                        val bitmapNow = drawableToBitmapSafe(drawableNow) ?: return@post
                        remove()
                        persistViewCapture(identity, bitmapNow, source)
                    } catch (_: Throwable) {
                    }
                }
                return true
            }

            private fun remove() {
                try {
                    if (view.viewTreeObserver.isAlive) {
                        view.viewTreeObserver.removeOnPreDrawListener(this)
                    }
                } catch (_: Throwable) {
                }
            }
        }
        view.viewTreeObserver.addOnPreDrawListener(listener)
        if (viewCaptureAttempts.get() <= MAX_URL_LOGS) {
            OppoBridge.oplog("oppo", "capture-view-scheduled", "${HLog.maskKey(identity.fileKey)} src=$source")
        }
    } catch (t: Throwable) {
        OppoBridge.oplog("oppo", "capture-view-fail", t.javaClass.simpleName)
    }
}

internal fun HookState.persistViewCapture(identity: CardIdentity, bitmap: Bitmap, source: String) {
    try {
        val bytes = encodeJpeg(bitmap, 95) ?: encodeJpeg(bitmap, 85)
        val hash = System.identityHashCode(bitmap)
        viewCapturedHash[identity.fileKey] = hash
        if (bytes == null || bytes.isEmpty()) {
            bitmap.recycle()
            return
        }
        if (OppoBridge.saveOriginal(identity.type, identity.id, bytes)) {
            captureCount.incrementAndGet()
            bumpSource("bitmap")
            OppoBridge.sendOriginal(identity.type, identity.id, bytes)
            if (captureCount.get() <= MAX_URL_LOGS) {
                OppoBridge.oplog(
                    "oppo",
                    "capture-view-ok",
                    "${HLog.maskKey(identity.fileKey)} src=$source bytes=${bytes.size}",
                )
            }
        }
        bitmap.recycle()
    } catch (_: Throwable) {
        try {
            bitmap.recycle()
        } catch (_: Throwable) {
        }
    }
}

private fun drawableToBitmapSafe(drawable: android.graphics.drawable.Drawable): Bitmap? {
    return try {
        val w = drawable.intrinsicWidth
        val h = drawable.intrinsicHeight
        if (w <= 0 || h <= 0) return null
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bitmap
    } catch (_: Throwable) {
        null
    }
}

internal fun HookState.scheduleCapture(view: ImageView, identity: CardIdentity, source: String) {
    try {
        if (!OppoBridge.originalNeeded(identity.type, identity.id)) return
        FaceCapture.schedule(view, identity)
        captureCount.incrementAndGet()
        bumpSource("bitmap")
        if (captureCount.get() <= MAX_URL_LOGS) {
            OppoBridge.oplog("oppo", "capture-scheduled", "${HLog.maskKey(identity.fileKey)} src=$source")
        }
    } catch (t: Throwable) {
        OppoBridge.oplog("oppo", "capture-fail", t.javaClass.simpleName)
    }
}
