#!/usr/bin/env python3
"""
Generate debug.keystore for Android debug signing
Run this on your local machine with Java installed:
    python generate_keystore.py
"""
import subprocess
import os

keystore_path = os.path.join(os.path.dirname(__file__), 'app', 'debug.keystore')

cmd = [
    'keytool', '-genkey', '-v',
    '-keystore', keystore_path,
    '-alias', 'androiddebugkey',
    '-keyalg', 'RSA',
    '-keysize', '2048',
    '-validity', '10000',
    '-dname', 'CN=Android Debug, O=Android, C=US',
    '-storepass', 'android',
    '-keypass', 'android'
]

try:
    result = subprocess.run(cmd, capture_output=True, text=True, timeout=30)
    if result.returncode == 0:
        print(f"✅ Debug keystore generated at: {keystore_path}")
        print(result.stdout)
    else:
        print(f"❌ Failed to generate keystore:")
        print(result.stderr)
        print("\n请在安装了 JDK 的机器上手动运行:")
        print(f"keytool -genkey -v -keystore {keystore_path} -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname \"CN=Android Debug, O=Android, C=US\" -storepass android -keypass android")
except FileNotFoundError:
    print("❌ keytool 未找到，请安装 JDK 后运行")
    print(f"手动命令: keytool -genkey -v -keystore {keystore_path} -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname \"CN=Android Debug, O=Android, C=US\" -storepass android -keypass android")
except Exception as e:
    print(f"❌ Error: {e}")