# 药做卡面 ![当前版本](https://img.shields.io/github/v/release/sofa7320/oh-my-nfc-card?include_prereleases) ![开源协议](https://img.shields.io/github/license/sofa7320/oh-my-nfc-card) ![Build](https://github.com/sofa7320/oh-my-nfc-card/actions/workflows/build.yml/badge.svg)

一个具有**分享配置和高度自定义编辑功能**的 NFC 卡片卡面替换 LSPosed 模块！

## 已适配版本

| 厂商 | 包名 | 版本 | 状态 |
|---|---|---|---|
| 荣耀钱包 | `com.hihonor.wallet` | 11.0.4.300 | ✅ 卡面读取、替换、原图同步 |
| 欧加系钱包 | `com.finshell.wallet` | 5.52.0 ~ 5.53.0 | ✅ 卡面读取、替换 |
| 小米智能卡 | `com.miui.tsmclient` | 26.10.09.4.f | 🚧 适配中 |

本模块需设备 Android 版本为 13 及以上，LSPosed 的 libxposed API 版本为 101 及以上。

> [!IMPORTANT]
> 若你在使用未经适配的钱包版本，可能某些功能无法按预期运行，请谨慎使用

## 功能
- 卡片识别

  按照钱包 App 的能力，自动对交通卡、门禁卡、车钥匙等进行分类，并对符合条件的交通卡读取余额。

- 卡面编辑与替换

  本模块提供了丰富的卡面编辑功能，你可以通过自定义底图、添加文字与图片贴纸等操作对卡面进行定制化。本模块可实现作用域内钱包 NFC 卡片的卡面替换，且保存后回到钱包 App 内即时可生效，同时可以重置回到原始卡面。

- 卡面导出与分享

  通过将制作好的卡面进行导出，你可以轻易将卡面分享给他人或进行备份保存，或者导入他人完成的精致卡面。

## 食用方法
从 [Releases](https://github.com/sofa7320/oh-my-nfc-card/releases/latest) 下载模块并安装，然后在 LSPosed 管理器中进行勾选对应的模块作用域。启动模块 App 后再启动钱包应用，回到模块 App 内刷新，即可看到当前钱包内的 NFC 卡片。

若你是开发者，请准备 JDK 21 及以上版本和 Android SDK 37 编译本项目。

## 界面预览

<table>
  <tr>
    <td align="center"><sup>首页卡片列表</sup><br><img src=".github/images/home.webp" width="230" alt="首页"></td>
    <td align="center"><sup>卡面编辑 底图</sup><br><img src=".github/images/editor-base.webp" width="230" alt="卡面编辑 底图"></td>
    <td align="center"><sup>卡面编辑 贴纸</sup><br><img src=".github/images/editor-sticker.webp" width="230" alt="卡面编辑 贴纸"></td>
  </tr>
  <tr>
    <td align="center"><sup>卡面编辑 文本</sup><br><img src=".github/images/editor-text.webp" width="230" alt="卡面编辑 组件"></td>
    <td align="center"><sup>卡面导出与恢复</sup><br><img src=".github/images/editor-export.webp" width="230" alt="导出与恢复"></td>
    <td align="center"><sup>关于</sup><br><img src=".github/images/about.webp" width="230" alt="关于"></td>
  </tr>
</table>

## 开源致谢
- [LSPosed](https://github.com/LSPosed/LSPosed) by LSPosed
- [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix) by compose-miuix-ui
- [COUI](https://github.com/ItosEO/COUI-Kit) by ItosEO
- [卡面工坊](https://github.com/MiamBao/cardface-miuix) by MiamBao

## 其它

Licensed under [GNU General Public License v3.0](./LICENSE).

Copyright (C) sofa7320, crrashh1542 and contributors.
