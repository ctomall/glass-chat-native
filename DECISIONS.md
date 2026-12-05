# 待决策清单

这些是开发过程中确认过、但需要你拍板才能动的改动。按影响面排序。

## 1. 远端历史如何对齐

`ctomall/glass-chat-native` 的 main 与本地是两条无共同祖先的历史，PR 无法创建（GitHub 报 "no history in common"）。

| 方案 | 后果 |
|---|---|
| A 本地强制覆盖 main | 一次大提交；之后 PR 流程恢复正常；会重写远端 2 个提交（内容已包含在本地） |
| B 远端另建分支推快照 | 不动历史，但 main 永远落后，PR 一直开不了 |
| C 只把远端当发布源 | 最省事，但违反仓库规则里的 must-PR |

## 2. 是否只发 universal 包

现在出两个包：arm64（15.3 MB）与 universal（23.1 MB）。若只发 universal：

- 优点：版本号逻辑、OTA 选包、覆盖安装全部简化，消除装错包的一整类问题
- 缺点：下载体积 +51%

## 3. 更新安装改用 PackageInstaller

现在走 `ACTION_VIEW` + FileProvider，会弹两次系统界面（授权页、确认页）。用 PackageInstaller Session API 只需一次确认，并能拿到安装结果回调。代价是要处理 `STATUS_PENDING_USER_ACTION` 与失败回滚。

## 4. 连接失败自动重试 —— 已完成（0.2.14）

已实现：超过 `LINK_SLOW_CONNECT_SECONDS` 仍未出码时自动重连，最多 `LINK_MAX_AUTO_RETRIES` 次；重试期间提示保持可见。两个 Compose UI 用例覆盖（会重试、到上限停止）。已合并到 main（PR #12）。

## 5. 品牌色收敛为单一常量 —— 已完成（0.2.9）

已新增 `GlassXBrand.Accent / AccentArgb`（`WuppTokens.kt`），主题、调色板与测试统一引用它。0.2.11 把照片编辑器、状态编辑/查看页、头像灯箱共 22 处换成常量；0.2.12 又把媒体查看器、外发媒体预览、相机、通话浮条与外观管理器共 14 处换完。现在除常量定义外，代码里不再出现品牌色的十六进制字面量。

## 6. Compose UI 测试 —— 已完成（0.2.9 之后）

已新增 `LinkDeviceScreenUiTest`：4 个 Robolectric + Compose 用例（页签、手机号面板、慢连接提示、硬错误展示），跑在 JVM 上不需要模拟器。模拟器冒烟仍保留，覆盖真实进程与网络路径。

## 7. CI —— 工作流已写好，等第 1 项解锁

`.github/workflows/glassx-ci.yml` 已提交：JVM 测试 + Rust 桥双 ABI + 未签名 release APK + 产物上传。实测远端 main **没有 `.github` 目录**（0.1.0 快照未包含），所以必须先解决第 1 项（历史对齐）才能让它在远端生效。

发布签名不在 CI 做：需要把 keystore 与密码配成仓库 secrets，这是敏感操作，等你明确同意再配。

## 8. 发布后回验 —— 已完成（0.2.10）

`-Publish` 现在会从 GitHub 把刚上传的两个 APK 下载回来逐个比对 sha256，不一致直接失败（实测输出 `verified`）。冒烟仍在发布之前执行，顺序为：构建 → 冒烟 → 发布 → 回验。
## 9. 验证环境策略（已定，供参考）

- `build-glassx.ps1 -Smoke` 默认使用一次性 AVD（`glassx-smoke`，端口 5556），跑完自动关闭
- 仅在人工排查时用 `-SmokeOnShared` 跑共享模拟器，因为**并行会话会抢前台或换掉应用**，断言结果不可信
- 交接文档的安装表只在 `-Publish` 时刷新，保证文档描述的就是已发布的产物
### CI 现状（2026-12-05）

- `GlassX CI` 已注册并在 PR 上运行：`JVM tests`（约 3~5 分钟，含 664 个用例与报告上传）
- 完整的 Rust + Gradle 构建只在 main 或手动触发时跑（冷缓存约 17 分钟，已加 `Swatinem/rust-cache`）
- 仓库原有的 `CI`/`release.yml` 也已恢复运行；**`release.yml` 的 tag 触发已关闭**：runner 没有 GlassX 签名密钥，会用 `CN=Wupp` 的证书重新签包，导致应用内更新无法覆盖安装
- 结论：**发布仍然只能在本机执行**（`build-glassx.ps1 -Publish`），并由脚本回验 sha256 与签名证书
### 升级路径冒烟（2026-12-05 完成）

`tools/smoke-upgrade.ps1`：在一次性 AVD 上装旧版（默认 v0.2.13）→ 等应用自己弹出更新 → 走系统安装器 → 校验版本号变化、签名证书仍是 GlassX、更新后能启动。

实测：

```
PASS: 0.2.13 -> 0.2.14, signed by GlassX
```

这条流程正好覆盖了本轮发现的资产被替换事故：如果 Release 上的包被换成别人签的，脚本会在签名校验处失败。