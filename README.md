# 荣耀闪存优化模块 - HonorFlashOptimizer

专为荣耀 WKL-AN20 (MagicOS 11.0.0, Android 14/API 34) 设计的 LSPosed 模块，提供闪存与存储全方位优化。

## 功能特性

### 1. f2fs GC 调优
- **gc_urgent**: 紧急 GC 阈值调整（默认 → 1000，更积极回收）
- **atgc_enabled**: 启用自动后台 GC
- **atgc_interval**: 后台 GC 间隔（30s → 10s，更频繁）
- **discard_granularity**: 丢弃粒度（32 → 1，更精细 TRIM）
- **discard_enable**: 启用 discard/TRIM 支持
- 适配荣耀实测 `dm-73` f2fs 挂载点，支持 `inline_data`/`inline_dentry`

### 2. I/O 队列优化
- **read_ahead_kb**: 预读大小（128/256KB → 512KB，提升顺序读性能）
- **nr_requests**: 请求队列深度（128 → 256，减少 I/O 等待）
- **scheduler**: I/O 调度器设为 `none`/`noop`（适合闪存）
- **iostats**: 关闭 I/O 统计减少开销
- **add_random**: 关闭随机性提升性能
- **rq_affinity**: 启用请求亲和性（2，提升多核性能）

### 3. 存储后台管理 (LSPosed Hook)
- Hook `com.android.vold.Vold` - `doFstrim`、`getFstrimStatus`
- Hook `com.android.server.storage.StorageManagerService` - `fstrim`、`maybeRunIdleMaintenance`
- Hook `android.os.storage.StorageManager` - 公共 `fstrim` 方法

### 4. 定时 TRIM
- 可配置间隔（1-168 小时，默认 24h）
- 触发 `discard` / `fstrim` 释放空闲块
- 开机自动优化（可选）

### 5. 内存/缓存回收
- **dirty_ratio**: 脏页上限（20% → 10%，更早回写）
- **dirty_background_ratio**: 后台回写触发（10% → 5%）
- **dirty_expire_centisecs**: 脏页过期（3000 → 1000 cs）
- **dirty_writeback_centisecs**: 回写间隔（500 → 200 cs）
- **vfs_cache_pressure**: VFS 缓存回收倾向（100 → 200，更积极回收 dentry/inode）
- **swappiness**: 交换倾向（60 → 10，减少 swap）
- **overcommit_memory**: 设为 1（总是允许过量提交）

### 6. 界面控制
- 三大功能开关：f2fs GC、I/O 队列、内存优化
- 自动 TRIM 开关 + 间隔设置
- 一键优化按钮
- 实时状态显示（f2fs/I/O/内存参数）
- Material 3 设计

## 安装要求

- **设备**: 荣耀 WKL-AN20 (MagicOS 11.0.0 / Android 14)
- **Root**: Magisk / KernelSU (必须)
- **框架**: LSPosed (已安装并激活)
- **作用域**: 勾选 `com.android.vold`、`com.android.server.storage`、`android`

## 编译构建

```bash
# Windows
gradlew.bat clean assembleRelease

# Linux/Mac
./gradlew clean assembleRelease
```

产出: `app/build/outputs/apk/release/app-release.apk`

## 使用方法

1. 安装 APK 到手机
2. 打开 LSPosed 管理器，勾选 "荣耀闪存优化" 模块
3. 在作用域中勾选: `com.android.vold`, `com.android.server.storage`, `android`
4. 重启手机
5. 打开应用，点击"一键优化"或配置开关

## 权限说明

| 权限 | 用途 |
|------|------|
| WRITE_SECURE_SETTINGS | 修改系统安全设置 |
| MANAGE_EXTERNAL_STORAGE | 访问存储统计 |
| FOREGROUND_SERVICE | 后台优化服务 |
| RECEIVE_BOOT_COMPLETED | 开机自动优化 |

## 目录结构

```
HonorFlashOptimizer/
├── app/
│   ├── src/main/
│   │   ├── java/com/honor/flashoptimizer/
│   │   │   ├── HonorFlashOptimizerModule.kt  # LSPosed 模块入口
│   │   │   ├── FlashOptimizerEngine.kt       # 核心优化引擎
│   │   │   ├── MainActivity.kt               # 主界面
│   │   │   ├── SettingsActivity.kt           # 设置界面
│   │   │   ├── OptimizeService.kt            # 后台服务
│   │   │   └── BootReceiver.kt               # 开机广播
│   │   ├── res/
│   │   │   ├── layout/                       # 布局文件
│   │   │   ├── menu/                         # 菜单
│   │   │   ├── values/                       # 字符串/颜色/主题
│   │   │   ├── xml/preferences.xml           # 设置偏好
│   │   │   └── drawable/                     # 图标
│   │   ├── assets/xposed_init                # LSPosed 入口
│   │   └── AndroidManifest.xml
│   ├── build.gradle
│   └── proguard-rules.pro
├── build.gradle
├── settings.gradle
├── gradle.properties
├── module.prop                               # Magisk 模块属性
└── README.md
```

## 实测参数 (荣耀 WKL-AN20)

```
存储: 221GB / 已用 51.4GB
文件系统: f2fs + LZ4 压缩 + inline_data + inline_dentry
挂载点: /sys/fs/f2fs/dm-73
I/O 队列: 可调 (dm-0, dm-1, dm-73, mmcblk0)
```

## 注意事项

⚠️ **需要 Root 权限** - 修改 `/sys/fs/f2fs/*` 和 `/sys/block/*/queue/*` 需要 root

⚠️ **LSPosed 作用域必须正确** - 否则 Hook 不生效

⚠️ **参数调整具有一定风险** - 建议先备份重要数据

⚠️ **不同设备参数可能不同** - 本模块针对 WKL-AN20 优化，其他机型请谨慎使用

## 许可证

MIT License

## 更新日志

### v1.0.0 (2024)
- 初始版本
- f2fs GC / I/O 队列 / 内存优化 / 定时 TRIM 全功能
- LSPosed Hook Vold/StorageManager
- Material 3 界面
- 开机自动优化