# ACCEPTANCE ROUND 37 — v66-final（0.2.25：荣耀钱包 11.0.4.300 适配 + spinner 尺寸恢复）

Artifact: `work\module\poc\card-personality-v66-final.apk`, 36,877,582 B, sha256 **8575F22EB40868842561A787CFD8CE461B35A8F87B49E5243723F779662271C9**（versionCode=1 / versionName=**0.2.25** / label 药做卡面）。
设备侧已安装 APK 的 SHA-256 复核 **= 8575F22E…（MATCH v66-final）**。
Device: Honor 192.168.31.10:5555，**钱包 11.0.4.300（versionCode 1110004300，targetSdk 33）**，LSPosed 2.2.2 / API 102（日志目录 `/data/adb/lspd/log/modules_*.log`）。
**过程约定**：本轮起所有 dump/截图/临时文件经 `adb exec-out` / `/data/local/tmp` 直写工作区，**不写 /sdcard**（末尾检查：`/sdcard` 无 `_` 残留、`/data/local/tmp` 无残留）。

## 1) 静态 — PASS
- aapt `versionCode=1/versionName=0.2.25/label 药做卡面`；API102-only（无 assets/xposed_init、10 dex、0 de.robv）
- dex（classes4）：`WALLET_CLASS_ALIASES`、`findWalletMethod`、**`hook alias mapped`**、`HookSupport`(15)、别名串 `nh5/mv1/z79/pi5/kv1/b99`、`xi#j`(10)、`SUBSTITUTED`
- UI 源码：`AboutScreen.kt` L347 `CircularProgressIndicator(size = 30.dp, strokeWidth = 2.5.dp)`；`HomeScreen.kt` L253 `size = 26.dp, strokeWidth = 2.dp`（刷新）、L467 `size = 30.dp, strokeWidth = 2.5.dp`（状态卡）
- 保留：`facesReadable`、`glowLayers`、`当前导出画质倍率过高`、`DeepSeek V4.1-Flash`、`导出诊断报告`、`致谢`

## 2) 钱包 11.0.4.300 适配 — PASS
### 2.1 LSPosed 日志（新钱包进程，14:xx，共 499 条 wallet 行）
| 指标 | v0.2.24 基线（13:4x） | **v0.2.25（14:xx）** |
|---|---|---|
| `hook target not found` | **16 个**（ff0#u/hp1#l/hv1#a/ia8#setNewData/la8#a/ml1#l/mv1#a/mv1#c/nh5#c/nn0#p/pi3#c/rc3#u/to6#B/v8a#l/z79#d/z79#f） | **0** ✓ |
| `hook alias mapped` | 0 | **48** ✓ |
| `SUBSTITUTED` | 0 | **15** ✓ |
| `applied face` | **0** | **2** ✓ |
| `xi#j access custom=true` | 5（旧签名） | **4**（新签名 `u01`）✓ |
| `installing wallet hooks` | 5 | 3 |
| `PROVIDER_FAIL` | 9 | 19（面板未运行/visibility 限制下的既有行为；钱包走本地缓存配置+磁盘缓存完成替换） |
- 别名映射样例（全量 16 组均命中）：`nn0→dn0 (p)`、`nh5→pi5 (c)`、`mv1→kv1 (a/c)`、`hv1→gv1 (a)`、`z79→b99 (d/f)`、`la8→rb8 (a)`、`ia8→ob8 (setNewData)`、`to6→op6 (B)`、`pi3→jj3 (c)`、`v8a→x9a (l)`、`ml1→il1 (l)`、`hp1→ep1 (l)`、`ff0→ld3 (u)`、`rc3→ye0 (u)`
- `SUBSTITUTED` 样例：`nh5#c SUBSTITUTED card=transit:… v=21 view=iv_icon / iv_card_img / iv_traffic_card_bg uri=content://com.cardpersonality.honor.face/card/cbcfbd…jpg?v=21`；`applied face transit:… v=21 to 1 view(s): iv_traffic_card_bg`
- 完整日志：`work/device/logs/r37_v66_lsposed_modules_final.log`（另存基线 `r37_v024_lsposed_modules_full.log`）

### 2.2 实际卡面替换（截图对比基线）
- **卡包列表**（`r37_v66_cardbag.png`）：交通卡=自定义动漫卡面、门禁卡=自定义照片、车钥匙=自定义日落图 → 全部替换；v0.2.24 基线（`r37_v024_transit_baseline.png`）为**原版橙色岭南通卡面**
- **交通卡详情**（`r37_v66_transit_detail.png`）：卡面=自定义动漫（基线原版橙卡）
- **门禁卡详情**（`r37_v66_access_detail.png`）：卡面=自定义照片；`xi#j` H5 hook 命中、`xi#j access access:F621A1F3 faceId=81369 custom=true` ✓；卡片信息/修改卡面/删除卡片 UI 正常 → **ACCESS 门禁卡可用**
- **车钥匙详情**（`r37_v66_carkey_detail.png`）：卡面=自定义日落图，已配对车型信息正常
- **面板上报**（`r37_v66_panel.png` + dump）：模块通信正常 / wallet 11.0.4.300 / v0.2.25；交通卡「已自定义」、门禁卡「已自定义」（卡片列表正常）
- 说明：本轮注入的 3 卡新配置（v5001）用于面板预检；钱包显示的是**此前保存的导出卡面**（模块以已保存导出文件替换，符合设计）；两者均为自定义面，替换链路成立

## 3) spinner（task-74）— PASS
About 页「导出诊断报告」加载态，设备端连续 12 帧 screencap（~150ms/帧），**同一滚动位置**同时取加载态 uiautomator dump（行卡片 [56,2275]-[1224,2579] 中心 y=2427；标题 2331–2405 + 副标题 2405–2523 中心 y=2427）：
- 圆弧像素并集/圆拟合：**外径 104–105 px = 29.7–30.0 dp**（density=3.5；目标 30dp≈105px ✓）
- 圆拟合圆心 **(1107.8, 2425.1)** → 相对行中心 y=2427 偏移 **−1.9 px（−0.54 dp）≈ 0** ✓
- 右缘 1159–1160 vs 行内容右缘 ~1161 → 无溢出、无裁剪
- Home 两处 spinner：源码 `size=26.dp/2dp`（刷新，按钮 bounds 168px 宽，26dp=91px 居中不溢出）与 `size=30.dp/2.5dp`（状态卡，30dp=105px 在行高 239px 内不溢出）；运行时为 <150ms 瞬时态未捕获（与 round-36 相同限制），以源码参数+几何为证
- 帧/截图：`r37_ss_1..12.png`、`ui_r37_ss_load.xml`、`r37_spin_1..12.png`

## 4) 回归 — PASS
| item | 结果 |
|---|---|
| 保存 3x | PASS — `render|timing ms=253`、导出 **std=73.56 非空白** |
| 大图导入 | PASS — 选图后 **1,423ms** 预览显示 |
| 预览拖动（sticker 配置） | PASS — tap→nextFrame **+9ms**；拖动 **40 帧 jank 2/40=5.00%**（p50 7/p90 11）、**40 帧 jank 2/40=5.00%**（p50 7/p90 10） |
| 返回转场 3 次 | PASS — 50–51 帧、jank 3.92–6.00%、p90 10–15ms |
| 2 次冷启动 | **PASS — 0 real ANR/FATAL**（wallet pid 6535/7736 存活） |
| 诊断 | PASS — 0.2.25 导出 `diagnostic_20261202-140738.txt`「应用版本：0.2.25」 |
| /sdcard | PASS — 无 `_` 残留；`/data/local/tmp` 无残留临时文件 |
| LSPosed | PASS — daemon 2.2.2 / API102 / modules 13 enabled 13 |

## 结论
**PASS**：
- ✅ 11.0.4.300 适配：新进程 **0 not-found**、48 次 alias 映射、15 次 `SUBSTITUTED`、2 次 `applied face`；交通卡/门禁卡/车钥匙在卡包列表+详情页均显示自定义卡面（对比基线原版卡面）；ACCESS 门禁卡详情可用、`xi#j custom=true`
- ✅ spinner 尺寸恢复：About 外径 **104–105px≈30dp**、圆心偏移 **−1.9px≈0**、右缘对齐无裁剪；Home 26/30dp 源码参数+几何不溢出
- ✅ 回归全 PASS（保存 std 73.56、导入 1.42s、拖动 jank 5.00%、返回 p90 ≤15ms、2 次冷启动 0 ANR、诊断 0.2.25）
- 限制：Home spinner 瞬时态未捕获（源码+几何为证据）；`PROVIDER_FAIL` 仍在（面板未运行时的既有 targetSdk/visibility 行为，钱包磁盘缓存路径已验证替换成功）；本轮新注入配置未保存导出（钱包显示此前已保存卡面，属设计）
