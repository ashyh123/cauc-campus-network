# CAUC 校园网 · Android 版

中国民航大学（CAUC）校园网原生 Android / 平板端应用（Kotlin + Jetpack Compose + Material 3），支持加密保存多账号配置、多模式自动填入登录、IPv4 / IPv6 双栈公网探测与 Dr.COM 校园网额度实时展示。

## 核心功能

- **加密账号配置（Android Keystore AES-256-GCM + DataStore）**：
  - 支持保存多个校园网账号配置、切换默认账号，关闭系统云备份（`allowBackup=false`）。
  - 每条配置可独立设置认证入口（默认 `http://192.168.100.200/`，内置 `http://192.168.4.252/` 快捷预设）、自动填入、自动点击登录（默认开启，含单次防锁号重入保护）与优先静默协议登录。
- **四合一自动化认证**：
  1. **应用内 WebView 自动填入与提交**：打开认证页自动识别 Dr.COM 与通用表单并填入提交；登录成功且双栈连通后自动关闭认证页。
  2. **Dr.COM 协议静默直连（可选）**：优先通过 `/drcom/login`（含 `:801/eportal/portal/login` 回退）静默认证，失败自动回退 WebView 自动填入。
  3. **下拉快捷开关磁贴（Quick Settings Tile）**：在平板控制中心添加「CAUC 校园网」磁贴，一键拉起自动认证。
  4. **外部自动化接口 & 系统级 `AutofillService`**：
     - Deep Link：`caucnet://auto-login`（支持可选参数 `?profile=<id>`）
     - Intent Action：`cn.edu.cauc.campusnetwork.ACTION_AUTO_LOGIN`
     - 系统设置开启「自动填充服务 → CAUC 校园网」后，在浏览器或系统「登录到 WLAN 网络」弹窗中也可直接弹出已保存账号一键填入。
- **IPv4 / IPv6 双栈探测与额度卡片**：
  - 严格区分 `Inet4Address` / `Inet6Address` HTTPS 2xx 探测（拒绝 3xx 重定向），IPv4 通但 IPv6 待确认时自动触发 `http://test6.ustc.edu.cn/` 复检。
  - 直连 `http://192.168.100.200/drcom/chkstatus`（自动绕过代理）读取学号、剩余流量、账户余额、累计已用与 IPv6 免计流量，并保留 7 天本地缓存。
- **平板横竖屏自适应**：专为无 SIM 卡 Wi-Fi 平板优化，无多余蜂窝权限。

## 推送到 GitHub 自动构建与发布 APK

本工程已内置 [android-apk.yml](.github/workflows/android-apk.yml)，无需在本机安装 Android Studio：

```sh
cd /Users/ashyh666/Downloads/cauc-campus-network-android
git init
git add .
git commit -m "feat: add CAUC campus network Android app"
git branch -M main
git remote add origin https://github.com/ashyh123/cauc-campus-network-macos.git
# 或者推送到单独仓库，或作为 android/ 子目录合并进原仓库
git push -u origin main

# 发布带 APK 的 GitHub Release
git tag v2.0.0-android
git push origin v2.0.0-android
```

每次推送都会自动运行 `:core:test`、`:app:lintDebug` 并生成可安装的 APK Artifact；打上 `v*` 标签后会自动在 GitHub Releases 页面附上 `CAUC-Campus-Network-Android.apk`。
