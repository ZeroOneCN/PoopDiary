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
| 悬浮窗 | 可拖拽的计时卡片，随时点结束 / 取消，位置自动记住 |
| 记录 | 7 张矩形分级卡、时间可自定义补记、量 / 颜色 / 感受单行可选 |
| 饮食 | 三餐时间轴、多选标签、食物—症状关联提示 |
| 趋势 | 一周状态条、分型分布、4 周热力、平均用时、自动小结 |
| 排行 | 按城市定位的实时在线人数、今日次数、七型分布、城市热度与便友榜 |
| 更新 | 启动静默检查，发现新版本弹窗，下载校验后调起系统安装器 |

## 截图

| 计时中 | 悬浮窗 | 记录详情 |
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

**悬浮窗的来历。** 早期版本把计时做成贴状态栏的胶囊，参考小米澎湃 OS 与 vivo 原子岛规范：
尺寸不靠猜，运行时读 `WindowInsets.displayCutout`。实测 MIUI 状态栏窗口层级 `151000`
高于应用悬浮层 `111000`，**该区域收不到触摸**，胶囊只能看不能点。1.0.2 起改为可拖拽的
普通悬浮窗（`TimerOverlay`），按钮走 `PendingIntent` 回到 Activity，位置写入
SharedPreferences，下次计时沿用。

**排行榜怎么算。** 计时开始后客户端创建服务端会话，每分钟一次心跳；超过 3 分钟没有心跳
就不再计入「正在拉」。记录保存后上报分型、量、感受与用时，服务端按城市聚合出今日人数、
次数与七型分布。设备首次启动生成随机 ID，游客即可上榜；设置昵称后返回 8 位同步码，
换手机输入同步码即可把身份和统计数据接过去。定位只解析到城市，不保存经纬度。

**排行榜服务。** 后端是仓库内的 `server/server.mjs`，零第三方依赖，只用 Node 自带的
`http` 与 `node:sqlite`（Node 22+）。数据落在 `server/poop.db`，已加入 `.gitignore`。

```bash
node server/server.mjs                    # 默认 0.0.0.0:8787
PORT=9000 DB_FILE=/data/poop.db node server/server.mjs
```

接口：`POST /api/poop/session`（start / ping / end / cancel）、`POST /api/poop/record`、
`POST /api/poop/account`、`GET /api/poop/board`、`GET /healthz`。
手机只上报城市级位置：优先用系统 Geocoder，失败时把最近一次坐标交给服务端用 OSM
Nominatim 反查，再失败才退回出口 IP。

本地联调（真机）：

```bash
node server/server.mjs
adb reverse tcp:8787 tcp:8787
cd android && gradle assembleDebug   # 调试包默认访问 127.0.0.1:8787
```

正式包默认访问 `https://apps.01iot.top`，可用 `-PpoopApiBase=https://your.host` 覆盖；
把 `/api/poop/` 反向代理到本服务即可。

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
| `SYSTEM_ALERT_WINDOW` | 悬浮计时窗 | 没有悬浮窗，其余不受影响 |
| `ACCESS_COARSE_LOCATION` | 排行榜城市归属 | 退回按出口 IP 判断 |
| `REQUEST_INSTALL_PACKAGES` | 应用内更新 | 无法直接调起安装器 |

网络仅用于更新检查、安装上报，以及排行榜的匿名统计（城市级位置、分型、用时）。
便便记录、饮食记录全部留在本机；排行榜只接收分型、量、感受、用时与城市名，不接收文字内容。

## 已知限制

- 排行榜的「正在拉」依赖计时期间的心跳，计时结束后不再计入
- 部分国产 ROM 的 Geocoder 不可用，此时按出口 IP 判断城市，精度可能落到省
- 提醒通知、CSV / PDF 导出尚未实现

## License

MIT
