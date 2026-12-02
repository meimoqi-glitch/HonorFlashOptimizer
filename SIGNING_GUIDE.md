# APK 签名指南

由于当前环境无法直接构建，本指南说明如何对构建出的 APK 进行签名，使其可直接安装到手机。

## 方案一：使用 Android Studio (推荐)

1. 打开 Android Studio
2. File → Open → 选择 `D:\agent\HonorFlash-Optimizer` 目录
3. 等待 Gradle 同步完成
4. Build → Generate Signed Bundle/APK
5. 选择 APK → Next
6. 创建新密钥库或选择现有
7. 选择 release 构建类型
8. 完成 → 输出位置：`app/release/app-release.apk`

## 方案二：命令行签名 (已有 keystore)

```bash
# 1. 生成密钥库 (仅首次)
keytool -genkey -v -keystore release.keystore -alias honorflash -keyalg RSA -keysize 2048 -validity 10000

# 2. 签名 APK
apksigner sign --ks release.keystore --ks-pass pass:你的密码 --key-pass pass:你的密码 --out app-release-signed.apk app/build/outputs/apk/release/app-release-unsigned.apk

# 3. 验证签名
apksigner verify app-release-signed.apk

# 4. 对齐优化 (可选)
zipalign -v 4 app-release-signed.apk app-release-final.apk
```

## 方案三：使用 debug 签名 (快速测试)

如果只是测试，可以直接使用 debug 签名：

```bash
# 复制 debug keystore (通常在 ~/.android/debug.keystore)
cp ~/.android/debug.keystore .

# 签名
apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out app-debug-signed.apk app/build/outputs/apk/release/app-release-unsigned.apk
```

## 方案四：在线签名工具 (无需本地环境)

上传未签名 APK 到以下在线工具：
- https://apk-signer.github.io/ (开源，客户端签名)
- 或使用 GitHub Actions 自动构建签名

## 验证 APK 可安装性

安装前检查：
```bash
# 检查签名
apksigner verify --print-certs app-release-signed.apk

# 检查包名
aapt dump badging app-release-signed.apk | grep package

# 安装测试
adb install -r app-release-signed.apk
```

## 常见问题

### INSTALL_PARSE_FAILED_NO_CERTIFICATES
APK 未签名或签名损坏 → 重新签名

### INSTALL_FAILED_UPDATE_INCOMPATIBLE
签名不一致 (debug vs release) → 卸载旧版本或使用相同签名

### INSTALL_FAILED_OLDER_SDK
minSdk 过高 → 修改 build.gradle minSdk 26

### LSPosed 模块不显示
1. 确认 `assets/xposed_init` 存在且内容正确
2. 确认 `AndroidManifest.xml` 有 xposedmodule meta-data
3. 重启 LSPosed 管理器刷新

## 给您的最终 APK

构建并签名后，您将获得：
- `app-release-signed.apk` - 可直接安装的模块 APK
- 安装后在 LSPosed 中勾选模块并设置作用域即可使用

## 目标设备确认

✅ 荣耀 WKL-AN20
✅ MagicOS 11.0.0 (Android 14 / API 34)
✅ 存储 221GB / 已用 51.4GB
✅ f2fs + LZ4 + inline_data + inline_dentry
✅ I/O 队列可调 (dm-73 等)
✅ LSPosed 已安装

---

**所有源码已在 `D:\agent\HonorFlash-Optimizer` 目录完整就绪**
请在您的开发机器上按上述指南构建签名即可获得可安装的 APK。