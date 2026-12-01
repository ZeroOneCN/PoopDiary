# 便便日记 · PoopDiary (Android)

原生 Kotlin + Jetpack Compose 实现的排便 / 饮食记录 App。记录布里斯托分型、当日饮食，
并按「食物标签 → 4 小时内出现稀便」做关联复查。

已在本机模拟器（1080×1920 / API 36）上编译、安装、跑通全流程。

---

## 构建与运行

```bash
# 命令行（本机 Gradle 9.3.1 + AGP 8.13.1 + Kotlin 2.2.0）
cd android
gradle assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.poopdiary.app/.MainActivity
```

或用 Android Studio 直接打开 `android/` 目录，点击 Run。

- `compileSdk / targetSdk = 36`，`minSdk = 26`
- `local.properties` 里的 `sdk.dir` 需指向本机 Android SDK

> 依赖固定在 compileSdk 36 能吃的版本组：Compose BOM `2025.06.01` + activity-compose `1.10.1`。
> 更新的 BOM（2026.x）要求 compileSdk 37 + AGP 9.1，需要同步升级 SDK Platform。

---

## 目录结构

```
app/src/main/java/com/poopdiary/app/
├── MainActivity.kt              入口，edge-to-edge + 主题 + 状态注入
├── data/
│   ├── Models.kt                数据模型、布里斯托定义、时间格式化
│   ├── Store.kt                 SharedPreferences + JSON 持久化
│   └── AppState.kt              唯一数据源 + 所有派生统计 + 首次演示数据
└── ui/
    ├── Theme.kt                 配色、字体、三档语义色
    ├── PoopArt.kt               7 种便便的 Canvas 手绘实现（核心）
    ├── Components.kt            卡片、胶囊、标签、自绘图标、主按钮
    ├── Root.kt                  Scaffold + 底部导航
    └── screens/
        ├── HomeScreen.kt        今日概览 + 最近记录
        ├── LogScreen.kt         分型选择 + 补充信息 + 保存
        ├── FoodScreen.kt        饮食时间轴 + 添加弹窗 + 关联提示
        └── InsightScreen.kt     一周条 / 分布 / 热力 / 小结
```

## 功能

| 模块 | 说明 |
|---|---|
| 首页 | 今日状态、连续打卡、本周次数、平均分型、最近记录（左滑删除） |
| 计时 | 一键开始，前台服务常驻，锁屏/切后台不中断，结束后自动带入记录页 |
| 灵动岛 | 贴在状态栏/挖孔位置的悬浮胶囊，左图标 + 右等宽数字（需「显示在其他应用上层」） |
| 记录 | 7 张一行一张的矩形分级卡、时间可自定义补记、量/颜色/感受单行可选、用时自动带入 |
| 饮食 | 三餐时间轴、多选标签、食物-症状关联提示 |
| 趋势 | 一周条、分型分布、4 周热力、平均用时、自动小结 |

## 权限说明

| 权限 | 用途 | 拒绝后的表现 |
|---|---|---|
| `POST_NOTIFICATIONS` | 计时通知 | 计时照常，但通知栏看不到 |
| `FOREGROUND_SERVICE_SPECIAL_USE` | 后台计时 | 必须授予，否则无法常驻 |
| `SYSTEM_ALERT_WINDOW` | 顶部悬浮计时条 | 只是没有悬浮岛，其余不受影响 |

## 关键实现

**卡通形象全部是代码画的。** `PoopArt.kt` 在固定 120×120 坐标系里用 `Path` + `cubicTo`
拼出轮廓，再用 `withTransform { translate; scale }` 缩放，所以 24dp 的列表图标和
112dp 的主形象共用同一套代码，换尺寸不糊、不需要切图。

为了不画成「一张贴纸」，每个形体都用竖向渐变（`lerp` 出亮部与暗部）做出体积，
底部压一层 `radialGradient` 地面阴影，主体用 `clipPath` 裁出左上高光。

7 个分型各有独立轮廓与表情：

| 型 | 形状 | 表情 |
|---|---|---|
| 1 | 三颗分离硬球 | 皱眉下垂 |
| 2 | 结块香肠（多个椭圆叠） | 平嘴 |
| 3 | 三层体 + 裂纹线 | 中性微笑 |
| 4 | 三层体 + 高光腮红 | 大笑 |
| 5 | 扁平软块 | 微笑 |
| 6 | 宽穹顶 + 滴落 | 皱眉 |
| 7 | 水洼 + 涟漪 | xx 眼 |

**灵动岛为什么长这样。** 参考两份厂商规范：
[小米澎湃 OS 摘要态设计规范](https://dev.mi.com/xiaomihyperos/documentation/detail?pId=2143)
和 [vivo 原子通知/原子岛](https://dev.vivo.com.cn/documentCenter/doc/896)。
两家的系统岛都是**摄像头居中、内容分左右两区**：

- 小米「大岛」：A 区（摄像头左）= 图标 + ≤4 字短文本；B 区（摄像头右）支持等宽数字组件，
  明确用于倒计时/正计时。本项目的「左图标 + 右 `mm:ss`」即对齐该模板。
- vivo「原子岛」：左岛 = 图标 + 文本，右岛 = 数字/进度/律动动画。

因此悬浮胶囊不是「一条居中的横幅」，而是**贴合屏幕顶端、与挖孔对齐的左右分区结构**。
尺寸不靠猜，运行时从 `WindowInsets.displayCutout` 读真实挖孔：

```
本机实测（Xiaomi 23127PN0CC / 1200×2670 / density 3.0）
statusBar  = 134px (44.7dp)
cutoutRect = 563,0 → 637,0   即宽 74px (24.7dp)，水平居中于 x=600
```

于是胶囊定为 **126 × 38dp**：宽度对齐 MIUI 自带秒表岛的实测值（截图量得 380 × 104px），
高度比官方高 3dp —— 两端是真正的半圆端，做矮了会被看成一圈圆角矩形。
**不画描边**：1dp 硬边会把胶囊框出「边框感」，圆弧立刻不明显，改用 0.8dp、8% 白的
顶部高光代替。

内部布局照抄官方：图标中心距胶囊左缘 18dp，等宽数字右对齐、右侧留 8dp，
数字起点必须落在挖孔右边界之外，否则第一位数字会被摄像头开孔切掉。

宽度还有一个外部约束：状态栏的信号/电量/网速图标由 SystemUI 绘制且层级更高，
胶囊必须落在它们之间。本机左侧图标群止于 x≈390、右侧起于 x≈815。

**这里有一个绕不过去的限制。** 真正的系统级灵动岛由 SystemUI 绘制，第三方 App
只能做到「视觉位置一致」。实测 MIUI 的状态栏窗口层级为 151000，高于应用悬浮层的
111000，所以**状态栏那一条区域收不到触摸事件**——胶囊内的按钮点了没反应。
因此岛被设计成纯 HUD（只显示，不承载交互），结束动作放在通知按钮和 App 内的计时卡片上。
要做到点击可用，只能接小米超级岛 / vivo 原子岛的开放接口（上面两份文档），
那需要厂商账号与应用审核。


**计时为什么用前台服务。** 用户按下开始之后大概率锁屏或切走，普通 Service 会被回收。
通知用 `setUsesChronometer(true)` 让系统渲染秒数，不需要每秒 post 通知。

**结束动作为什么走 PendingIntent 而不是直接 startActivity。** Android 10+ 限制后台启动
Activity，但授予了 SYSTEM_ALERT_WINDOW 的应用、以及用户点击触发的 PendingIntent 属于
豁免范围，所以通知按钮和悬浮岛暂停键都统一走 `PendingIntent.getActivity`。

**关联算法。** 取近 7 天所有 6–7 型记录，往前回溯 4 小时找带「辛辣 / 生冷 / 酒精 / 油炸」
标签的饮食，命中即计一次。阈值 4 小时对应胃排空 + 小肠转运的大致窗口。

**持久化。** 记录量级是每天几条，用 SharedPreferences 存 JSON 数组比 Room 省事得多，
冷启动直接读、写入即落盘。

## 已知未做

- 悬浮岛位置固定，没有做拖拽
- 打卡热力按周分块但没做月份切换
- 没有导出（CSV / 给医生看的 PDF）
- 没有提醒通知（比如「两天没记录了」）

## 设计稿

同目录上一级有 `poop-diary-design.html`（四屏视觉稿）和 `logo.html`（LOGO 规范）。
