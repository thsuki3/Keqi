<div align="center">

<img src="https://img.shields.io/badge/Android-8.0%2B-16594E?logo=android&logoColor=white" alt="Android 8.0+">
<a href="https://github.com/thsuki3/Keqi/releases/latest"><img src="https://img.shields.io/github/v/release/thsuki3/Keqi?color=16594E&label=Release" alt="最新版本"></a>

# 课期 · Keqi

把学习通各门课的作业和考试放进一张倒计时清单。

课期是独立开发的第三方工具，与超星学习通无官方关联。

**[下载 v0.8 APK](https://github.com/thsuki3/Keqi/releases/download/v0.8/Keqi-0.8.apk)**　·　[版本记录](https://github.com/thsuki3/Keqi/releases)　·　[反馈问题](https://github.com/thsuki3/Keqi/issues)

</div>

## 目的

鉴于本人多次忘交作业的惨痛经历，遂做此软件，把所有代办的内容集合到一个窗口，方便及时查看

## 功能

功能极其简单，会汇总你待做的作业与考试，按照截止日期升序排列

会在距离截止24h，1h，10min分别提醒一次

每次打开自动更新，后台每半小时自动更新

## 下载与使用：

1. 在 [Releases](https://github.com/thsuki3/Keqi/releases/latest) 下载 APK并安装

2. 登录学习通，并完成首次同步即可

## 隐私与权限:

权限或设置 | 用途 |
| --- | --- |
| 网络访问 | 加载超星登录页、课程目录和任务列表 |
| 发送通知 | 显示新任务、截止提醒和同步异常 |
| 闹钟和提醒 | 支持精确定时。未授权时，普通提醒可能延迟 |
| 接收开机广播 | 重启后恢复任务提醒和同步计划 |
| 通知使用权（可选） | 收到学习通含「作业」或「考试」的新通知时，额外请求刷新

- 课期使用应用内 WebView 加载超星网页，登录状态和待办记录保存在本机，没有独立的课期同步服务器。

## 从源码构建

当前使用 PowerShell 脚本构建，已在 Windows、PowerShell 7 和 JDK 25 环境下验证。

1. 确保 `java`、`javac` 和 `tar` 可用。
2. 下载 Google 的 [Android SDK Platform 35](https://dl.google.com/android/repository/platform-35_r02.zip) 和 [Build Tools 35](https://dl.google.com/android/repository/build-tools_r35_windows.zip)，分别重命名为 `sdk.zip` 和 `tools.zip`，放入项目根目录。
3. 在项目根目录执行以下命令。

```powershell
./build.ps1
```

生成的安装包为 `Keqi.apk`。首次构建会在本地生成 `debug.jks`。v0.8 使用调试签名，自行构建的安装包通常无法直接覆盖 GitHub 发布版。请勿提交签名密钥。

<details>
<summary><strong>运行测试</strong></summary>

网页解析测试还需要 Node.js 和 npm。

```powershell
javac --release 8 -encoding UTF-8 -d build/test src/Rules.java src/ImportRules.java RulesTest.java
java -ea -cp build/test cn.shiguang.due.RulesTest

npm install --prefix build/domcheck --ignore-scripts --no-audit --no-fund jsdom@26.1.0
node reader.test.js
node navigation.test.js
node summary.test.js
```

</details>


