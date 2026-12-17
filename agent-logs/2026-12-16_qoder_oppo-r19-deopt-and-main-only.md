# 2026-12-16 · Qoder · r19：移植 oplus-card-customizer 已验证机制（反优化破 ART 内联 + 主进程独占上报）

## 1. 智能体身份
- **名称**：Qoder（Qoder Desktop 主智能体）
- **角色**：OPPO 侧 hook 真根因修复；按用户授权直接采用开源参考实现（GPL-3.0）

## 2. 工作时间
- 开始：2026-12-16 22:25（Asia/Shanghai，约）
- 结束：2026-12-16 22:40

## 3. 当前状态
**已完成（无 OPPO 实机，按约定免实机；荣耀设备无线 ADB 仍离线，未操作设备）**。
versionName `0.2.34` / versionCode `1` 未变；无 PR、无 gh Release。交付 **release 签名**包（§6）。

## 4. 背景与授权
- 用户反馈 r18 后三问题**仍未修复**（diagnostic_20261216-222347.txt：r18 已装、46 hooks、
  captureCount=4，但面板无 original-saved、4D05 仍默认名/无面、4D02 名字漂移）。
- 机主验证开源模块 **oplus-card-customizer**（<https://github.com/crrashh1542/oplus-card-customizer>）
  在其系统上无问题；用户已注明开源仓库并采用 GPL-3.0，明确授权「直接用」。
- 仓库副本：`work/re/oppo/oplus-card-customizer/`（gh api tarball；git clone 被网络重置两次）。
  其 `AGENTS.md §8 不可破坏的设定` 即本轮移植清单；根目录另有 owner 提供的参考签包
  `opcardcusatomizer-v1.0.0-signed.aPk`（仅参考，未安装）。

## 5. 真根因（r18 逻辑正确但喂不饱 / 被覆盖）

| # | 根因 | 证据 | 移植修复 |
| --- | --- | --- | --- |
| A | **ART 内联**：一行式 getter（EntranceCard.getLocalImgPath/getCardName、NfcCard.getCardImg、CNIV setImageUrl）被内联进调用方，hook 装 callee 对已编译调用方永不回调。参考模块用 DexKit 取调用方并 deoptimize（cap 400、数据层优先）；**我们此前完全没有**。机主设备上参考模块替我们反优化了 NfcCard/CNIV 调用方，但其 EntranceCard 目标仍 5.52 旧包名（5.53 落空）→ 门禁权威行观测逐卡缺失（4D01/4D04 偶合、4D02/4D05 永远缺失） | 参考 AGENTS.md §8.1 + 其 verbose「反优化数量达到上限 400」；我方诊断观测稀疏且逐卡不稳定 | `deoptimizeHookCallers()`：DexKit 2.3.0、worker 异步、`HookBridge.hookedExecutables`、数据层→CNIV→容器优先、cap 400、oplog `deopt`/`deopt-fail`；CNIV_NAMES +`a1/b1`（深层加载器，首参 String 过滤保留） |
| B | **子进程覆盖**：面板 reportCards 合并 name 无条件覆盖、faceUrl 非 null 即覆盖；`:temp/:plugin` 陈旧快照（联接为空）把主进程自定义本地路径覆盖回远程默认、权威名覆盖回默认名 | 4D02 名字两次诊断间 凯旋小区→家 漂移；4D05 恒「门禁卡5」；参考 AGENTS.md §8.3「主进程独占写」（实测 7 卡缩 1 卡） | `recordCard`/`sendAllDetected` 加 `isMainProcess` 门控；子进程保留 url→identity 映射/替换/心跳 |

r18 全部保留：EntranceCard aid 联接、cardType 路由映射+ebike 标记、死路径回退、MAX_LINE 2MB、
快照 shrink、dedupe-type。三个保守门控（DAO/ACTIVE_REFRESH/BRIGHTNESS_SYNC）**仍关闭**。

## 6. 改动清单与验证

| 文件 | 改动 |
| --- | --- |
| `hook/oppo/OppoFaceHookEngine.kt` | §5 移植；CNIV +a1/b1；MAX_DEOPTIMIZE=400；engineVersion **r19** |
| `hook/api/HookApi.kt` | HookBridge.hookedExecutables 记录成功 hook（三系共用，仅 OPPO 消费） |
| `app/build.gradle.kts` | +`org.luckypray:dexkit:2.3.0`（Apache-2.0，gh api 核实）；`ndk.abiFilters += arm64-v8a` |
| `repo/NOTICE.md` + 根 `NOTICE.md`/`LICENSE` | 根目录补 GPL-3.0 LICENSE 与 NOTICE（与镜像一致）；NOTICE 增 DexKit 行与「实现参考（含代码移植）」oplus-card-customizer GPL-3.0 行 |
| `work/re/oppo/OPPO-5.53.0-ADAPTATION.md` | §7 r19 根因/移植/合规/复测要点 |

- `scripts/build.ps1 -Tasks ":app:testDebugUnitTest :app:assembleDebug"` **BUILD SUCCESSFUL**；
  **42/42 单测**；debug 53,725,333 B；dex 含 r19/deopt/dexkit；native 仅 arm64
  （libdexkit.so + androidx.graphics.path）。
- release：`work/scripts/build_release.ps1` **BUILD SUCCESSFUL**；apksigner `CN=Card Personality`
  （sha256 6d98251b…，与官方 release 同证书）；badging versionCode 1 / versionName 0.2.34。
- 安全审查：反优化只读调用方列表+deoptimize（参考模块同操作，机主设备已长期验证）；
  主进程门控只减少上报不增写入；DexKit 仅解析钱包 APK 不写；未操作任何设备。
- 构建日志：`work/build-logs/qoder-oppo-r19.log`、`qoder-oppo-r19-release.log`。

## 7. 交付
- `dist/CardPersonality-v0.2.34-oppo-r19.apk` 与 `dist/药做卡面-v0.2.34-oppo-r19.apk`
  （34,816,503 B，release 签名，sha256 `e78399474b4ce0af9467d9aff60e55a65f1ebe8a79024e687586c987f376de07`）。
- 原产物 `app/build/outputs/apk/release/app-release.apk`。

## 8. 交接备注
1. **诊断特征 r19**：`engineVersion=r19`；oplog 新增 `deopt callers=N failed=M`（N>0 才说明内联已破）；
   随后 `model-hit` 应覆盖 5 张门禁的 EntranceCard#getLocalImgPath/getCardName；面板应出现
   `original-saved`；子进程心跳仍在但 cards=0（主进程独占上报）。
2. **若 deopt callers=0**：看 `deopt-fail`（DexKit native 加载/路径解析）；classLoaderName 的
   `zip file "…base.apk"` 解析是 DexKit 入口前提。
3. **若仍有个别卡缺观测**：cap 400 可能截断（参考模块同上限）；可提高 MAX_DEOPTIMIZE 或按
   model-hit 缺失类调整 deoptPriority。
4. 参考模块的 CNIV 名单含 5.52 的 f1（5.53 为 (II)V，被首参 String 过滤自动排除）——勿照搬全名单。
5. GPL-3.0 合规：移植代码头注已注明来源；NOTICE/LICENSE 根目录与 repo/ 镜像一致；
   应用内开源页署名条目（OpenSourceShared）为用户先前添加，保持不动。
6. 荣耀/小米链路除 HookBridge 记录列表（被动）外零行为改动；abiFilters arm64 对三系测试机均适用。
7. 三门控恢复顺序不变：先 OPPO 实机确认 r19 整页+卡面+名称+分类 → 再逐项恢复（主动刷新需防抖）。
