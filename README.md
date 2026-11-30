# FrameMark（摄影边框）

一款简洁的 Android 摄影边框与 EXIF 水印工具，基于 Kotlin 与 Jetpack Compose 构建。自动读取照片的相机型号、镜头、焦距、光圈、快门、ISO、拍摄日期与 GPS 地点，按原图像素无损合成边框并导出至系统相册。

## 主要功能

- **5 种边框样式**
  - **经典**：底部信息栏，左侧品牌 Logo + 机身/镜头，右侧曝光参数与日期/地点/签名
  - **画廊**：四周留白，居中展陈排版
  - **拍立得**：窄边宽底 + 衬线字体，相纸质感
  - **极简**：四边等宽窄纯色框，不显示文字与 Logo
  - **氛围**：基于当前照片的高斯虚化半透明磨砂背景 + 悬浮圆角原图与投影
- **矢量品牌 Logo 自动识别与切换**
  - 内置 **LUMIX（Panasonic）**、**Samsung**、**Xiaomi** 纯矢量 Logo，预览与高分辨率原图导出均保持锐利
  - 根据 EXIF 自动匹配品牌，也支持在面板中手动指定或隐藏
- **自定义签名与拍摄地点（GPS 自动 + 手动）**
  - 支持纯文字自定义签名并自动持久化到本地，下次打开无需重复输入
  - 支持授权读取原图 GPS 经纬度并异步反查城市名预填（内置系统 `Geocoder` 与免 Key HTTPS 兜底），无 GPS 相机照片也可随时手动输入地点或一键填入坐标
- **灵活调节与无损导出**
  - 支持边框比例、字号缩放、4 种暗房配色（瓷白 / 象牙 / 墨黑 / 石墨）以及各项 EXIF 信息独立开关
  - 自定义暗房风格自适应矢量应用图标（含 Android 13+ 单色主题图标）
  - 导出按原图分辨率绘制并保留基础 EXIF 信息，保存至 `Pictures/FrameMark`

## 环境要求与构建

- Android Studio（内置 JDK 11+）
- Android SDK `compileSdk = 36`，`minSdk = 29`（Android 10+）

```bash
# 运行单元测试并构建调试版 APK
./gradlew testDebugUnitTest assembleDebug

# 构建 Release APK（如需正式签名，请在项目根目录配置 keystore.properties，不纳入版本管理）
./gradlew assembleRelease
```

## 开源协议与商标免责声明

- 本项目原创源代码基于 [MIT License](LICENSE) 开源。
- 本项目仅用于个人学习与非商业摄影分享，与松下（Panasonic / LUMIX）、三星（Samsung）、小米（Xiaomi）等品牌无任何官方关联或背书。
- 代码中涉及的品牌名称与矢量 Logo 均归其各自权利人所有，仅用于基于照片 EXIF 信息的拍摄设备展示；MIT 许可证仅适用于本项目原创代码，不包含第三方商标权利。如权利人认为存在不当使用，请联系删除。
