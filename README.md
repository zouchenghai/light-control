# Android 原生 micro:bit V2 灯光控制应用

通过蓝牙 BLE 连接 micro:bit V2，控制其 5×5 LED 矩阵，实现手机灯光控制。

## 功能

- 🔍 BLE 扫描附近 micro:bit 设备
- 💡 5×5 LED 矩阵点击交互
- 🎨 8 种预设图案（全亮、爱心、X 形等）
- 📝 LED 滚动文字显示
- 🌗 深色主题 Material 3 UI

## 技术栈

- Kotlin + Jetpack Compose + MVVM
- Android 原生 BLE API
- 最低 SDK 31 (Android 12)

## 使用

1. micro:bit V2 烧录启用蓝牙的固件（MakeCode 中启用 Bluetooth 扩展）
2. Android Studio 打开本项目
3. 编译运行到手机
4. 扫描并连接 micro:bit，开始控制灯光
