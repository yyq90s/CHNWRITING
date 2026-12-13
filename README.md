# Hanzi Writing（中文书写学习 APP）

一款给外国学习者用的安卓平板 APP：看笔顺动画、描红、默写，系统逐笔判断对错，并按间隔复习安排复习。界面为英文，只教简体字，完全离线。

设计文档：https://claude.ai/artifact/Da4hwJ63qXwER8rXMrUe5U

## 目前状态（技术验证版 0.1.0）

| 部分 | 状态 |
| --- | --- |
| `hanzi-core`：笔画判定、书写会话、复习调度、自定义文本拆字、整篇默写（分段与四级提示） | 已完成，25 个单元测试通过 |
| `app`：平板界面（首页、HSK 字表、自定义文本、整篇默写、学习页、结果页、进度页） | 代码已写完，**尚未在 Android Studio 编译或真机运行过** |
| 笔画与字典数据 | 9574 个字，HSK 3.0 一至三级 900 字全部覆盖 |

## 编译运行

1. 用最新版 Android Studio 打开本目录（需要 JDK 17+、Android SDK 37）。
2. 等 Gradle 同步完成后，选择平板模拟器或连接平板，运行 `app`。
3. 第一次编译时，Gradle 任务 `expandHanziData` 会把 `data/hanzi.tsv.gz` 展开成每字一个的 JSON 资源。

只跑核心逻辑的单元测试：

```
./gradlew :hanzi-core:test
```

## 目录结构

```
app/          安卓界面（Kotlin + Jetpack Compose）
hanzi-core/   纯 Kotlin 核心逻辑，不依赖安卓，可单独测试
data/         打包好的字数据 hanzi.tsv.gz（由 tools/build_data.py 生成）
tools/        数据生成脚本
licenses/     第三方数据的许可证
```

## 笔画判定原理

用户每写完一笔（抬笔时），把这一笔和标准笔画的“中线”比较：平均距离、起点终点、方向、形状（归一化后的 Fréchet 距离）、长度。不合格时给出具体原因：方向反了、笔顺错了、太短、位置不对、形状不对。思路参考 Hanzi Writer（MIT）。宽严分三档：Beginner / Standard / Strict。

## 数据来源与许可证

| 数据 | 许可证 |
| --- | --- |
| 笔画轮廓与中线：[Make Me a Hanzi](https://github.com/skishore/makemeahanzi)，经 [hanzi-writer-data](https://github.com/chanind/hanzi-writer-data) 整理 | Arphic Public License（`licenses/ARPHICPL.TXT`） |
| 拼音、释义、部首：Make Me a Hanzi `dictionary.txt` | LGPL v3+（`licenses/makemeahanzi-LGPL.txt`） |
| HSK 3.0 字表：[ivankra/hsk30](https://github.com/ivankra/hsk30) | MIT（`licenses/hsk30-MIT.txt`） |

重新生成数据见 `tools/README.md`。
