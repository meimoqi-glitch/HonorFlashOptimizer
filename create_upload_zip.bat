@echo off
cd /d D:\agent\HonorFlash-Optimizer

echo 正在创建上传用 ZIP 包...

:: 删除旧的 zip
if exist HonorFlashOptimizer_Source.zip del HonorFlashOptimizer_Source.zip

:: 打包源码 (排除 build 目录和本地配置)
powershell -Command "
    Compress-Archive -Path * -DestinationPath HonorFlashOptimizer_Source.zip -Force `
    -Exclude @('app/build', '.gradle', '*.apk', 'local.properties', '*.zip', 'build_apk.bat', 'check_files.bat', 'check_files.py', 'extract_apk.bat', 'extract_apk.py', 'extract.js')
"

if exist HonorFlashOptimizer_Source.zip (
    for %%A in (HonorFlashOptimizer_Source.zip) do echo 完成: HonorFlashOptimizer_Source.zip (%%~zA bytes)
    echo.
    echo 请将此 ZIP 文件解压后上传到 GitHub，或直接拖拽解压后的文件夹内容上传
) else (
    echo 创建失败
)
pause