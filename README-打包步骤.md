# 拾光题库 · 安卓壳工程（云端打包说明）v1.4.0

本目录是一个**完整可构建的安卓工程**：极简 WebView 壳，内嵌 `shiguang-tiku.html`（即拾光题库单文件版）。
手机端不需要装任何开发环境——构建完全在 GitHub Actions 云端完成，本地只需会 push 代码。

## 它做了什么

- WebView 通过安全上下文（`appassets.androidplatform.net`）加载内嵌页面，
  **IndexedDB / localStorage 在安全上下文下可靠可用**——题库和刷题记录（错题、收藏）都能正常存；
- 导入资料（TXT / Word / PDF / Excel / CSV / JSON）走 `<input type=file>` → 系统文件选择器；
- **导出/下载**：注入脚本拦截页面里的 blob: 下载链接，通过 JS 桥把内容写入
  手机公共「下载」目录（MediaStore，Android 10+，无需存储权限）；
- **不申请 INTERNET 权限**——任何数据不出手机（应用商店权限审查也干净）；
- **不需要相机权限**——刷题用不上；
- 每次打开会短暂弹出 `拾光题库 v1.2.0 (3)` 版本提示，一眼确认在用哪个版本。

## v1.4.0：规范包名与图标

- **包名**改为 `io.github.czhouan.shiguangtiku`（反向域名 + GitHub 账号 + 应用名，无自有域名时的通行写法）；
- **启动图标**改为拾光题库品牌标（绿渐变 + 白色书本 + 金色星光），做成自适应图标：
  自动适配圆形 / 圆角方形等启动器遮罩，Android 13+ 支持主题图标（跟随壁纸配色）；
- 资源：`res/drawable/ic_launcher_{background,foreground,monochrome}.xml` + `res/mipmap-anydpi-v26/ic_launcher{,_round}.xml`；
- ⚠️ 包名变更意味着这是**另一个应用**：旧版（com.shiguang.tiku）的数据不会自动迁移，
  升级前先在旧版里「导出题库备份」，装好新版后再导入。

## v1.3.0：卷子直接刷题

- 试卷页新增「开始刷题」主按钮，卷子卡片右下角有「刷题」快捷入口；
- 用原有刷题界面作答整卷（计时、提交、答错进错题本、错因标签全部沿用），结果页按钮为「回到试卷」；
- 每套卷记录作答历史（最近 20 次）：试卷页显示「上次作答 x/30 · 正确率」「共刷 n 次 · 最好 x%」；
- 一键「重练本卷错题」（只练上次答错的那几道）；
- 打印 / 存 PDF 功能保留不变。

## v1.2.0：组卷配置与错题分析

**智能组卷可配置**：每套题量（10 / 20 / 30 / 50 或自定义 1–100）、题型（单选/多选/判断/填空/简答多选）、
范围（全部题目 / 只出错题 / 只出收藏）。配置按题库记住；覆盖规则按筛选后的题目池计算，
配置区下方实时提示「当前范围 N 题 · 每套 M 题 × 10 套 = 总道次，一批可覆盖全部 / 需轮转」。
组卷算法换成可证明不死锁的贪心分配（每套优先挑剩余次数最多的题）。

**错题分析**（侧栏新入口）：按题型看正确率、自动标出低于总正确率的薄弱题型、每种题型一键重练错题；
最常错的题 Top 15 一键集中重练；可按题库筛选。

**错因标签**：练习答错后，题下方出现「这次错在」五个标签（知识盲区 / 概念混淆 / 审题失误 / 粗心大意 / 记忆模糊），
点一下即记录（改选会迁移计数）。错题分析页据此统计错因分布。

## v1.1.0：智能组卷

- 题库页新增「智能组卷」按钮，进入组卷页；
- 每套 30 道题、卷内不重复；每批 10 套，**一批覆盖题库全部题目**；
  题库超过 300 题时自动轮转（多批之后覆盖全部）；
- 「继续生成」按钮随时再出 10 套，卷号自动累加（001–010 → 011–020）；
- 卷子可逐张查看，卷末附参考答案与解析（可复盘），支持直接打印 / 存 PDF；
- 卷子和轮转进度都存在本机 IndexedDB，随题库一起备份/删除。

## 打包步骤（约 10 分钟）

1. **新建 GitHub 仓库**（可设 Private）：登录 github.com → 右上角 + → New repository →
   名字如 `shiguang-tiku-apk` → 不要初始化 README → Create。

2. **推送本目录**（在本目录下执行；git 已装好）：

   ```
   git init -b main
   git add -A
   git commit -m "ShiGuang TiKu shell v1.0.0"
   git remote add origin https://github.com/<你的用户名>/shiguang-tiku-apk.git
   git push -u origin main
   ```

   首次 push 会弹浏览器要求登录 GitHub 授权（一次即可）。
   不想用命令行也可以：把整个目录压成 zip，在 GitHub 网页仓库页选
   "uploading an existing file" 拖上去（zip 需先解压拖入文件；保持目录结构，注意
   `.github/workflows/` 这种以点开头的目录不能漏）。

3. **拿 APK**：仓库页 → Actions → 等约 5 分钟 → 点进最新一次运行 →
   Artifacts → 下载 `shiguang-tiku-debug-apk`（zip，内含 apk）。

4. **装到手机**：传 apk 到手机（数据线/微信文件传输助手均可）→ 安装
   （需允许"安装未知应用"）→ 打开 → 点「看看示例」先体验一遍导入刷题流程。

## 每次更新页面后重新打包（升版本）

1. 本地重新生成单文件版 `拾光题库.html`，覆盖仓库里的
   `app/src/main/assets/shiguang-tiku.html`（注意保持 ASCII 文件名）；
2. **同步升版本号**：改 `app/build.gradle` 里的 `versionCode`（+1，必须单调递增）
   和 `versionName`（如 `1.0.1`）；改 `MainActivity.java` 里的版本 Toast 文案（只显示版本名，不显示 versionCode）；
   三处保持一致；
3. push → Actions 自动重新出 APK；也可以打 `v1.0.1` tag 让 APK 挂到 GitHub Releases。

## 正式版（可选）

- push 一个 `v1.0.0` 之类的 tag，Actions 会自动把 APK 挂到 GitHub Releases；
- 目前用 debug 签名直接侧载，够自用；要发给别人再考虑正式签名。

## 已知边界

- minSdk 29（Android 10+）：导出走 MediaStore.Downloads；
- 图标暂用系统默认图标，未做品牌图；
- 页面底部如有指向 github.com 等外链，点击无响应（应用未申请联网权限，属预期行为）；
- 少数使用了未内嵌字体的特殊 PDF 可能解析失败——与浏览器版 file:// 下的表现一致。
