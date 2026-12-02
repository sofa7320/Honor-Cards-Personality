
---

## Round-37 设备验证与最终映射（module-dev，2026-12-02，Honor Magic 7 Pro / 11.0.4.300 / LSPosed）

构建：versionName **0.2.25**，`scripts/build.ps1 :app:assembleDebug`（工作树含 UI spinner 修复）。
实现：`HookSupport.kt` 增加 `WALLET_CLASS_ALIASES`（旧类名 → 11.0.4.300 别名），`findWalletMethod` 先按旧类名查找，
失败后按别名链查找；**方法选择始终由运行期签名 predicate（参数/返回类型）决定**，别名只提供候选类名，
不会跳过结构校验。设备日志逐条输出 `hook alias mapped: old -> new (method)`，便于回归核对。

### 最终映射（设备实测 hook 全部命中）

| 旧 (11.0.3.305) | 最终新 (11.0.4.300) | 设备日志证据 |
|---|---|---|
| `nn0#p(ImageView,String,Object,mh5)` | **`dn0#p(...,mi5)`** | `hook alias mapped: nn0 -> dn0 (p)` |
| `nh5#c(ImageView,Context,Object,int,Drawable,int,int,ZZ,u01,ZZ,dy7,Z)` | **`pi5#c(...)`**（非 `qi5#<init>`：qi5 是 14 参构造器包装，真正实现 14 参 `c` 在 pi5；15 参方法为 `pi5#d`） | `hook alias mapped: nh5 -> pi5 (c)`；`nh5#c SUBSTITUTED card=transit:... v=21 view=iv_icon/iv_card_img` |
| `mv1#a(Object)Object` / `mv1#c(ImageView,Object)` | **`kv1#a` / `kv1#c`** | `mv1 -> kv1 (a)` / `mv1 -> kv1 (c)` |
| `hv1#a(String)Bitmap` | **`gv1#a`** | `hv1 -> gv1 (a)` |
| `z79#d(SwipeCardStackView$m,I,Z,Z)` / `z79#f(CopyOnWriteArrayList)` | **`b99#d` / `b99#f`** | `z79 -> b99 (d)/(f)` |
| `la8#a(Context,Object,View,int)` | **`rb8#a`** | `la8 -> rb8 (a)` |
| `ia8#setNewData(List)` | **`ob8#setNewData`** | `ia8 -> ob8 (setNewData)` |
| `to6#B(yn0,Object)` | **`op6#B(on0,Object)`** | `to6 -> op6 (B)`；运行时 `to6#B card=transit:...` |
| `pi3#c(ImageView,EBikeKeyBean,Context,Z,u01,Z,I)` | **`jj3#c`** | `pi3 -> jj3 (c)` |
| `v8a#l` / `ml1#l` / `hp1#l`（detail adapter） | **`x9a#l` / `il1#l` / `ep1#l`** | 三条 alias 日志 + `hooked ... (detail adapter)` |
| `ff0#u(dib$a,I)` / `rc3#u(dib$a,I)` | **`ld3#u` / `ye0#u`**（两者方法集相同、静态无法唯一区分；实现为 **两个类都 hook**：ff0→ld3、rc3→ye0，另 `jg#u` 仍存在并 hook，覆盖所有候选） | `ff0 -> ld3 (u)` / `rc3 -> ye0 (u)` / `jg#u signature` |
| `xi#j(ImageView,AccessCard,Context,Integer,Z,u01,I)` | **`xi#j` 不变**（`e11`→`u01`） | `xi#j signature: ... u01 ...`；`xi#j access access:F621A1F3 faceId=81369 custom=true` |
| `AccessCard#getCardPicUrl` / `TransitCard#getFaceImage` / `BleDkBean#getImageSelected` | 不变 | `hooked ... (face source getter)`，URL 正常上报 |

### 设备验收（v0.2.25，11.0.4.300）

- 最新钱包进程（13:59 起）**无任何 `hook target not found` / `not found — dumping`**（仅历史旧版进程 13:48 有；13:59 安装后全部 alias 命中）。
- 替换链路实测：`nh5#c SUBSTITUTED` ×5（`iv_icon` / `iv_card_img` / `iv_traffic_card_bg`），`applied face` 日志出现；截图 `work/device/shots/v66_cards.png`、`v66_card_detail.png` 显示交通卡自定义卡面在卡包列表与详情页生效。
- 门禁卡：`xi#j access:F621A1F3 faceId=81369 custom=true` 命中并调度原图抓取；卡包列表门禁卡（充电桩卡）正常渲染（`v66_access_detail.png`）。
- 回归：交通卡/车钥匙卡片自定义卡面生效；卡片列表/详情/首页入口 hook 均命中；`panel` 未运行时 provider 不可达（既有 targetSdk 可见性限制），钱包使用本地缓存配置 + 磁盘缓存卡面仍完成替换（日志 `trying disk cache`）。
- 诊断：无 FATAL；`PROVIDER_FAIL` 为已知的 provider 可见性降级（缓存路径兜底），非 hook 失败。

### 后续（下次混淆改名兜底）

当前为“别名表 + 运行期签名 predicate”混合方案。下一步建议实现运行期 DEX 签名扫描（解析 wallet APK 的 `classes*.dex` 方法表按锚点方法集定位候选类），
彻底去掉别名表依赖；本次已保留完整离线分析脚本：`work/re/fingerprint_1104.py`、`work/re/detail_1104.py`、`work/re/spec_1104.py`。
