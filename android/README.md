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

## 关键实现

**卡通形象全部是代码画的。** `PoopArt.kt` 在固定 120×120 坐标系里用 `Path` + `cubicTo`
拼出轮廓，再用 `withTransform { translate; scale }` 缩放，所以 24dp 的列表图标和
112dp 的主形象共用同一套代码，换尺寸不糊、不需要切图。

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

**关联算法。** 取近 7 天所有 6–7 型记录，往前回溯 4 小时找带「辛辣 / 生冷 / 酒精 / 油炸」
标签的饮食，命中即计一次；累计 ≥1 次就在饮食页弹提示。阈值是 4 小时，因为胃排空 +
小肠转运大致落在这个窗口。

**持久化。** 记录量级是每天几条，用 SharedPreferences 存 JSON 数组比 Room 省事得多，
冷启动直接读、写入即落盘。

## 已知未做

- 时间只能记「现在」，还没做补记历史时间的选择器
- 打卡热力按周分块但没做月份切换
- 没有导出（CSV / 给医生看的 PDF）
- 没有提醒通知

## 设计稿

同目录上一级有 `poop-diary-design.html`（四屏视觉稿）和 `logo.html`（LOGO 规范）。
