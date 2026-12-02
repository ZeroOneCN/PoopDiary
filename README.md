# 便便日记 · PoopDiary

一个认真对待「拉屎」这件事的 Android 应用。记录布里斯托分型、给排便计时、
把吃进去的东西和拉出来的形状对上号。

原生 Kotlin + Jetpack Compose，零第三方网络/数据库依赖，可安装体积 6.7 MB。

**下载**：<https://apps.01iot.top/apps/poop-diary>

<p align="center">
  <img src="shots/final/01-home.png" width="24%" />
  <img src="shots/final/02-record.png" width="24%" />
  <img src="shots/final/04-food.png" width="24%" />
  <img src="shots/final/05-trend.png" width="24%" />
</p>

---

## 功能

| 模块 | 说明 |
|---|---|
| 首页 | 今日状态、连续打卡、本周次数、平均分型、最近记录（左滑删除） |
| 计时 | 一键开始，前台服务常驻，锁屏 / 切后台不中断，结束自动带入记录页 |
| 灵动岛 | 贴状态栏与挖孔位置的悬浮胶囊，左图标 + 右等宽数字 |
| 记录 | 7 张矩形分级卡、时间可自定义补记、量 / 颜色 / 感受单行可选 |
| 饮食 | 三餐时间轴、多选标签、食物—症状关联提示 |
| 趋势 | 一周状态条、分型分布、4 周热力、平均用时、自动小结 |
| 更新 | 启动静默检查，发现新版本弹窗，下载校验后调起系统安装器 |

## 截图

| 计时中 | 灵动岛 | 记录详情 |
|---|---|---|
| <img src="shots/final/06-timing.png" width="180" /> | <img src="shots/final/07-island-bar.png" width="400" /> | <img src="shots/final/03-record-detail.png" width="180" /> |

## 技术要点

**零依赖绘制。** 卡通形象不是图片，是 `PoopArt.kt` 里 120×120 坐标系下的 `Path` + `cubicTo`，
用 `withTransform { translate; scale }` 缩放。24dp 的列表图标和 112dp 的主形象共用一套代码，
换尺寸不糊、不需要切图。每个形体用竖向渐变（`lerp` 出亮暗部）做体积，底部压径向阴影，主体裁出高光。

**计时为什么用前台服务。** 按下开始之后用户大概率锁屏或切走，普通 Service 会被回收。
通知用 `setUsesChronometer(true)` 让系统渲染秒数，不需要每秒 post 通知。

**结束动作为什么走 PendingIntent。** Android 10+ 限制后台启动 Activity，
但用户点击触发的 PendingIntent 属于豁免范围，通知按钮和悬浮条统一走 `PendingIntent.getActivity`。

**灵动岛的真实边界。** 参考小米澎湃 OS 与 vivo 原子岛规范：系统岛都是「摄像头居中、内容分左右两区」。
尺寸不靠猜，运行时读 `WindowInsets.displayCutout`：

```
Xiaomi 23127PN0CC / 1200×2670 / density 3.0
statusBar  = 134px (44.7dp)
cutoutRect = 563..637  → 宽 74px (24.7dp)，水平居中
```

实测 MIUI 状态栏窗口层级 `151000` 高于应用悬浮层 `111000`，**该区域收不到触摸**，
所以悬浮条只做展示，不承载按钮。要做成可交互的系统级岛，只能接厂商开放接口。

**内置更新。** 启动时静默请求 `GET /api/update/check`，有版本即弹窗；下载后按 SHA-256 校验，
通过后经 FileProvider 调起系统安装器；安装完成首次启动时 `POST /api/analytics/install` 上报一次。
接口文档见 <https://apps.01iot.top/docs>。

## 构建

```bash
# 环境：JDK 17、Android SDK Platform 36、AGP 8.13.1、Kotlin 2.2.0、Gradle 9.3.1
cd android
gradle assembleDebug      # 调试包
gradle assembleRelease    # 正式包（固定签名）
```

产物：`android/app/build/outputs/apk/release/app-release.apk`

`local.properties` 的 `sdk.dir` 需指向本机 Android SDK。

### 签名

使用 `android/keystore/poopdiary-dev.jks` 固定签名，配置在 `android/keystore.properties`。
固定签名的意义是每次构建都能互相覆盖安装，升级不至于要卸载重装。

> 这是**开发用**密钥，明文放在仓库里。正式上架请换成自己的私有 keystore 并妥善保管。

### 版本号

`versionCode` / `versionName` 在 `android/app/build.gradle.kts` 的 `defaultConfig` 里维护，
当前为 `2 / 1.0.1`。发版时必须递增 `versionCode`，服务端按整数比较判断更新。

## 目录

```
android/app/src/main/java/com/poopdiary/app/
├── MainActivity.kt          入口，edge-to-edge + 状态注入
├── data/                    模型、SharedPreferences 存储、全局状态与派生统计
├── service/                 计时前台服务、顶部悬浮条
├── update/                  更新检查、下载校验、安装、上报
└── ui/                      主题、Canvas 图形、组件、四个页面、更新弹窗
```

## 权限

| 权限 | 用途 | 拒绝后 |
|---|---|---|
| `POST_NOTIFICATIONS` | 计时通知 | 计时照常，通知栏看不到 |
| `FOREGROUND_SERVICE_SPECIAL_USE` | 后台计时 | 必须授予 |
| `SYSTEM_ALERT_WINDOW` | 顶部悬浮计时条 | 没有悬浮条，其余不受影响 |
| `REQUEST_INSTALL_PACKAGES` | 应用内更新 | 无法直接调起安装器 |

网络权限仅用于更新检查与安装上报，不上传任何记录内容——所有数据留在本机。

## 已知限制

- 悬浮条在 MIUI 上不可点击（层级所限），结束操作在通知与 App 内完成
- 提醒通知、CSV / PDF 导出尚未实现

## License

MIT
