# 水平角度仪

用 Android 手机测量表面相对于水平面的倾角。适用于 Android 6.0 及以上，支持离线使用，无需应用权限。

## 下载与使用

在 [GitHub Releases](../../releases/latest) 下载 `horizontal-level.apk`。安装后将手机屏幕朝上放在待测表面，静止片刻即可读取总倾角、左右倾角和前后倾角。气泡靠近中心时，表面接近当前零点。总倾角在 0.5° 以内时显示「已找平」。

在接近水平的参考面上点「设为零点」，可保存参考倾角。点「恢复默认」可重新使用设备测得的水平面作为零点。读数以 0.1° 为单位显示，实际精度取决于手机传感器和放置情况。

应用优先使用 Android 重力传感器，并在其不可用时使用经过低通滤波的加速度计读数。校准值仅保存在设备本地。

## 从源码构建

需要 Bash、JDK 17 或更新版本、`zip`、Android SDK Platform 35 和 Build Tools 35.0.0。将 `ANDROID_HOME` 指向 SDK 目录。如需使用指定 JDK，请设置 `JAVA_HOME`。

为自己的构建创建一个签名密钥，别名使用 `level`。后续更新同一个安装包时，请继续使用同一密钥。

```bash
keytool -genkeypair -keystore level.p12 -storetype PKCS12 -alias level \
  -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Horizontal Level"
export LEVEL_KEYSTORE="$PWD/level.p12"
read -rsp 'Keystore password: ' LEVEL_KEY_PASSWORD
export LEVEL_KEY_PASSWORD
echo
./build.sh
unset LEVEL_KEY_PASSWORD
```

APK 生成在 `build/horizontal-level.apk`。
