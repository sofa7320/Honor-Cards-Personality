package io.github.ohmynfccard.hook.oppo

import java.io.File

/** 判断本地文件是否存在 */
internal fun fileExists(path: String): Boolean = try {
    File(path).isFile
} catch (_: Throwable) {
    false
}

/** 读取卡扩展数据 Map 中的字符串值 */
internal fun extMapValue(card: Any, key: String): String? = try {
    val map = card.javaClass.methods
        .firstOrNull { it.name == "getCardExtDataMap" && it.parameterCount == 0 }
        ?.invoke(card) as? Map<*, *>
    map?.get(key)?.toString()
} catch (_: Throwable) {
    null
}

/** 优先调用 getter */
internal fun firstGetter(target: Any?, getterName: String): String? {
    target ?: return null
    return try {
        val method = target.javaClass.methods.firstOrNull {
            it.name == getterName && it.parameterCount == 0
        }
        val value = if (method != null) {
            method.invoke(target)
        } else {
            fieldByName(target, propertyName(getterName))?.get(target)
        }
        when (value) {
            null -> null
            is String -> value.trim().ifEmpty { null }
            is Number -> value.toString()
            else -> null
        }
    } catch (_: Throwable) {
        null
    }
}

/** getCardImg -> cardImg */
private fun propertyName(getterName: String): String =
    if (getterName.startsWith("get") && getterName.length > 3) {
        getterName[3].lowercaseChar() + getterName.substring(4)
    } else {
        getterName
    }

/** 沿继承链按字段名查找并设为可访问 */
internal fun fieldByName(target: Any, name: String): java.lang.reflect.Field? {
    var cls: Class<*>? = target.javaClass
    while (cls != null) {
        try {
            val field = cls.getDeclaredField(name)
            field.isAccessible = true
            return field
        } catch (_: Throwable) {
        }
        cls = cls.superclass
    }
    return null
}
