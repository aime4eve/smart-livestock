# 主 TODO 清单（2026-12-20 起）

> 唯一权威清单；完成即勾销并注明日期。格式：`# [归属/触发] 事项 —— 备注`。
> 生成背景：#141 产品化 + 标定生命周期 P1a/P1b 收口期。

## A · 在途（本会话执行中）

- [x] 1（2026-12-20 完成）. [主智能体] T15 标定总览改造（A3 数据源切换 + A3 遗留优化合流 + 失效警示）——执行中
- [x] 2（2026-12-20 完成）. [主智能体] T16 端到端走查（Playwright 需会话重启加载 MCP；或人工走 dev）+ verify_claims 零 FAIL
- [x] 3（2026-12-20 完成：T15 !121 / T16 冒烟+走查顺延重启 / T17 precheck🟢+合并 fa258385）. [主智能体] T17 收尾：precheck → MR（P1b）→ 合并 → dev 部署；含 A5/A6 两个小 commit
  - A5：#142 fence PUT expectedVersion 装箱缺陷（一行 Objects.equals 级）
  - A6：DEFAULT 行 `eStaticM=null` 但 source=MODEL_DEFAULT 的展示口径微瑕

## B · test 部署批（T17 完成后，等用户通知部署）

- [x] 27. [前端小改进] picker EUI 搜索（2026-12-21 !125：搜索框+尾 6 位 endsWith+名称子串）（用户 2026-12-20 实测 `0fb98f`/355 找不到设备——picker 无 EUI 查询；临时绕行=API 直建会话）

- [x] 4. [用户通知→主智能体] test 上线（2026-12-20：P1a+P1b+DL-1 修复全上，前端 md5 双验）：后端（P1a+P1b）+ **前端两版一起**（test 现为 b922 旧包，缺 !117 校准 UI 与 lifecycle P1b）
- [x] 5. [主智能体] enforce=on 活体观测（2026-12-20：409 双语文案 + force-bind 201 豁免链实证，演练清理完毕回 off）：三路 409 + 引导跳转 + 双语文案（顺带补 T13 顺延项）；**灰度时机由用户拍**
- [x] 6. [主智能体] grandfather 抽验（2026-12-21：9/11 ACTIVE 绑定无有效会话，enforce=off 不受影响——与 off 集成套件一致）：enforce=on 后既有绑定不受影响（spec §4.1）抽一条
- [x] 7. R1.5（2026-12-21 全收：第一态 UI 验证+R1.5-D1 !124 修复；第二态=会话 #6 finish→E 15→7.13→护栏 [7.5,30]→[3.57,14.26]→25 出界 400 拒绝 API 实证；UI 失效态三件套由 widget 测试覆盖；override 已清除恢复基线 7.13）
- [x] 8. A-M2 会话流走查（2026-12-22 关闭：QA 正在 App 上执行标定全流程，涵盖此走查——B9 会话全流程含放弃收口已在 ZCode QA 验收通过）
- [x] 9. [主智能体] ZCode lifecycle 集成测试（2026-12-20/21 两轮完成：W1/W2 通过、D-W1 P2 已修在途 !123、DL-2 澄清=设计口径（91=TRACKER 型 MISSING，463 含胶囊）、W3② 转产品项 #28）
- [ ] 10. [观察] P6 现场证明：gnss-only 开 on 后观察是否有设备自然落 rank 3（LBS 帧被滤 → CALIBRATION_POINT 难点亮）——可能无需专门找设备

- [ ] 28. [产品打磨·P3] M1 行增加"会话进行中"徽标 + M2 只读入口（O-UI；另：会话 liveStats 与 DB 持久列 frame_count 的差异曾致误读，入口设计时一并展示实时值）
- [x] 29. [设备侧观察] 355（2026-12-21 解除：设备在线、会话 #4 健康——"0 帧"系读 DB 持久列非实时统计的误读；实时 9/20 帧、P90 18.6 m、距锚 3.5 m，预计 10h 内达标）

- [x] 30. picker 进行中标识（2026-12-21 !126：hasActiveSession 字段 + 橙色 pill + QA B7 验证通过；409 文案走既有 MessageSource 链路）
- [x] 31. #134（2026-12-21 全收：①症状1=符合设计 ②farm 8 时区已修 UTC→Asia/Shanghai ③症状2=!128→!129 v2 Eager 识别器修复，QA A5 真实触摸流翻绿；QA 验收整体通过）
- [x] 32. 红色图标修复（2026-12-21 !127：healthAlerts 白名单化六类临床告警 + WATCH→橙 + QA A1/A2/A3 四头 NORMAL 实证通过）
- [x] 33. b938 QA 正式验收通过（2026-12-21：A5 经 !129 v2 翻绿；!126/!127/farm 8/标定体系全过；TestFlight 解锁——发布由 ZCode 按提示词执行 docs/testing/zcode-qa-acceptance-testflight-prompt-2026-12-21.md）；**TestFlight 已发：v1.0.1-b922 VALID（2026-12-21 19:07:53，用户拍板版本组合，内部测试组自动可见；发布记录 docs/testing/2026-12-21-b922-testflight-release-record.md；**用户 2026-12-21 确认 TestFlight 安装包冒烟通过——发布收口**；What to Test 纯 ASCII 稿待用户网页粘贴）**

## C · 外部依赖批（等用户/现场/硬件团队）

- [x] 11. [用户] **B5 SLA 数字拍板**（2026-12-21：**P95 ≤ 5 分钟**——从越界 GPS 帧到首帧告警送达，95% 出栏事件 ≤5 min；用户确认）
- [x] 12. [主智能体] #75 承诺表回填（2026-12-21：实测数据+分级时限+SLA 达成分析已发议题评语——平台侧 ~30s 远优于 5min，上行黑窗唯一超标 6-8×）（SLA 拍板后，把实测结果回填议题 #75）
- [x] 13. [用户排期] 杠杆 B 设计文档（2026-12-21 完成：`docs/superpowers/specs/2026-12-21-leverage-b-push-ingestion-design.md`——两阶段：Phase 1 生产铺开 30s 节拍（配置即得，dev/test 已跑通）+ Phase 2 TB webhook 唤醒排空（单写者不变，§2 合规）；实测 P50 159s→16.9s（Phase 1）→<10s（Phase 2 目标）；OQ-1/OQ-2 待用户/平台团队裁决）
- [x] 14. 512 恢复（2026-12-22 确认：17 帧/48h、hdop 100%、位置距簇 5.7-7.7 m；会话 #18 已建 @103 点，重标定中——帧率 0.35/h 约 50h 达标，E 预期从 48.77 降到 ~5-10 m）
- [ ] 15. [用户转达→硬件团队] B2：新硬件静态误差重尾（P90 134–182 m、HDOP 失真 0.92/位置飘 283 m、512 TB 载荷缺 hdop 键）——数据在 `docs/testing/2026-12-19-p1a-verification-report.md` §1
- [ ] 16. [设备团队] B6：上行黑窗固件问题（fb98e 两次出栏 30–40 min 零帧，SLA 第一阻断项）
- [ ] 17. [用户指令] C4：86/223 生产发布（#141 全部 + lifecycle）——**建议等 #15 有结论**（否则新硬件 50 m 钳顶常态化上线）

## D · 排期批（P2 与后续）

- [ ] 18. [语料积累后] C1：Web W1/W2（校准总览/详情桌面端）
- [ ] 19. [语料积累后] C2：HDOP 分档标定（E 按 HDOP 档实测，替代 1.0/1.5/3.0 系数表）
- [ ] 20. [评估后] C3：P6 灰度全量评估（现仅 test 单环境 on）
- [x] 21. 三层架构（2026-12-22 确认关闭：核心语义已由 #141 + lifecycle 实质落地，详见 TODO 早前更新——原始层 gps_logs+GNSS 指示器、判定层 livestock_movement_logs、结果层围栏引擎+E 三层值、驻留段=标定会话+滑窗+变点）
- [x] 22. [另立工单] DeviceLicenseJpaTest 夹具债（2026-12-21 !125：自建租户+createdAt 真库断言修复，远程首绿）（硬编码 tenant_id=7 无种子，testbed 持久库跑必挂——改用 tenant 1 或测试内自建）

## E · 维护批（随手/收口时）

- [x] 23. [主智能体] lessons-learned 沉淀（2026-12-21：#29-34 六条入库——testbed 持久/JPA 缓存/多构造器/视图列序/git add 圈定/回填断言）：①共享 testbed DB 跨 run 持久（新集成测试自建设备高位 id）②JPA 一级缓存 vs @Modifying 需 flushAutomatically+clearAutomatically ③多构造器必须 @Autowired（!115 事故）④CREATE OR REPLACE VIEW 只能尾加列（canonical 视图事故）⑤git add 路径圈定防漏（T3/T4 两次）⑥文字回填必须锚点 assert + grep 双验（P-j 事故）
- [x] 24. [用户裁决] 脏文件（2026-12-21：AGENTS.md 本就干净；build.number 938 随部署提交）（会话前即存在，一路 stash/pop）——commit / 丢弃 / 拆分
- [x] 25. [主智能体] workstream 记忆瘦身（2026-12-21：重写为概要+关键决策，指向 TODO 正本）
- [ ] 26. [低优先挂账] D1 #132 回栏 APPROACHING 残留｜D2 #140 7 天关联过久｜D3 fence 22 重画｜D4 型号常数样本扩充（随新设备入网）｜D5 #131/#126 可视化走查（随 #2 一起）

## 已关闭（防重复）

- ✅ B4 运营约定——被生命周期 spec ① 制度化取代（绑定前强制标定）
- ✅ 11 楼 RTK 点 96/97/103/104 无需加 yml——半径 50 m 内 34/35 已覆盖全簇（各点相距 ~15 m）
- ✅ A3 拉取侧 404 优化——T15 合流解决
- ✅ 无牛 provision 可发现性——T14 侦查确认默认选中「暂不安装」+ 引导指路，死锁风险降级
- ✅ O2' 拉取侧冗余——随 A3 数据源切换消除
