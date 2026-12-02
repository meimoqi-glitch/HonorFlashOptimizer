# GitHub Actions 自动构建 APK 指南

由于本地环境无法编译，使用 **GitHub Actions 云端免费构建** 是最简单的方案。无需安装任何工具，推送代码即可自动生成 **已签名可直接安装的 APK**。

---

## 🚀 3 步完成（约 5 分钟）

### 步骤 1：创建 GitHub 仓库
1. 打开 https://github.com/new
2. 仓库名：`HonorFlashOptimizer` (或任意名称)
3. 设为 **Public**（私有仓库 Actions 分钟数有限制）
4. 勾选 `Add a README file` → `Create repository`

### 步骤 2：上传代码
**方式 A：网页上传（最简单）**
1. 进入刚创建的仓库页面
2. 点击 `Add file` → `Upload files`
3. 将 `D:\agent\HonorFlash-Optimizer` 目录下**所有文件**（包括隐藏文件 `.github/`）拖拽上传
4. 底部 `Commit changes` → `Commit directly to main`

**方式 B：命令行（如果装了 git）**
```bash
cd D:\agent\HonorFlash-Optimizer
git init
git add .
git commit -m "Initial commit: HonorFlashOptimizer v1.0.0"
git branch -M main
git remote add origin https://github.com/您的用户名/HonorFlashOptimizer.git
git push -u origin main
```

### 步骤 3：触发构建
1. 进入仓库 **Actions** 标签页
2. 左侧点击 `Build & Sign APK`
3. 右侧点击 `Run workflow` → `Run workflow` (绿色按钮)
4. 等待 3-5 分钟，看到绿色 ✅ 表示成功

---

## 📥 下载安装包

### 方式 1：从 Actions 页面下载
1. 点击刚完成的 workflow 运行记录
2. 底部 `Artifacts` 区域点击 `HonorFlashOptimizer-APK`
3. 下载 `app-release-signed-aligned.apk`

### 方式 2：从 Releases 下载（推荐）
构建成功后会自动创建 Release：
1. 仓库主页右侧 `Releases` → 点击最新版本
2. 下载 `app-release-signed-aligned.apk`

---

## 📱 手机安装步骤

```bash
# 1. 连接手机 USB 调试
adb devices

# 2. 安装 APK (覆盖安装用 -r)
adb install -r app-release-signed-aligned.apk

# 3. 打开 LSPosed 管理器
#    - 勾选 "荣耀闪存优化"
#    - 作用域勾选: com.android.vold, com.android.server.storage, android
#    - 重启手机

# 4. 打开应用 "荣耀闪存优化" → 点击 "一键优化"
```

---

## 🔐 关于签名

GitHub Actions 会**自动生成测试密钥**签名：
- 密钥库：自动生成 `release.keystore`
- 别名：`honorflash`
- 密码：`honorflash123` (仅用于测试)

**如需正式发布**，请在仓库 Settings → Secrets 添加：
- `KEYSTORE_PASSWORD` - 密钥库密码
- `KEY_PASSWORD` - 密钥密码
- `SIGNING_KEY_BASE64` - 密钥库文件 base64 编码

```bash
# 生成正式密钥库并转 base64
keytool -genkey -v -keystore release.keystore -alias honorflash -keyalg RSA -keysize 2048 -validity 10000
base64 -w 0 release.keystore  # 复制输出到 SIGNING_KEY_BASE64
```

---

## 🛠️ 常见问题

| 问题 | 解决 |
|------|------|
| Actions 显示红叉 | 点击查看日志，通常是网络下载依赖失败，重新 `Run workflow` 即可 |
| 下载的 APK 安装失败 | 确保手机开启"安装未知应用"权限，卸载旧版本后重装 |
| LSPosed 不显示模块 | 确认 `assets/xposed_init` 内容为 `com.honor.flashoptimizer.HonorFlashOptimizerModule` |
| 作用域生效但无效果 | 需要 Root 权限，确认 Magisk/KernelSU 正常，重启后再试 |
| 想修改参数 | 修改 `FlashOptimizerEngine.kt` 中的常量，重新推送触发构建 |

---

## 📂 项目结构确认

上传前确保包含这些关键文件：
```
HonorFlashOptimizer/
├── .github/workflows/build.yml     ← 自动构建配置
├── app/
│   ├── src/main/
│   │   ├── assets/xposed_init      ← 必须有此文件
│   │   ├── AndroidManifest.xml
│   │   └── java/.../HonorFlashOptimizerModule.kt
│   └── build.gradle
├── build.gradle
├── settings.gradle
├── gradle.properties
├── gradlew / gradlew.bat
├── module.prop
└── README.md
```

---

## 💡 后续更新

修改代码后只需：
```bash
git add .
git commit -m "优化: 调整 f2fs gc_urgent 参数"
git push
```
GitHub Actions 会自动构建新版本，Releases 页面会出现新 APK。

---

## 🎯 专属您的设备配置

代码已针对 **荣耀 WKL-AN20** 预设：
- f2fs 挂载点：`/sys/fs/f2fs/dm-73`
- I/O 设备：`dm-0, dm-1, dm-73, mmcblk0*`
- Android 14 (API 34) / MagicOS 11.0
- 221GB 存储 / 51.4GB 已用

如换机型，只需修改 `FlashOptimizerEngine.kt` 顶部常量即可。

---

**现在就去 GitHub 创建仓库上传代码，几分钟后就能得到可安装的 APK！** 🚀