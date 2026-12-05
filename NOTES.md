# GlassX 原生客户端：构建 / 模式 / 模拟器测试

## 一键构建

```powershell
# 完整（Rust 桥 + APK + dist 归档）
.\tools\build-glassx.ps1 -VersionName 0.2.2 -VersionCode 20101

# 只改界面（跳过 Rust）
.\tools\build-glassx.ps1 -SkipRust

# 顺带发布到 GitHub Release（应用内 OTA 使用）
.\tools\build-glassx.ps1 -VersionName 0.2.2 -VersionCode 20101 -Publish -Notes "更新说明"

# 构建后立刻在模拟器上冒烟（装包 + 等二维码 + UI 断言）
.\tools\build-glassx.ps1 -SkipRust -Smoke
```

产物：`dist/GlassX-arm64.apk`（手机）、`dist/GlassX-universal.apk`（模拟器）。`dist/` 不入库。

版本规则：`versionCode = WUPP_VERSION_CODE × 10 + ABI 偏移`（arm64 加 2）。**universal 包与 arm64 共用同一编号**，否则用 universal 覆盖 arm64 安装会被系统判定为降级而静默失败。

## 更新源（重要）

`app/build.gradle.kts` 会**优先使用 git 远端**推导 `GITHUB_REPO`，`gradle.properties` 的 `WUPP_GITHUB_REPO` 仅在探测不到时生效。当前探测结果：`ctomall/glass-chat-native`。

更新器行为（`WuppUpdater.kt`）：
- 版本号取自 release 的 **tag**（`v0.2.2` → `0.2.2`）
- 资产按 ABI 打分：优先 arm64，其次 universal；只查 `/releases/latest`

## 协议档案：Web 与移动伴侣

`rustbridge` 支持两种会话档案，由 `filesDir/android_companion_mode.json` 决定：

```json
{"enabled":true,"appVersion":[2,26,47,78],"osVersion":"15",
 "osBuildNumber":"AP4A.250105.002","manufacturer":"Google","device":"Pixel 8",
 "phoneId":"<uuid>"}
```

- 文件不存在或 `enabled:false` → **Web 档案**（默认，wss 到 web.whatsapp.com）
- `enabled:true` → **移动伴侣档案**（Noise 直连 `g.whatsapp.net:443|5222`），界面会出现「阅后即焚模式 · 扫码即关联为 Android 设备」

release 构建里 `ANDROID_COMPANION_MODE` 被刻意设为 `false`（上游注释：部分账号会被 WhatsApp 以 error 516 拒绝），只有 debug 构建默认开启。

## 模拟器测试链路

模拟器里的原生 socket 不走 Android 系统代理，因此需要一个本机隧道：

```powershell
# 1) 启动 SNI 中继（解析 TLS ClientHello 的 SNI，走 7897 代理 CONNECT）
node tools/sni-relay.mjs 9443 7897

# 2) 把模拟器 9443 反连到主机
adb reverse tcp:9443 tcp:9443

# 3) 把出站 443/5222 重定向到中继（需 adb root）
adb shell iptables -t nat -A OUTPUT -p tcp --dport 443  -j DNAT --to-destination 127.0.0.1:9443
adb shell iptables -t nat -A OUTPUT -p tcp --dport 5222 -j DNAT --to-destination 127.0.0.1:9443
```

**已知限制**：该中继只适用于 **TLS** 流量（Web 档案、GitHub API 等）。移动伴侣档案走的是 **Noise over raw TCP**，没有 ClientHello/SNI，中继无法判断目标，因此在模拟器里伴侣模式连不上。要测伴侣模式需要"固定目标"的中继（未实现）或真机。

## 已验证

| 项 | 证据 |
|---|---|
| Rust 桥两 ABI 编译 | `libwhatsbridge_rs.so` 15.7 / 18.1 MB |
| Gradle 打包 | `BUILD SUCCESSFUL`，arm64 15.3 MB / universal 23.1 MB |
| 版本流水线 | 安装后 `versionName=0.2.1`、`versionCode=201000` |
| Web 档案出码 | 日志 `Handshake complete (XX)` + `[DIAG] QR_ISSUED timeoutSecs=59` |
| OTA 发布 | Release `v0.2.2` 两资产，sha256 与本地一致 |
| 应用内更新 | 0.2.1 上弹出 `0.2.2 的更新内容` 与安装按钮 |
| OTA 闭环 | 0.2.0 → 提示 → 下载 15.3 MB → 系统安装器 → `versionName=0.2.2` |
| 伴侣模式开关 | 写入配置后日志 `INIT mode=NATIVE_MOBILE_COMPANION_XX`、界面出现"阅后即焚模式" |

## 未验证

- 真机扫码后的会话列表、发送、媒体、设置（需要有账号的机器）
- 更新「下载 → 安装」完整闭环（模拟器会因 ABI/签名环境差异而失败）
## 切换档案后的恢复（重要）

Web 档案与移动伴侣档案使用同一份 `files/wa_rust.db`，角色信息不同。**只改 `android_companion_mode.json` 而不清库**，下一次启动会报：

```
无法加载二维码
failed to build whatsapp bot: invalid mobile session configuration: persisted role mismatch
```

恢复方法（会丢失该设备上的登录态，需要重新扫码）：

```bash
adb shell am force-stop com.ctomall.glassx
adb shell rm -f /data/data/com.ctomall.glassx/files/wa_rust.db*
adb shell rm -f /data/data/com.ctomall.glassx/files/android_companion_mode.json
adb shell am start -n com.ctomall.glassx/com.wa.beastclient.MainActivity
```

实测清库后二维码立即恢复（截图 `.qa/gx-recovered.png`）。