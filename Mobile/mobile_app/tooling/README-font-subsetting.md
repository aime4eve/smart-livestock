# NotoSansSC 字体子集化

## 背景（GitLab issue #4）

`assets/fonts/NotoSansSC-*.ttf` 原为全量 TTF（每字重约 10.5MB，共 31.6MB）。
Flutter Web CanvasKit 渲染没有 CJK 回退字体，首访冷缓存要把全部字体下载完
中文才绘制，慢链路下表现为长时间整页空白。子集化后每个字重约 0.34MB，
文件名不变，`pubspec.yaml` 无需改动。

## 何时重跑

新增含**生僻字**的界面文案后（`lib/l10n/app_zh.arb` / `app_en.arb`，或 dart
代码里的硬编码中文字符串）需要重跑，否则新字符在 Web 端显示不出来
（Android/iOS 有系统回退字体，不受影响）。

守卫测试 `test/assets/font_subset_guard_test.dart` 只拦体积回归；字符覆盖
靠本脚本全量扫描源文件保证。

## 重跑方法

```bash
cd Mobile/mobile_app
python3 tooling/subset_fonts.py
```

要求 `pip install fonttools`（pyftsubset 同发行版）。

**前置条件**：`tooling/font-sources/` 下需放置**全量**（未子集的）
NotoSansSC-{Regular,Medium,Bold}.ttf（git 忽略，不入库）。当前这份已就位；
若丢失，从 Google Fonts 下载 Noto Sans SC 静态 TTF 放回即可。
脚本**不会**用 assets/ 里已有的子集字体做源——那会冻结字形覆盖，新增
字符永远进不来。

脚本行为：

1. 扫描 `lib/**/*.dart` + `test/**/*.dart` + `integration_test/**/*.dart`
   + `lib/l10n/app_zh.arb` + `lib/l10n/app_en.arb`（en 里的中文键值同样
   收录）+ `web/index.html`，收集全部字符。test/ 也要扫：widget/golden
   测试会用打包字体渲染 fixture 中文，缺字形会表现为 golden 像素差。
2. 合并固定补充集（可打印 ASCII、CJK 标点、全角形式、常用符号），去重后
   写入 `tooling/font_charset.txt`。
3. 从 `tooling/font-sources/` 的全量字体对三个字重生成子集，写入
   `assets/fonts/`（文件名不变，`--name-IDs='*'` 保留 name 表，family
   name 不变；`--layout-features='*'` 保留整形特性）。
4. 逐字重校验：family name 完好、体积 <2MB、全量字体支持的字符零丢失
   （emoji 等全量字体本就不含的字符交给系统回退，不计入）。

## 注意

- 子集后缺字形的表现：CanvasKit 下对应字符不绘制（Web），原生端走系统
  字体回退正常显示。因此发版前若改动中文文案，建议顺手重跑一次。
- `font_charset.txt` 是脚本产物，随脚本一起入库，便于 diff 审查每次新增
  的字符。
