# 拾光题库 · 安卓离线版

把题库装进手机，离线刷题、智能组卷、错题分析。整个 App 是一个 WebView 壳，页面、脚本、样式全部内嵌在 APK 里，**不申请网络权限、不申请相机权限**，题库和练习记录只存在本机（IndexedDB）。

- 包名：`io.github.czhouan.shiguangtiku`
- 最低系统：Android 10（API 29）
- 当前版本：**v1.4.2**（versionCode 7）

## 下载与安装

1. 打开右侧 **Releases**，下载最新一版的 `shiguang-tiku-vX.Y.Z.apk`（v1.4.2 起固定签名；更早的版本文件名带 `-debug`）。
2. 手机上允许「安装未知来源应用」。
3. 安装后桌面图标是绿底白书 + 金星。

> **升级前务必先导出备份**：题库页 → 题库菜单 → 导出题库备份（JSON）。原因见下一节。

## 为什么新版本不能直接覆盖安装？

因为 **每个版本的签名证书都不一样**。Android 只允许「同一个包名 + 同一个签名」的 APK 互相覆盖升级，否则报 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`（安装失败，提示与已安装应用签名不一致），只能先卸载。

具体原因有两条：

### 1. CI 每次构建都生成一把新的调试钥匙（v1.4.0 → v1.4.1 就是这个问题）

工作流用的是 `gradle assembleDebug`，也就是**调试签名**。调试签名的密钥库在 `~/.android/debug.keystore`，而 GitHub Actions 每次跑任务都是一台全新的机器，这个文件不存在，Android Gradle Plugin 就会**现场随机生成一把新密钥**再签名。

实测两个 Release 里的证书（从 APK 签名块解析）：

| 版本 | 证书主体 | 证书有效期起点 | 证书 SHA-256 |
|---|---|---|---|
| v1.4.0 | `CN=Android Debug, O=Android, C=US` | 2026-12-01 01:43:21 UTC | `bced0db932fc3984…` |
| v1.4.1 | `CN=Android Debug, O=Android, C=US` | 2026-12-02 09:33:05 UTC | `f78b9044c9b9d349…` |
| v1.4.2 起 | `CN=ShiGuang TiKu, OU=czhouan, O=czhouan, C=CN` | 2026-12-02（固定密钥，此后不再变化） | `3f19a8ff7bae2b54…` |

同一个应用名、同一个包名，却是两把不同的钥匙 —— 系统当然不认这是「同一个 App 的更新」。v1.4.2 起换成固定密钥，这个指纹会一直保持下去，可以拿它核对下载到的安装包。

顺带一提：你自己在电脑上 `assembleDebug` 出来的包，用的是你本机的 debug.keystore，和 CI 的也不是同一把，同样不能互相覆盖。

### 2. v1.4.0 换过包名（v1.3.0 → v1.4.0）

v1.3.0 及更早的包名是 `com.shiguang.tiku`，v1.4.0 起规范成 `io.github.czhouan.shiguangtiku`。包名就是应用的身份，改包名等于换了一个 App —— 新旧两版会被系统当成两个独立应用，可以并存，但永远不会互相升级。

### 3. 卸载会连数据一起删

题库、错题、组卷记录都在应用私有目录（IndexedDB）里，卸载即清空。所以升级流程必须是：

```
旧版导出备份 JSON  →  卸载旧版  →  安装新版  →  导入备份 JSON
```

## 固定签名（已配置）

仓库里的固定签名机制已经搭好：`app/build.gradle` 从环境变量读取密钥，工作流把 Secrets 里的密钥库还原成文件后再构建。**只差在仓库里填两个 Secrets。**

当前 release 证书：`CN=ShiGuang TiKu`，RSA 2048，SHA-256 `3F:19:A8:FF:7B:AE:2B:54:72:5C:2A:3B:67:1C:ED:E3:06:90:58:59:53:16:AD:53:DD:FA:2E:96:22:95:FC:C2`，有效期至 2054-04-19。

在仓库 Settings → Secrets and variables → Actions 里添加：

| Secret | 内容 |
|---|---|
| `KEYSTORE_BASE64` | 项目 `keys/keystore.b64` 的全部内容（单行，约 3.6 KB） |
| `KEYSTORE_PASSWORD` | `keys/密钥信息-勿上传.txt` 里记录的密码 |

`KEY_ALIAS`（默认 `shiguang`）和 `KEY_PASSWORD`（默认复用 `KEYSTORE_PASSWORD`）可以不填。

配置之后的行为：

- **有 Secrets** → 跑 `assembleRelease`，产物为 `shiguang-tiku-vX.Y.Z.apk`，固定证书签名。CI 会打印证书指纹，每次构建都应该是同一个。
- **没 Secrets**（例如别人 fork 了仓库）→ 自动回退 `assembleDebug`，产物带 `-debug` 后缀，只能自己试装，不能覆盖安装。

本地想复现同一签名：

```bash
export KEYSTORE_PATH=/path/to/shiguang-release.p12
export KEYSTORE_PASSWORD='...'
gradle assembleRelease
```

> **备份**：`keys/shiguang-release.p12` 与密码务必离线存两处以上。密钥库丢失后，已安装用户就再也收不到可覆盖安装的更新。
>
> **切换的那一次仍要重装**：v1.4.1 及更早都是调试签名，第一次装固定签名的 v1.4.2 必须先导出备份 → 卸载旧版 → 装新版 → 导入备份。从 v1.4.2 开始，之后每个版本都能直接覆盖。

## 版本历史

| 版本 | versionCode | 主要变化 | 能否覆盖上一版 |
|---|---|---|---|
| 1.0.0 | 1 | 首个壳版本，导入题库 / 刷题 / 错题本 | — |
| 1.1.0 | 2 | 智能组卷：一批 10 套 × 30 题，卷内不重复、批内覆盖全部 | 否（调试签名） |
| 1.2.0 | 3 | 组卷可选题量/题型/范围；错题分析页；错因标签 | 否（调试签名） |
| 1.3.0 | 4 | 卷子可直接刷题、成绩回写、重练本卷错题 | 否（调试签名） |
| 1.4.0 | 5 | 包名规范为 `io.github.czhouan.shiguangtiku`，自适应图标 | **否（包名变了）** |
| 1.4.1 | 6 | 整卷刷题时侧栏错题徽标实时更新 | **否（签名变了）** |
| 1.4.2 | 7 | 修复组卷页侧栏计数显示 0；新增「组卷→错题集」8 项链路自检；改用固定 release 签名 | 否（首次换签名，需重装一次） |

> 严格来说，1.0.0 之后每一个 Release 都是不同的调试签名，都不能互相覆盖。表格里标「否」是强调：连相邻版本也不行。

## 构建

**本地**

```bash
gradle assembleDebug        # 产物：app/build/outputs/apk/debug/app-debug.apk
```

**CI**

- push 到任意分支：跑构建，APK 作为 artifact 上传（不发布 Release）。配了 Secrets 时走 `assembleRelease`。
- push `v*` tag：构建并自动 `gh release create`，APK 挂到 Release 上。
- 打了 tag 的提交不会再跑分支构建（`check` job 会识别并跳过）。

**内嵌页面从哪来**

`app/src/main/assets/shiguang-tiku.html` 是单文件版页面，由题库源码构建生成：

```bash
python scripts/build_single.py     # 输出 拾光题库.html
cp 拾光题库.html app/src/main/assets/shiguang-tiku.html
```

改页面后必须重新构建并同步，否则 APK 里还是旧页面。

## 目录结构

```
.
├── .github/workflows/android.yml   # CI：构建 / 打 tag 发 Release
├── app/
│   ├── build.gradle                # 版本号、签名配置
│   └── src/main/
│       ├── AndroidManifest.xml     # 无 INTERNET / 相机权限
│       ├── assets/shiguang-tiku.html   # 内嵌单文件页面
│       ├── java/io/github/czhouan/shiguangtiku/MainActivity.java
│       └── res/                    # 自适应图标（背景 / 前景 / 单色）
├── build.gradle
└── settings.gradle
```

## 数据与隐私

- 不联网：Manifest 里没有 `INTERNET` 权限，页面通过 `WebViewAssetLoader` 以安全上下文加载内嵌资源。
- 不采集：没有统计 SDK、没有账号体系。
- 卸载即清空：所有数据在本机应用私有目录，卸载后无法恢复，请定期导出备份。
