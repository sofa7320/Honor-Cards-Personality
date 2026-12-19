package com.cardpersonality.honor.ui

import com.cardpersonality.honor.ui.editor.EditorTarget

import com.cardpersonality.honor.data.CardInfo
import com.cardpersonality.honor.data.CardKey
import com.cardpersonality.honor.data.CardTypes

/** Miuix & COUI 共享的 EditorTarget */
internal fun CardInfo.toEditorTarget(fallbackWalletPackage: String?): EditorTarget =
    EditorTarget(
        key = key,
        title = name.ifBlank { CardTypes.displayName(type) },
        subtitle = subtitle.ifBlank { CardTypes.displayName(type) },
        appElementIds = appElementIds,
        walletPackage = walletPackage.takeIf { it.isNotBlank() } ?: fallbackWalletPackage,
        faceUrl = faceUrl,
    )

internal fun typeDefaultEditorTarget(type: String, walletPackage: String?): EditorTarget {
    val displayName = CardTypes.displayName(type)
    return EditorTarget(
        key = CardKey.typeDefault(type),
        title = displayName,
        subtitle = "默认卡面",
        walletPackage = walletPackage,
    )
}

internal fun sampleEditorTarget(): EditorTarget =
    EditorTarget(
        key = CardKey(CardTypes.TRANSIT, "sample"),
        title = "示例卡片",
        subtitle = "交通卡 用于预览编辑器效果",
    )
