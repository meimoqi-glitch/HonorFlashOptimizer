# HonorFlashOptimizer APK 构建指南

由于当前环境限制，无法直接运行 Gradle 构建。请在您的开发机器上按以下步骤构建 APK。

## 环境要求

- **JDK 17+** (推荐 JDK 17 或 21)
- **Android SDK** (API 34, Build Tools 34.0.0)
- **Gradle 8.5+** (已包含 wrapper)
- **Windows / Linux / macOS**

## 快速开始

### 1. 克隆/复制项目
将 `D:\agent\HonorFlashOptimizer` 目录完整复制到您的开发机器。

### 2. 配置 local.properties
编辑 `local.properties`，设置您的 Android SDK 路径：

```properties
# Windows 示例
sdk.dir=C:\\Users\\您的用户名\\AppData\\Local\\Android\\Sdk

# Linux 示例
sdk.dir=/home/您的用户名/Android/Sdk

# macOS 示例
sdk.dir=/Users/您的用户名/Library/Android/sdk
```

### 3. 构建 APK

#### Windows (CMD/PowerShell)
```cmd
cd HonorFlashOptimizer
gradlew.bat clean assembleRelease
```

#### Linux/macOS
```bash
cd HonorFlashOptimizer
chmod +x gradlew
./gradlew clean assembleRelease
```

### 4. 产出位置
```
app/build/outputs/apk/release/app-release.apk
```

### 5. 安装到手机
```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

## LSPosed 配置

安装 APK 后：

1. 打开 **LSPosed 管理器**
2. 勾选 **"荣耀闪存优化"** 模块
3. 在**作用域**中勾选：
   - `com.android.vold`
   - `com.android.server.storage`
   - `android`
4. **重启手机**
5. 打开应用开始使用

## 故障排除

### 构建失败：SDK 未找到
确保 `local.properties` 中 `sdk.dir` 路径正确，且已安装：
- Android SDK Platform 34
- Android SDK Build-Tools 34.0.0
- Android SDK Platform-Tools

### 构建失败：JDK 版本不匹配
```bash
# 检查 JDK 版本
java -version
# 需要 JDK 17+
```

### 依赖下载失败
```bash
# 使用国内镜像
# 在 gradle.properties 中添加：
# maven { url 'https://maven.aliyun.com/repository/google' }
# maven { url 'https://maven.aliyun.com/repository/public' }
```

### 签名问题 (Release APK)
Release 构建需要签名配置。在 `app/build.gradle` 中添加：

```gradle
android {
    ...
    signingConfigs {
        release {
            storeFile file("release.keystore")
            storePassword "your_store_password"
            keyAlias "your_key_alias"
            keyPassword "your_key_password"
        }
    }
    buildTypes {
        release {
            signingConfig signingConfigs.release
            ...
        }
    }
}
```

或临时使用 Debug 签名：
```gradle
buildTypes {
    release {
        signingConfig signingConfigs.debug  // 临时使用 debug 签名
        ...
    }
}
```

## 项目结构验证

确保以下关键文件存在：
```
HonorFlashOptimizer/
├── app/
│   ├── src/main/
│   │   ├── assets/xposed_init          ← 必须包含: com.honor.flashoptimizer.HonorFlashOptimizerModule
│   │   ├── AndroidManifest.xml         ← 必须有 xposedmodule meta-data
│   │   ├── java/com/honor/flashoptimizer/
│   │   │   └── HonorFlashOptimizerModule.kt
│   │   └── res/...
│   └── build.gradle
├── build.gradle
├── settings.gradle
├── gradle.properties
├── gradlew / gradlew.bat
└── module.prop
```

## 核心代码说明

### HonorFlashOptimizerModule.kt
LSPosed 模块入口，Hook 目标：
- `com.android.vold.Vold` - doFstrim, getFstrimStatus
- `com.android.server.storage.StorageManagerService` - fstrim, maybeRunIdleMaintenance
- `android.os.storage.StorageManager` - fstrim

### FlashOptimizerEngine.kt
核心优化引擎，直接写入 sysfs：
- `/sys/fs/f2fs/dm-*/gc_urgent` 等 f2fs 参数
- `/sys/block/dm-*/queue/read_ahead_kb` 等 I/O 参数
- `/proc/sys/vm/dirty_ratio` 等内存参数

### 需要 Root 权限的操作
- 写入 `/sys/fs/f2fs/*` 和 `/sys/block/*/queue/*`
- 执行 `fstrim` 命令
- 修改 `/proc/sys/vm/*`

## 适配其他设备

修改 `FlashOptimizerEngine.kt` 中的常量：
```kotlin
// 修改 f2fs 挂载点前缀 (荣耀为 dm-73)
private const val F2FS_BASE_PATH = "/sys/fs/f2fs"

// 修改块设备匹配规则
it.name.startsWith("dm-") || it.name.startsWith("mmcblk")
```

## 联系支持

如有问题，请检查：
1. LSPosed 日志 (logcat | grep HonorFlashOptimizer)
2. Root 权限是否正常
3. 作用域配置是否正确
4. 设备是否为 f2fs 文件系统