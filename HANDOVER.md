# GlassX 交接


原生 Compose 客户端（`com.ctomall.glassx`），最新版本见下方交付物表（每次构建自动刷新），源码在本仓库 `glass-native/`，协议桥为同仓库 `glass-native/rustbridge`（`whatsbridge_rs`）。

## 交付物

<!-- install-info:start -->
| 项 | 值 |
|---|---|
| 安装包 | `dist/GlassX-arm64.apk` (15.3 MB, 手机用) |
| 备用包 | `dist/GlassX-universal.apk` (23.1 MB, 含 x86_64) |
| 版本 | `0.2.14` / versionCode `201132` |
| arm64 sha256 | `10590D686C8C4F63AE433C393F4CCFE68AE3C8DAA9EFCB6CD02F652192AAFF4C` |
| universal sha256 | `172AC95A67B38A9FEAFF8F69D0BB8CF5B60E09371C75A112CBB408E3D00BD6C6` |
| 签名证书 SHA-256 | `0CD2DA4346C970DF89045FE670366BDE2CEC683F32EF1D3B6D43843BD6719A02` |
| 在线版本 | https://github.com/ctomall/glass-chat-native/releases/tag/v0.2.14 |
| 生成时间 | 2026-12-05 22:21 |

<!-- install-info:end -->
## 一键命令

```powershell
# 构建（Rust 桥双 ABI + Gradle + dist）
.\tools\build-glassx.ps1 -VersionName <版本> -VersionCode <代码>

# 构建后立刻在模拟器冒烟（装包 + 等二维码 + UI 断言）
.\tools\build-glassx.ps1 -SkipRust -Smoke

# 构建并发布到 GitHub Release（应用内 OTA 数据源）
.\tools\build-glassx.ps1 -VersionName <版本> -VersionCode <代码> -Publish -Notes "更新说明"

# 模拟器联网中继（幂等，约 5 秒）
.\tools\emulator-relay.ps1            # 建立
.\tools\emulator-relay.ps1 -Status    # 查看
.\tools\emulator-relay.ps1 -Cleanup   # 清理
```

## 已验证（含证据）

| 项 | 证据 |
|---|---|
| Rust 桥双 ABI 编译 | `libwhatsbridge_rs.so` 15.7 MB（arm64）/ 18.1 MB（x86_64） |
| Gradle 打包 | `BUILD SUCCESSFUL`，arm64 15.3 MB / universal 23.1 MB |
| 单元测试 | 659 个用例全通过（修了一处品牌色断言） |
| 版本流水线 | 安装后 `versionName=0.2.3`、`versionCode=201022` |
| 关联页出码 | 日志 `Handshake complete (XX)` + `[DIAG] QR_ISSUED timeoutSecs=59` |
| 关联页 UI | 冒烟断言页签、手机号面板、刷新按钮均存在（截图 `.qa/smoke-latest.png`） |
| OTA 发布 | Release `v0.2.3` 两个资产，摘要与本地一致 |
| 应用内更新闭环 | 0.2.0 → 提示 0.2.2 → 下载 15.3 MB → 系统安装器 → `versionName=0.2.2` |
| 0.2.4 OTA 复验 | 0.2.3 → 提示 0.2.4 → 安装 → `versionName=0.2.4`（2026-12-05 17:45） |
| 冒烟进程/崩溃断言 | `pid alive` + `no fatal exceptions in logcat` |
| 冒烟哈希校验 | 设备 `sha256sum base.apk` 与本地构建一致，否则判失败 |
| universal 覆盖安装 | 0.2.6 起 universal 与 arm64 同 versionCode，实测可相互覆盖 |
| 一键流水线 | `build-glassx.ps1 -SkipRust -Smoke -Publish`：构建 → 刷新交接文档 → 冒烟 PASS → 发布 v0.2.8 |
| 发布资产冒烟 | 下载 v0.2.13 universal（sha256 `c7ea3b0d…`）在一次性 AVD 上装、启动、出码，PASS |
| 工具链编码 | 三个脚本均纯 ASCII（无 BOM），中文文案放在 `tools/handover-labels.json` 与 `tools/smoke-asserts.json` |
| 跨版本签名 | 0.2.0 与 0.2.3 证书指纹一致 |

## 未验证（只能真机做）

1. 扫码或手机号配对后进入会话列表
2. 发送文字、回执由 `✓` 变 `✓✓`
3. 图片/视频/语音收发
4. 设置页隐私开关生效（隐藏已读等）
5. 诊断日志面板在真机网络下的内容

按 `ACCEPTANCE.md` 逐项跑即可，出现问题时对照其「出问题时的自检」表。

## 已知问题

- **切换协议档案会角色冲突**：手改 `android_companion_mode.json` 而不清库，会报 `persisted role mismatch`，清 `files/wa_rust.db*` 可恢复（详见 `NOTES.md`）
- **更新检查静默失败**：GitHub 连不上时不给提示，不影响使用
- **release 构建不含移动伴侣档案**：上游刻意关闭（部分账号会被拒 error 516），默认 Web 档案
- **中继只支持 TLS**：移动伴侣走 Noise 直连 TCP，模拟器里无法通过 SNI 中继

## 待决策

1. 远端 `ctomall/glass-chat-native` 的 main 与本地是两条无共同祖先的历史；PR 无法创建。选项：A 强制覆盖 main / B 另建分支推快照 / C 只把远端当发布源
2. 更新安装是否改用 PackageInstaller Session API（少一次确认页）
3. 链接页是否加常驻诊断入口或超时兜底
4. 品牌色是否收敛为单一常量
5. 是否补 Compose UI 测试替代 uiautomator 断言
6. 是否加 CI（GitHub Actions 构建 + 模拟器冒烟）

## 仓库状态

- 父仓库 `F:\ai-ctomall`：工具脚本与旧 Java 客户端
- 原生仓库 `F:\ai-ctomall\glass-native`：分支 `glassx-build-fixes`，领先远端 main（远端只有 0.1.0 导出快照）
- 构建产物 `dist/` 与截图 `.qa/` 不入库
## 最终状态（第 40 轮，2026-12-05）

| 项 | 状态 |
|---|---|
| 发布版本 | `0.2.13`（GitHub Release，两个资产均通过上传后回验） |
| 发布资产冒烟 | 下载 v0.2.13 universal 在一次性 AVD 安装、启动、出码，PASS |
| 单元测试 | 125 个测试类、664 个用例全通过（含 5 个关联页 Compose UI 用例） |
| 一键流程 | `build-glassx.ps1 -SkipRust -Smoke -Publish`：构建 → 冒烟（一次性 AVD）→ 发布 → 下载回验 |
| 验证环境 | 冒烟默认用一次性 AVD `glassx-smoke`（端口 5556），跑完关闭；共享模拟器仅在人工排查时使用 |
| 文档 | 安装表由发布自动生成；阈值等数值在代码里命名，文档不重复写死 |
| 未验证 | 真机扫码后的会话列表、发送、媒体、设置 |

待决策项见 `DECISIONS.md`（远端历史、universal-only、PackageInstaller、自动重试、主题色联动、升级路径冒烟）。
## 发布流程的一条硬规则（2026-12-05）

只有本机 `-Publish` 能产出可安装的 Release：CI runner 没有 GlassX 签名密钥，`release.yml` 已改为仅手动触发。发布脚本在上传后会下载资产、比对 sha256 **并比对 APK 签名证书**，两者任一不符即失败。

远端 main 的历史对齐在 2026-12-05 完成，原 main 备份在分支 `legacy-0.1.0`。