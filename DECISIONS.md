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

## 4. 连接失败自动重试

当前断网 15 秒后提示用户「仍在连接」，需手动点刷新。可改成自动重试并显示「正在重试（2/3）」。

## 5. 品牌色收敛为单一常量 —— 已完成（0.2.9）

已新增 `GlassXBrand.Accent / AccentArgb`（`WuppTokens.kt`），主题、调色板与测试统一引用它。仍需你确认：散落在 35 处组件里的同色字面量是否也要一并替换（属于大范围 UI 改动）。

## 6. Compose UI 测试 —— 已完成（0.2.9 之后）

已新增 `LinkDeviceScreenUiTest`：4 个 Robolectric + Compose 用例（页签、手机号面板、慢连接提示、硬错误展示），跑在 JVM 上不需要模拟器。模拟器冒烟仍保留，覆盖真实进程与网络路径。

## 7. CI 构建与发布

把「构建 + 冒烟 + 发布」搬进 GitHub Actions（`reactivecircus/android-emulator-runner`），产物由 CI 生成，不依赖本机环境与本地代理端口。

## 8. 单条命令的边界

`build-glassx.ps1 -Smoke -Publish` 已串起构建 → 冒烟 → 发布。若希望「发布前必须冒烟通过」成为硬性约束（目前顺序已是先冒烟后发布），可再补一条校验：发布前检查 smoke 退出码即当前行为；也可以加 `-RequireSmoke` 强制要求。
