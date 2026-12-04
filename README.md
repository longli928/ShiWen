<p align="center">
  <img src="screenshots/app_icon.png" width="96" height="96" alt="诗文">
</p>

<h1 align="center">诗文</h1>

<p align="center">不变的只有星辰大海诗和远方</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-5.0%2B-%233DDC84?logo=android&logoColor=white" alt="Android 5.0+">
  <img src="https://img.shields.io/badge/Kotlin-1.9-%237F52FF?logo=kotlin&logoColor=white" alt="Kotlin 1.9">
  <img src="https://img.shields.io/badge/Compose-UI-%234285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  <img src="https://img.shields.io/badge/License-MIT-%234B8BBE" alt="License MIT">
</p>

<p align="center">
  <img src="screenshots/poster-saved.jpg" width="300" alt="诗文 · 海报">
</p>

《诗文》是一款简洁轻量的古诗文阅读应用，支持  **Android 5.0（API 21）及以上**系统。

本项目基于原作者 **@devilist01** 开发的《古诗文》（商店版 1.3.2，包名 `app.errang.com.poems`）的反编译产物，将界面、业务逻辑与网络层完整重写为 Kotlin 工程。重写版包名 `com.ShiWen`，界面风格与交互流程沿用原版。

---

## 预览

| 首页 · 诗文 | 首页 · 一首 | 阅读 · 横排 | 阅读 · 竖排 |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/poems.jpg" width="180" alt="首页 · 诗文"> | <img src="screenshots/onepoem.jpg" width="180" alt="首页 · 一首"> | <img src="screenshots/read-horizontal.jpg" width="180" alt="阅读 · 横排"> | <img src="screenshots/read-vertical.jpg" width="180" alt="阅读 · 竖排"> |
| 夜间模式 | 海报预览 | 诗笺锁屏 | 桌面小部件 |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/night.jpg" width="180" alt="夜间模式"> | <img src="screenshots/poster-preview.jpg" width="180" alt="海报预览"> | <img src="screenshots/lock.jpg" width="180" alt="诗笺锁屏"> | <img src="screenshots/widget.jpg" width="180" alt="桌面小部件"> |

---

## 功能特性

| 模块 | 说明 |
| :--- | :--- |
| **首页** | 诗文、章句、典籍三类内容，切换顺滑，列表滚动有入场动效 |
| **阅读** | 横排、竖排两种版式，字号、字距、行距均可调节；原文与译文、注解、赏析并列对照 |
| **翻章** | 左右或上下滑动即可翻章，长篇短篇都能顺畅衔接 |
| **典籍** | 诗经、楚辞、论语、四书五经，可从目录直达任意篇目 |
| **检索** | 按关键词检索诗文，按朝代、体裁筛选章句，内置汉字词典可查字义与词句 |
| **收藏** | 云端收藏、生字收藏、本地收藏三类，登录后可多端同步，也支持导出 |
| **问 AI** | 译文、注解、赏析与自由问答，选中内容即可追问 |
| **锁屏** | 时间、日期与诗文组成的锁屏，随系统息屏，点亮即见 |
| **海报** | 一键生成古风长图，可换纸纹主题、加印章落款，直接保存到相册 |
| **小部件** | 桌面展示每日诗文 |

---

## 数据来源

| 数据 | 来源 |
| :--- | :--- |
| 诗文、章句、典籍正文与作者、朝代、体裁等信息 | ChinesePoetry（[chinesepoetry.space](https://www.chinesepoetry.space/)），主站不可用时自动切换至自建备用接口 |
| 作者头像 | 古文岛 |
| 锁屏与桌面小部件的每日一句 | 今日诗词（[jinrishici.com](https://www.jinrishici.com/)） |
| 译文、注解、赏析与 AI 问答 | 自建 AI 服务 |
| AI返回内容 | DeepSeek、GLM、Gemini |
| 正文与海报字体 | [霞鹜新致宋（LXGW Neo ZhiSong）](https://github.com/lxgw/LxgwNeoZhiSong)，作者 lxgw |
| 离线词典 | 应用内置词库 |

---

## 技术栈

| 项 | 选型 |
| :--- | :--- |
| 语言 | Kotlin |
| UI | AppCompat + Material Components + RecyclerView；首页框架、锁屏与液态玻璃 Tab 使用 Jetpack Compose |
| 构建 | Gradle 8.13 + AGP 8.13 + Kotlin 1.9.23，JDK 17 |
| SDK | minSdk 21 / targetSdk 28 / compileSdk 36 |
| 打包 | R8 仅做代码与资源收缩，不混淆，类名方法名保持明文 |
| 网络与存储 | 原生 HTTP 封装；SharedPreferences + SQLite |

---

## 工程结构

```
.
├─ .github/workflows/release.yml  GitHub Actions 发布构建
├─ source/                    Android 工程（Gradle 根目录）
│  └─ app/
│     ├─ build.gradle.kts     版本、打包与依赖配置
│     ├─ proguard-rules.pro   收缩规则
│     └─ src/main/
│        ├─ java/app/errang/com/poems/
│        │  ├─ app/           首页框架、列表、分类与动效
│        │  ├─ poems/         诗文列表、阅读、详情与海报
│        │  ├─ books/         典籍分类、目录与正文
│        │  ├─ main/          搜索、筛选、词典、设置与账户
│        │  ├─ screenlocker/  锁屏界面与保活
│        │  ├─ gateway/       网络接口与页面装配
│        │  └─ data/ core/ widget/ appwidget/
│        ├─ res/              布局、图形、配色与海报背景
│        └─ assets/           字体、词典与协议页面
├─ screenshots/               应用图标与预览截图
├─ README.md
└─ LICENSE
```

---

## Release 构建

仓库内置 GitHub Actions 工作流 [`.github/workflows/release.yml`](.github/workflows/release.yml)：在 Actions 页面手动触发，或推送 `v*` 标签时自动构建 release APK，产物以 `ShiWen-<versionName>.apk` 上传，标签构建会自动附到对应 Release。

构建使用仓库 Secrets 中的签名配置（Settings → Secrets and variables → Actions）：

| Secret | 说明 |
| :--- | :--- |
| `SIGNING_KEY_STORE_BASE64` | keystore（.jks）文件的 Base64 内容 |
| `SIGNING_STORE_PASSWORD` | keystore 库密码 |
| `SIGNING_KEY_ALIAS` | 密钥别名 |
| `SIGNING_KEY_PASSWORD` | 密钥密码 |

签名读取顺序为：环境变量 → 本机 keystore 文件 → debug 签名。未配置任何签名时仍可构建，APK 使用 debug 签名，便于直接跑起来查看效果。

---

## 隐私

- 应用申请的权限与用途见应用内「隐私协议」「用户协议」。
- 阅读、收藏等数据默认保存在本机；登录后收藏会同步到云端。
- AI 功能仅上传所问的诗文与问题文本。

---

## 声明

- 本项目为个人学习性质的重写实现，与原版应用的作者及发布方无关。
- 诗文内容版权归原作者与内容提供方所有，本仓库仅提供阅读工具，不作商业用途；如有版权问题请联系处理。
- AI 生成的译文、注解、赏析仅供参考，不代表原文定论。

---

## 开源许可

本仓库代码以 [MIT 许可证](LICENSE) 发布。

第三方内容与资源遵循各自许可：诗文数据版权归原内容提供方所有；内置字体「霞鹜新致宋」遵循 IPA Font License 1.0。

---

## 致谢

| 类别 | 致谢对象 |
| :--- | :--- |
| 原作者 | **@devilist01** —— 原版《古诗文》应用的作者，本项目的架构与交互均源于其作品 |
| 数据与内容 | **ChinesePoetry**（诗文数据）、**古文岛**（作者头像）、**今日诗词**（每日一句） |
| 字体 | **霞鹜新致宋** 作者 lxgw |
| 代码实现 | **DeepSeek**、**ChatGPT**、**GLM** 等大模型在重写与排错过程中提供了大量协助 |

谨向以上作者与服务提供方致以诚挚谢意。
