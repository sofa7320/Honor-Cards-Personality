package io.github.ohmynfccard.hook.oppo.bridge

import io.github.ohmynfccard.hook.CardIdentity
import java.io.File

/**
 * 欧加系钱包侧回环桥
 *
 *   钱包  --HELLO/CARD/OPLOG/ORIGINAL-->  127.0.0.1:47131..47135（面板 PanelBridgeServer）
 *   钱包  <--CONFIG/PUT/DEL/REQ_ORIGINAL-- 面板
 *
 * 本地存储 /data/user/0/<walletPkg>/files/ohmynfccard/
 *     config.json      面板 CONFIG 载荷：version/cards/types/hidden/typeHidden
 *     faces/           <sha256(fileKey)>_v<version>.jpg -> 替换用的 file:// 来源
 *     originals/       <sha256(type:id)>.jpg            -> 当前卡面快照
 *
 */
object OppoBridge {
    const val BASE_PORT = 47131

    /** 解析得到的本地卡面 */
    data class Face(val fileKey: String, val version: Int, val file: File)

    fun start(walletPackage: String, stateSupplier: () -> String) {
        BridgeState.start(walletPackage, stateSupplier)
    }

    /** 收到面板 CONFIG 后刷新当前视图 */
    fun setConfigListener(listener: () -> Unit) {
        BridgeState.setConfigListener(listener)
    }

    /** socket 重连成功后回调 */
    fun setConnectedListener(listener: () -> Unit) {
        BridgeState.setConnectedListener(listener)
    }

    /** 应答面板 REQ_CARDS 的全量已检测卡片快照 */
    fun setCardSnapshotSupplier(supplier: () -> String) {
        BridgeState.setCardSnapshotSupplier(supplier)
    }

    /** 全量卡片快照是否已就绪 */
    fun setCardSnapshotReadySupplier(supplier: () -> Boolean) {
        BridgeState.setCardSnapshotReadySupplier(supplier)
    }

    fun setOriginalInvalidatedListener(listener: (String, String) -> Unit) {
        BridgeState.setOriginalInvalidatedListener(listener)
    }

    fun pendingCardCount(): Int = BridgeState.pendingCardCount()

    fun pendingOplogCount(): Int = BridgeState.pendingOplogCount()

    fun isConnected(): Boolean = BridgeState.isConnected()

    fun sendHello(reason: String) {
        BridgeState.sendHello(reason)
    }

    fun sendCard(cardJson: String) {
        BridgeState.sendCard(cardJson)
    }

    fun sendCards(jsonArray: String) {
        BridgeState.sendCards(jsonArray)
    }

    /** 发送带替换语义的全量卡片快照 */
    fun sendCardsFull(jsonArray: String) {
        BridgeState.sendCardsFull(jsonArray)
    }

    fun oplog(source: String, action: String, detail: String = "") {
        BridgeState.oplog(source, action, detail)
    }

    /** 自行采集的 LSPosed/模块日志快照 */
    fun sendLspLog(process: String, text: String) {
        BridgeState.sendLspLog(process, text)
    }

    fun sendOriginal(type: String, id: String, jpeg: ByteArray) {
        BridgeState.sendOriginal(type, id, jpeg)
    }

    /** 解析身份对应的本地卡面 */
    fun resolveFace(identity: CardIdentity): Face? = BridgeState.resolveFace(identity)

    /** 删除并使当前卡面快照失效 */
    fun invalidateOriginal(type: String, id: String) {
        BridgeState.invalidateOriginal(type, id)
    }

    /** 本模块给该卡片渲染的 file:// 路径 */
    fun faceUri(identity: CardIdentity): String? = BridgeState.faceUri(identity)

    /** 按原始来源 URL 精确查找 */
    fun resolveFaceByUrl(rawUrl: String?): Face? = BridgeState.resolveFaceByUrl(rawUrl)

    /** 钱包卡面服务端 PUT 路径 */
    fun storeFaceForUrl(rawUrl: String, bytes: ByteArray): Boolean =
        BridgeState.storeFaceForUrl(rawUrl, bytes)

    fun removeFaceForUrl(rawUrl: String) {
        BridgeState.removeFaceForUrl(rawUrl)
    }

    fun clearAllFaces() {
        BridgeState.clearAllFaces()
    }

    /** 面板下发配置中的隐藏钱包控件 id */
    fun hiddenElements(type: String, id: String): List<String> =
        BridgeState.hiddenElements(type, id)

    fun originalNeeded(type: String, id: String): Boolean = BridgeState.originalNeeded(type, id)

    fun saveOriginal(type: String, id: String, jpeg: ByteArray): Boolean =
        BridgeState.saveOriginal(type, id, jpeg)

    fun readLocalOriginal(type: String, id: String): ByteArray? =
        BridgeState.readLocalOriginal(type, id)
}
