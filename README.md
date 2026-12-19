# Saku 英语学习版

面向中文用户的 Android 英语学习工具：基于 **AnkiDroid** 的英语单词闪卡小部件、AI 英语分级阅读、英语口语练习和英语词典。

> 本项目基于开源项目 [LiebeandSkye/saku](https://github.com/LiebeandSkye/saku) v3.0.0（MIT License）改写：将原版的日语学习内容完整改为英语学习内容，并将界面本地化为简体中文。

<p align="center">
  <img src="docs/screenshots/dictionary.png" width="24%" alt="英语词典" />
  <img src="docs/screenshots/reading.png" width="24%" alt="AI 英语阅读" />
  <img src="docs/screenshots/speak.png" width="24%" alt="英语口语" />
  <img src="docs/screenshots/cards.png" width="24%" alt="单词卡片" />
</p>

## ✨ 主要功能

- **英语单词闪卡**：桌面小部件、锁屏与息屏显示，直接在桌面翻卡、评分（重来 / 硬 / 好 / 易），复习结果写回 AnkiDroid（支持 FSRS / SM-2）。
- **AI 英语分级阅读**：按 CEFR 等级（A1–C2）生成英语分级短文，可从你的 AnkiDroid 生词生成，支持点词查义、英文注音/音标、中文释义、翻译和阅读历史。
- **英语口语练习**：与 Gemini 进行英语对话，支持英语语音识别、朗读、音色与语速设置、提示词设置。
- **英语词典**：输入英语单词或中文即可查词，显示英/美音标、中文释义、例句、词形变化和常用短语；支持发音和最近搜索。
- **全中文界面**：应用内界面、提示语、设置项和默认示例均为简体中文。

## 📥 安装

1. 前往 [Releases](https://github.com/calculizen-jpg/saku-english/releases) 下载 `Saku-v3.0.0-English.apk`。
2. 在手机上安装（如系统提示，请允许「安装未知来源应用」）。
3. 打开 Saku，按引导连接 AnkiDroid 并选择牌组；在桌面添加「Saku 单词卡」小部件。

系统要求：Android 8.0（API 26）及以上；目标 SDK 35。版本号：3.0.0（versionCode 23）。

## 🛠️ 从源码构建

需要 JDK 17、Android SDK（API 35）。

```bash
./gradlew assembleDebug
```

APK 输出在 `app/build/outputs/apk/debug/app-debug.apk`。

## 🧭 与原版的主要区别

- 界面文案由日文改为简体中文，并去除原版的日语学习功能与示例。
- JLPT 等级 → **CEFR 等级**（A1–C2）。
- 假名注音 → **英语音标**（美式 / 英式）。
- Jisho 日英词典 → **英语词典**（英/美音标、中文释义、例句、词形变化、短语）。
- 日语语音 → 英语语音（美式 / 英式发音），口语对话改为英语练习。

## 📄 许可与致谢

基于 [LiebeandSkye/saku](https://github.com/LiebeandSkye/saku) 修改，遵循 MIT License，见 [LICENSE](LICENSE)。
