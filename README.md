# 诗文

一款安静的古典诗文阅读应用（Android）。

以「诗文 · 章句 · 典籍」三条线组织内容，提供横竖排阅读、译文注解赏析、云端与本地收藏、锁屏诗文、桌面小部件、古风海报分享与 AI 问答。

## 功能特性

| 模块 | 说明 |
|---|---|
| 首页 | 诗文 / 章句 / 典籍 三个分类，切换顺滑，列表滚动有入场动画 |
| 阅读 | 横排、竖排两种版式；字号、字距、行距可调；原文、译文、注解、赏析四栏对照 |
| 翻章 | 竖排章尾右滑、章首左滑；横排章尾上滑、章首下拉；短章同样支持 |
| 典籍 | 诗经、楚辞、论语、四书五经逐章阅读 |
| 检索 | 诗文搜索、按朝代与体裁筛选章句、汉字词典与词句释义 |
| 收藏 | 云端收藏、生字收藏、本地收藏三类，支持多端同步与导出 |
| 问 AI | 译文、注解、赏析与自由问答，点开哪个页签才请求哪一项 |
| 锁屏 | 时间、日期与诗文构成的锁屏界面，跟随系统息屏 |
| 海报 | 本地生成的古风长图：八款纸纹背景、可换主题、印章落款，保存到相册 |
| 小部件 | 桌面展示每日诗文 |

## 技术栈

| 项 | 选型 |
|---|---|
| 语言 | Kotlin |
| UI | AppCompat + Material Components + RecyclerView；首页框架、锁屏与液态玻璃 Tab 使用 Jetpack Compose |
| 构建 | Gradle 8.13 + AGP 8.13 + Kotlin 1.9.23，JDK 17 |
| SDK | minSdk 21 / targetSdk 28 / compileSdk 36 |
| 打包 | R8 仅做代码与资源收缩，不混淆，类名方法名保持明文 |
| 网络与存储 | 原生 HTTP 封装；SharedPreferences + SQLite |

## 工程结构

```
source/
├─ app/
│  ├─ build.gradle.kts        版本、签名、打包与依赖配置
│  ├─ proguard-rules.pro      收缩规则
│  └─ src/main/
│     ├─ java/app/errang/com/poems/
│     │  ├─ app/              首页框架、列表、分类与动效
│     │  ├─ poems/            诗文列表、阅读、详情与海报
│     │  ├─ books/            典籍分类、目录与正文
│     │  ├─ main/             搜索、筛选、词典、设置与账户
│     │  ├─ screenlocker/     锁屏界面与保活
│     │  ├─ gateway/          网络接口与页面装配
│     │  └─ data/ core/ widget/ appwidget/
│     ├─ res/                 布局、图形、配色与海报背景
│     └─ assets/              字体、词典与协议页面
├─ build.gradle.kts / settings.gradle.kts / gradle.properties
└─ build.ps1                  本地发布脚本
```

## 从源码构建

准备 JDK 17、Android SDK（platform 36、build-tools 36.1.0）与 Gradle 8.13。

1. 自备签名文件，把 `app/build.gradle.kts` 中 `signingConfigs` 的 `storeFile`、`storePassword`、`keyAlias`、`keyPassword` 改成自己的配置（仓库不包含任何签名文件）。
2. 工程路径含中文时，AGP 会拦截，`gradle.properties` 已设 `android.overridePathCheck=true`；若本机 Kotlin 编译守护进程不可用，请先把工程映射到纯英文盘符再构建。

```powershell
subst V: "<工程目录>"
& <gradle>\bin\gradle.bat -p V:\source :app:assembleRelease
subst V: /D
```

产物在 `source/app/build/outputs/apk/release/`。

## 隐私

- 应用申请的权限与用途见应用内「隐私协议」「用户协议」。
- 阅读、收藏等数据默认保存在本机；登录后收藏会同步到云端。
- AI 功能仅上传所问的诗文与问题文本。

## 声明

- 诗文内容来自公开古籍资料与第三方内容接口，仅供学习交流；如有版权问题请联系处理。
- AI 生成的译文、注解、赏析仅供参考，不代表原文定论。
- 本仓库未附带开源许可协议，如需转载或二次分发请先与作者联系。
