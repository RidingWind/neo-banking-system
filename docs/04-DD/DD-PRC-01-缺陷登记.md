# DD-PRC-01 缺陷登记（批次五 · pf 三批）

- **系统**：PRC（价格管理系统，DATA-09）
- **文档 ID**：DD-PRC-01-缺陷登记
- **版本**：v1.2（批次五：追加 `N-113` ~ `N-149`，共 37 条）
- **登记日期**：2026-11-09（批次一~四）；2026-11-26（批次五）
- **登记人**：DATA-PRC 交付组
- **批次五来源**：`tmp_rsk\pf_b6_report.md` §四 / §五、`tmp_rsk\pf_b7_report.md` §四 / §五、`tmp_rsk\pf_b8_report.md` §5 / §6（pf 纯函数三批编码交付简报）
- **本版批次五范围**：pf 纯函数三批（B6 区间/分档组、B7 额度/重价/对账组、B8 定价/治理组）编码交付中实测发现的 **DD v2.0 冻结签名承载位缺口 / 判定式多候选 / 整类缓交付** 共 37 条，以及 D2b 口径与本批实现期裁定的联动
- **本版累计**：**103 条**（`N-47` ~ `N-149`），编号连续无跳号无重复
- **上游契约**：`SD-PRC-01-PRC-价格管理系统.md`（冻结）、`DD-PRC-01-PRC-价格管理系统-v1.9.md`（冻结）、DD v2.0 增量口径（pf 三批冻结签名，见 `tmp_rsk\pf_b6/b7/b8_report.md`）、`PRD-DATA-01-数据与智能分析层-v1.1.md`
- **登记铁律**：每条含「位置 / 现象 / 实测证据 / 影响 / 严重度 / 实现期处置 / 状态」八要素；**无实测不登记**；**不与 DD 现有 `N-1`~`N-46` 编号冲突**
- **R1 口径修正（本版）**：批次五详情回登后，R1 期望值统一为 **103 条 / `N-47`~`N-149`**，与 §1.3、§5.4、§5.6、§六 v1.2 完全一致

---

## 一、登记口径与编号避让

### 1.1 登记口径

1. **只登记实测缺口**：凡登记必有「实测证据」，证据须写明**实测方法（读哪份文档哪一行 / 跑哪条命令 / 对照哪两处）+ 实测结果**，不接受「感觉」「推测」「可能是」。
2. **严重度三档**：
   - **P0 阻塞编码**：DD 未定义、且无第二来源可裁定，编码无法在不臆造的前提下推进（本批新增 5 条：`N-114` / `N-124` / `N-129` / `N-131` / `N-149`，其中 `N-149` 为整类缓交付汇总登记）。
   - **P1 导致返工**：已按某一口径落地，但 DD 追认若改判即需返工（签名、字段、分支、值集、层序等）。
   - **P2 仅文档偏差**：代码零改动即可吸收，DD 补一行声明或统一表述即可。
3. **整类缓交付单列**：凡因签名承载位缺口导致**整类不建**（本批 TierMatcher / TierCoverage / Pricer），除在各自主条目登记外，另设 `N-149` 汇总，防止交付清单与 DD 类位表对账时漏项。
4. **双登记不重复计数**：同一主题的「缺口面」与「冲突面」允许双登记（`N-126`/`N-148`、`N-136`/`N-144`），但 §5.4 合计只计一次主题，两条均保留以便按来源回溯。
5. **别名保留**：批次五原临时编号 `G-PF-B6/B7/B8-xx` 在标题与正文保留作检索别名；`B8-07` 为空缺，按 b8 简报并入 `B8-19`，不占新号。

### 1.2 编号避让实测（批次五）

#### 1.2.1 本批编号来源与冲突面

| 来源域 | 原编号形态 | 实测冲突 | 本台账处置 |
|---|---|---|---|
| DD v1.9 在用 `N-` 域 | `N-1` ~ `N-46` | 本批若从 `N-1` 起将撞号 | 继续从 `N-113` 起（紧接批次四 `N-112`） |
| DD v2.0 在用 `G-PF-` 域 | `G-PF-47`、`G-PF-52` ~ `G-PF-63` | 与 b6/b7/b8 的 `G-PF-B6-01` 等同前缀但不同子域 | 不直接沿用，统一改 `N-` 前缀 |
| b6 临时编号 | `G-PF-B6-01` ~ `G-PF-B6-02` | 属批次内临时号，跨批不可排序 | 映射 `N-113` ~ `N-114` |
| b7 临时编号 | `G-PF-B7-01` ~ `G-PF-B7-09` + §五① | 同上 | 映射 `N-115` ~ `N-123`、`N-142` |
| b8 临时编号 | `G-PF-B8-01` ~ `G-PF-B8-19`（07 空缺）+ §六①~⑥ | 同上 | 映射 `N-124` ~ `N-141`、`N-143` ~ `N-148`；缓建汇总另列 `N-149` |

#### 1.2.2 实测方法

1. 对 DD v1.9 全文检索 `N-(\d+)`，实测最大值为 **46**，故本台账既有 `N-47`~`N-112` 不冲突，本批从 **113** 续号。
2. 对三份 pf 简报全文检索 `G-PF-B[678]-\d+`，实测 b6 2 条、b7 9 条、b8 18 个有效号（`B8-07` 空缺）+ b7 §五① + b8 §六①~⑥，合计 36 条主题；再加整类缓交付汇总 1 条，共 **37 条**。
3. 对 DD v2.0 在用 `G-PF-47` / `G-PF-52`~`G-PF-63` 与本批临时号做前缀比对，确认二者分属不同子域；为避免「同前缀多套编号并行」重演批次四撞号问题，本批仍一律改 `N-` 前缀。
4. 对本文件执行 R1：汇总表编号序列、详情标题编号序列、`N-47`~`N-149` 连续性三者逐位相等，总数 **103**。

#### 1.2.3 硬规则

- 本批 37 条在台账内只使用 `N-113`~`N-149`。
- `G-PF-B6/B7/B8-xx` 仅作**检索别名**，不得再作为新增条目主编号。
- 后续新增缺口从 `N-150` 起；任何情况下不得复用 `B8-07` 空缺再补新条。

### 1.3 批次五映射总表

| 新编号 | 原编号 / 来源 | 严重度 | 一句话缺口 |
|---|---|---|---|
| `N-113` | `G-PF-B6-01` | P1 | PF-29 `declaredStart` 无签名承载位 |
| `N-114` | `G-PF-B6-02` | P0 | TierMatcher / TierCoverage 候选集与枚举集无承载，整类缓交付 |
| `N-115` | `G-PF-B7-01` | P1 | PF-50 NEXT_PUBLISH 发布日历不在签名 |
| `N-116` | `G-PF-B7-02` | P2 | PF-50 FIXED_DATE 无逐 freq 映射表 |
| `N-117` | `G-PF-B7-03` | P2 | PF-50 freq 非 4 值闭集语义未定义 |
| `N-118` | `G-PF-B7-04` | P1 | PF-51 判据②③输入缺失 / 越层 |
| `N-119` | `G-PF-B7-05` | P1 | PF-52 两类清单不在冻结签名 |
| `N-120` | `G-PF-B7-06` | P1 | PF-54 单 tol 难载双容差 |
| `N-121` | `G-PF-B7-07` | P1 | PF-54 Diff.type 字段级映射为推定 |
| `N-122` | `G-PF-B7-08` | P1 | PF-55 六类原因码输入在 Candidate 缺位 |
| `N-123` | `G-PF-B7-09` | P2 | PF-44 混池上下文由调用方保证 |
| `N-124` | `G-PF-B8-01` | P0 | PF-36 `layerValue` / `applyMode` 无承载，整方法缓存 |
| `N-125` | `G-PF-B8-02` | P1 | N-5 叠加计算段受 PF-36 连带缓存 |
| `N-126` | `G-PF-B8-03` | P2 | N-2 margin 加/乘两候选，按加法 scale6 推定 |
| `N-127` | `G-PF-B8-04` | P1 | N-3 加点值无承载且合并策略无伪码 |
| `N-128` | `G-PF-B8-05` | P1 | N-4 公式多候选未裁定 |
| `N-129` | `G-PF-B8-06` | P0 | N-1 Pricer S1 成本四要素无承载，整类缓交付 |
| `N-130` | `G-PF-B8-08` | P1 | PF-65 表读取在签名无承载 |
| `N-131` | `G-PF-B8-09` | P0 | PF-58 成功分支构造死结 |
| `N-132` | `G-PF-B8-10` | P1 | PF-60 levels / 客户号前缀未冻结 |
| `N-133` | `G-PF-B8-11` | P1 | PF-70 DDL 列方归构建期，DTO 排除规则推定 |
| `N-134` | `G-PF-B8-12` | P1 | Row 值对象无 DD 表定义，对称反推 |
| `N-135` | `G-PF-B8-13` | P2 | StackOutcome 构造期校验未冻结 |
| `N-136` | `G-PF-B8-14` | P1 | M-11 ④ 数据权限层序冲突 |
| `N-137` | `G-PF-B8-15` | P1 | L2 IAM 外部依赖违反 P-1 |
| `N-138` | `G-PF-B8-16` | P1 | Code.* 含下级分隔符未冻结 |
| `N-139` | `G-PF-B8-17` | P1 | coversCustomer 分支序未冻结 |
| `N-140` | `G-PF-B8-18` | P1 | fieldsOf 无定义，allowedFields 退化交集 |
| `N-141` | `G-PF-B8-19`（并入 B8-07） | P1 | PF-59 白名单无承载，按全集退化 |
| `N-142` | b7 §五① | P1 | ALL_EXISTING 保留旧价与三方口径冲突 |
| `N-143` | b8 §六① | P1 | apply_mode 两套值集未映射 |
| `N-144` | b8 §六② | P1 | M-11 ④ 层序冲突面（同 N-136 主题） |
| `N-145` | b8 §六③ | P2 | 六类敏感模式简表与定稿不一致 |
| `N-146` | b8 §六④ | P2 | SD evaluatePermission 2 参 vs 3 参 |
| `N-147` | b8 §六⑤ | P2 | PF-70 两形参未命名 |
| `N-148` | b8 §六⑥ | P2 | N-2 加法口径冲突面（同 N-126 主题） |
| `N-149` | b6 §四 + b8 §5 | P0 | 缓建 3 类汇总：TierMatcher / TierCoverage / Pricer |

---

## 二、批次五详情（N-113 ~ N-149）

> 体例：位置 / 现象 / 实测证据 / 影响 / 严重度 / 实现期处置 / 状态。凡写「UOE」均指 `UnsupportedOperationException`；凡写「缓存」均指以显式异常或缺省分支把不可判定路径封住，而非静默返回业务成功。

### N-113 PF-29 判据① `declaredStart` 在冻结签名无承载位（原 pf_b6 编号 `G-PF-B6-01`）

- **位置**：DD v2.0 §3.2 L1187（PF-29 `EffectiveRange.coverageComplete(List<RangeRow>)`）；交付侧 `EffectiveRange` 实现与 javadoc；`tmp_rsk\pf_b6_report.md` §四。
- **现象**：PF-29 判据①要求「首段起点 = 方案版本生效起点（`declaredStart`）」，但冻结签名仅收 `List<RangeRow>`。`RangeRow` 自身只描述各段区间，不含「方案版本声明起点」这一外部基准，故判据①所需输入在签名内无承载位；DD/SD 全文亦无可经 `RangeRow` 反推 `declaredStart` 的传递路径。
- **实测证据**：① 实测方法 = 将判据①输入集 `{rows, declaredStart}` 与冻结签名逐参比对；实测结果 = `declaredStart` 无形参可承载，且不能从首段 `start` 自证「应等于何值」。② 实测方法 = 检索 b6 交付类与测试；实测结果 = 已实现并锁定的是末段 `9999-12-31`、`findGaps` 空、空表 false 三项，共 16 用例全绿；判据①在 javadoc 显式标为不判定。③ 实测方法 = 反查 DD/SD 是否另给带参重载；实测结果 = 未见冻结带参重载，不能自行新增。
- **影响**：区间覆盖率校验缺「起点对齐」维度，可能出现各段连续且末日封闭、但整体起点晚于方案生效起点而未报警。若 DD 后续补 `declaredStart` 形参，`coverageComplete` 签名、全部调用点与 16 用例需同步返工。
- **严重度**：**P1**。导致返工——可落地子集已落地且测试锁定，但补参属签名级变更。
- **实现期处置**：判据①不判定，javadoc 登记 `G-PF-B6-01`；其余三判据按冻结签名落地；待 DD 补参后补齐判据①与起点错位用例。
- **状态**：待处置

### N-114 TierMatcher(PF-30/31) / TierCoverage(PF-33) 缓交付：候选档位集与声明枚举集无签名传递路径（原 pf_b6 编号 `G-PF-B6-02`）

- **位置**：DD v2.0 §3.2 L1188~L1190（PF-30 `matchDimension(input, d)` / PF-31 `matchAll(TierInput, dims)` / PF-33 ENUM 分支 `declaredEnums(d)`）；`tmp_rsk\pf_b6_report.md` §四。
- **现象**：PF-30/31 的判定式必须有候选档位集（产出 `tierSeq` 来自 `pr_tier_range`），但冻结签名只给输入与维度，没有候选档位集；PF-33 ENUM 分支所需 `declaredEnums(d)` 同样无签名承载位。三类判定若硬写，只能凭空造集合或在纯函数内查库，均违反冻结契约 / P-1。
- **实测证据**：① 实测方法 = 冻结签名逐参比对 + DD/SD 全文检索传递路径；实测结果 = 候选档位集与声明枚举集均无承载位、无传递路径。② 实测方法 = 对 b6 交付清单与 53 类设计口径对账；实测结果 = `TierMatcher` / `TierCoverage` 及 `TierInput` / `MatchResult` / `Gap` / `TierMatch` 均缓建，避免留下无法实例化的死代码。③ 实测方法 = 简报给出补参方案复核；实测结果 = 可采用「显式集合并入签名」或「由编排层预取后传入」两方案，需 D2b 裁定唯一形态。
- **影响**：分档匹配与分档覆盖校验两项 pf 能力整体缺位；后续裁定后需一次新建 2 宿主类 + 4 支撑类型 + 全套用例，并更新 mvn 基线。
- **严重度**：**P0**。阻塞编码——核心输入缺失且无第三方真源，不能在不臆造签名的前提下产出。
- **实现期处置**：整类缓交付，简报 §四登记补参建议；本台账 `N-149` 再做缓建汇总，待 DD v2.0 裁定后一次补交付。
- **状态**：待处置

### N-115 PF-50 NEXT_PUBLISH 所需 LPR 发布日历不在签名承载位（原 pf_b7 编号 `G-PF-B7-01`）

- **位置**：DD v2.0 §3.2 L1238（PF-50 `nextDate(String freq, String rule, LocalDate anchor, WorkCalendarRef cal)`）；L1597~L1607（`G3 readPublishCalendar`）；SD §5.8.1 L1994~L2010；`tmp_rsk\pf_b7_report.md` §四。
- **现象**：`rule = NEXT_PUBLISH` 需要 LPR 发布日历，但 `WorkCalendarRef` 仅含 `businessDates`，发布日历由独立 Port 方法 `G3 readPublishCalendar` 提供。纯函数不能在内部调用 Port，故该分支在冻结签名下无输入可判。
- **实测证据**：① 实测方法 = 将 NEXT_PUBLISH 输入集与 `WorkCalendarRef` 字段、Port 能力清单对照；实测结果 = 发布日历不在值对象内，只能经 Port 查询。② 实测方法 = 跑 b7 分支测试；实测结果 = NEXT_PUBLISH 以 UOE 封住并有测试锁定，其他规则不受影响。③ 实测方法 = 检索是否存在把发布日历并入 `businessDates` 的明文；实测结果 = 无，二者语义不同，不可混用。
- **影响**：重价基准日推进的 NEXT_PUBLISH 路径不可用；若由编排层预取日历，则需改签名或新增上下文对象，调用点与测试返工。
- **严重度**：**P1**。导致返工——分支已显式缓存且测试锁定，追认补参即签名级变更。
- **实现期处置**：NEXT_PUBLISH 分支 UOE，javadoc 登记 `G-PF-B7-01`；待 DD 补参或裁定由编排层另算。
- **状态**：待处置

### N-116 PF-50 FIXED_DATE 无逐 freq 固定日映射表（原 pf_b7 编号 `G-PF-B7-02`）

- **位置**：DD §3.2 L1238；SD L2000（固定日闭集）；`tmp_rsk\pf_b7_report.md` §四。
- **现象**：`FIXED_DATE` 规则引用 `declaredFixedDate(freq)`，但 DD 未给出每个 freq 对应固定日的映射表。SD L2000 仅给固定日闭集 `{01-01, 04-01, 07-01, 10-01}`，并未逐 freq 指明唯一日期。
- **实测证据**：① 实测方法 = SD/DD 全文检索逐 freq 固定日声明；实测结果 = 无映射表。② 实测方法 = 对闭集与 `advance(freq)` 语义做交叉印证；实测结果 = 可按「anchor 前（含）最近固定日」作当期周期锚定，再按 freq 推进，15 用例可稳定落地。③ 实测方法 = 检查是否可推成「下一期首个固定日」；实测结果 = 亦有语义可能，故当期锚定必须登记为推定而非 DD 明文。
- **影响**：若 DD 追认改采下一期锚定，FIXED_DATE 分支中锚定相关用例需返工；但闭集本身有 SD 明文，返工面收敛。
- **严重度**：**P2**。仅文档偏差——闭集与推进规则有交叉印证，DD 补一行「当期锚定」即可。
- **实现期处置**：按 SD L2000 闭集 + 当期锚定 + `advance(freq)` 落地；javadoc 登记 `G-PF-B7-02`。
- **状态**：待处置

### N-117 PF-50 freq 非 4 值闭集 DD 无语义（原 pf_b7 编号 `G-PF-B7-03`）

- **位置**：DD §3.2 L1238；`tmp_rsk\pf_b7_report.md` §四。
- **现象**：`freq` 合法闭集为 MONTHLY / QUARTERLY / SEMI_ANNUAL / ANNUAL，但闭集之外取值应静默忽略、按默认频率还是报错，DD 未定义。
- **实测证据**：① 实测方法 = DD 全文检索 freq 值集与异常语义；实测结果 = 仅见 4 值闭集，闭集外无行为定义。② 实测方法 = 对照 PF-41/43 等同类非法枚举处置；实测结果 = 采用 `IllegalArgumentException` 与既有 fail-fast 口径一致。③ 实测方法 = 检查测试；实测结果 = 非法 freq 抛 IAE 已锁定，未自造第五种频率。
- **影响**：若 DD 未来扩充频率或改为默认回退，需新增分支并调整异常用例；现不阻塞主流程。
- **严重度**：**P2**。仅文档偏差——4 值闭集交叉印证充分，补声明即可。
- **实现期处置**：非法 freq → IAE；javadoc 登记 `G-PF-B7-03`。
- **状态**：待处置

### N-118 PF-51 判据②③不可落地：`backfillFlag` 不在 CmpRuleVersion 8 组件、判据③为 DB 查询（原 pf_b7 编号 `G-PF-B7-04`）

- **位置**：DD §3.2 L1239（PF-51 `assertNoRetroactive(CmpRuleVersion, LocalDate cutoff)`）；SD §5.8.3 L2030；`tmp_rsk\pf_b7_report.md` §四。
- **现象**：判据②需要 `rule.backfillFlag`，但 `CmpRuleVersion` 冻结 8 组件无此字段；判据③ `existsTouchedContractBefore` 是 DB 存在性查询，若在纯函数内执行即违反 P-1 零 I/O。
- **实测证据**：① 实测方法 = 将三判据输入集与 `CmpRuleVersion` 8 组件逐项对照；实测结果 = `backfillFlag` 缺位，判据③需要表查询结果而非现有组件。② 实测方法 = 跑 b7 PF-51 测试；实测结果 = 仅判据①（`effectiveFromDate > cutoff` → `RETROACTIVE_REPRICING_FORBIDDEN`）落地，共 9 用例；`effectiveFromDate == null` 时不自造违规。③ 实测方法 = 检索是否有 Port 预取布尔值后传入的冻结形态；实测结果 = 无。
- **影响**：追溯重价守卫三判据仅 1/3 可判定，可能漏掉「允许回填但禁追溯」与「存在 cutoff 前受影响合同」两类风险；补字段 / 补查询结果参数即返工。
- **严重度**：**P1**。导致返工——判据①已落地，判据②③补参涉及组件或签名变化。
- **实现期处置**：判据②③不评估，javadoc 登记 `G-PF-B7-04`；待 DD 补字段并裁定 I/O 归属。
- **状态**：待处置

### N-119 PF-52 BY_PRODUCT_SCOPE / MANUAL_LIST 所需清单不在冻结签名（原 pf_b7 编号 `G-PF-B7-05`）

- **位置**：DD §3.2 L1240（PF-52 `decide(String rule, Contract contract, LocalDate cutoff)`）；M-08 ④ L3040；`tmp_rsk\pf_b7_report.md` §四。
- **现象**：`BY_PRODUCT_SCOPE` 需要产品范围清单、`MANUAL_LIST` 需要手工名单，M-08 ④ 明文要求清单必填；但 PF-52 冻结签名只有 rule / contract / cutoff，没有清单参数。
- **实测证据**：① 实测方法 = 冻结签名逐参对照 M-08 ④ 输入集；实测结果 = 清单无承载位。② 实测方法 = 检查 b7 实现；实测结果 = 按「清单缺失 → `GRANDFATHERING_RULE_MISSING`」语义以 `PrcException` 表达，带清单的实质判定缓存。③ 实测方法 = 检索 Contract 是否内嵌两类清单；实测结果 = 冻结组件无该字段，不可借道。
- **影响**：两类规则的实质判定不可用，当前只能保证「清单缺失不误放行」；补参后 12 用例中的清单分支需返工。
- **严重度**：**P1**。导致返工——缺失语义已按 DD 明文落地，带清单判定补参即签名级变更。
- **实现期处置**：清单缺失 → `GRANDFATHERING_RULE_MISSING`；javadoc 登记 `G-PF-B7-05`。
- **状态**：待处置

### N-120 PF-54 单 tol 无法同时承载利率 1E-8 与金额 0.01 双容差（原 pf_b7 编号 `G-PF-B7-06`）

- **位置**：DD §3.2 L1247（PF-54 `compareSixFields(PrcParam, ExecutedParam, BigDecimal tol)`）；SD L2140；DD L3612；`tmp_rsk\pf_b7_report.md` §四。
- **现象**：冻结签名只有一个 `tol`，但六字段比对同时需要利率 / 费率容差 `1E-8` 与金额容差 `0.01`，两者量纲与数量级不同，不能用单一外部参数同时表达。
- **实测证据**：① 实测方法 = 双容差来源对照签名；实测结果 = 单 tol 承载两套值不可能。② 实测方法 = 检查实现与常量；实测结果 = `tol` 定为金额容差（配置值），利率 / 费率容差以类常量 `RATE_TOLERANCE = 1E-8` 落地，并登记 `AMOUNT_TOLERANCE_DEFAULT = 0.01`。③ 实测方法 = 跑 Recon 比对用例；实测结果 = 21 用例全绿，但该分派属有依据推定，不是 DD 明文签名解释。
- **影响**：若 DD 追认 tol 为利率容差，或要求两个显式容差参数，`compareSixFields` 签名与 21 用例需返工。
- **严重度**：**P1**。导致返工——落地方案有据但属推定分派。
- **实现期处置**：tol = 金额容差 + `RATE_TOLERANCE` 类常量；javadoc 登记 `G-PF-B7-06`。
- **状态**：待处置

### N-121 PF-54 Diff.type 字段级映射为推定（原 pf_b7 编号 `G-PF-B7-07`）

- **位置**：DD §3.2 L1247；M-10 ⑤ L3129（7 码闭集）；`tmp_rsk\pf_b7_report.md` §四。
- **现象**：`Diff.type` 的字段级映射——利率 / 费率→RATE_MISMATCH、金额→AMOUNT_MISMATCH、日期→EFFECTIVE_DATE_MISMATCH、版本→VALUE_MISMATCH——DD 未逐字段明文；7 码中的 NOT_DELIVERED / DELIVERED_NOT_ACKED / MISSING_IN_CORE 属整笔级，不可能由逐字段比对产生。
- **实测证据**：① 实测方法 = 7 码逐码归因；实测结果 = 4 码可由字段比对推定产生，3 码属 service 编排层。② 实测方法 = 检查 `Diff` 构造守卫；实测结果 = 字段级 4 码闭集校验已落地，整笔级 3 码不在 PF-54 产出。③ 实测方法 = 检索 DD 是否给字段→码对照表；实测结果 = 无，故映射必须标推定。
- **影响**：若 DD 改判字段映射（例如版本差异单列码），`Diff` 构造守卫与 Recon 21 用例需返工。
- **严重度**：**P1**。导致返工——映射为推定，追认改判即闭集守卫与用例变更。
- **实现期处置**：4 码映射落地 + 3 码归编排层；javadoc 登记 `G-PF-B7-07`。
- **状态**：待处置

### N-122 PF-55 七类原因码中六类判定输入在 Candidate 承载位缺失（原 pf_b7 编号 `G-PF-B7-08`）

- **位置**：DD §3.2 L1248（PF-55 `classifyComparable(Candidate)`）；SD §5.10.3；`tmp_rsk\pf_b7_report.md` §四。
- **现象**：7 类原因码中，CORE_RECEIPT_MISSING / PRC_RESULT_NOT_EVALUATED / SEMANTIC_MISMATCH_DOMAIN / PRODUCT_RETIRED / SIDE_EVIDENCE_ABSENT / RULE_NOT_DEFINED 六类的判定输入在 `Candidate` 中缺失；`Candidate` 仅 3 分量 `bizRefNo` / `prc` / `core`。
- **实测证据**：① 实测方法 = 7 码判定式所需输入对照 Candidate 3 分量；实测结果 = 仅 CORE_PARAM_ABSENT（按 core 6 内容全空推定）与可比分支可落地。② 实测方法 = 检查 Recon 常量与分支；实测结果 = 6 类常量以 `RC_*` 冻结，但不伪造判定式。③ 实测方法 = 检索是否能从 PrcParam / ExecutedParam 推断产品退役、回执缺失等；实测结果 = 均需要外部上下文，不可从两对象自证。
- **影响**：对账分类 7 码仅 1 码实质可判定，其余 6 类待 DD 给输入与判定式；补齐后分支与测试扩展。
- **严重度**：**P1**。导致返工——常量已冻结、分支缺判定式。
- **实现期处置**：CORE_PARAM_ABSENT + 可比分支落地；javadoc 登记 `G-PF-B7-08`。
- **状态**：待处置

### N-123 PF-44 verify 混池上下文由调用方保证，未校验（原 pf_b7 编号 `G-PF-B7-09`）

- **位置**：DD §3.2 L1222（PF-44 `verify(List<DiscQuotaLedger>)`）；`tmp_rsk\pf_b7_report.md` §四。
- **现象**：PF-44 对同一列表做额度流水重放，但未校验不同池 ledger 混入；池上下文被定义为调用方保证。`ledgerSeq == null` 时无法排序，属装配缺陷。
- **实测证据**：① 实测方法 = 冻结签名与 DD 语义对照；实测结果 = 方法无 poolCode 参数，虽然 ledger 可能带池标识，但 DD 未冻结混池校验语义，不能新增拒绝规则。② 实测方法 = 检查空序列处理；实测结果 = `ledgerSeq == null` 抛 IAE，与「无法排序属装配缺陷」一致。③ 实测方法 = 检索 DD 是否声明同池前置条件；实测结果 = 仅可由调用方保证口径落地，文档应补明示。
- **影响**：调用方误传混池列表时结果不可预期；当前属文档声明缺口，代码无需改。
- **严重度**：**P2**。仅文档偏差——按调用方保证实现并 javadoc 声明，DD 补一行即可。
- **实现期处置**：混池责任 javadoc 声明 + `ledgerSeq` null → IAE；登记 `G-PF-B7-09`。
- **状态**：待处置

### N-124 PF-36 `layerValue` / `applyMode` 在 StackLayer 与 DDL 无承载位，applyLayer 整方法缓存（原 pf_b8 编号 `G-PF-B8-01`）

- **位置**：DD §3.2 PF-36；`disc_stack_rule` DDL 6 列；`StackLayer` 纯枚举；`tmp_rsk\pf_b8_report.md` §5；值集冲突联动 `N-143`。
- **现象**：PF-36 分层叠加需要 `layerValue`（本层取值）与 `applyMode`（叠加方式），但 `StackLayer` 是纯枚举，无值域；`disc_stack_rule` 6 列也无对应列。即使暂时绕过承载位，M-05 ② 与 PF-36 的 apply_mode 值集仍两套冲突，无法裁定计算语义。
- **实测证据**：① 实测方法 = StackLayer 枚举分量与 DDL 6 列逐一对照 PF-36 输入；实测结果 = `layerValue` / `applyMode` 均无承载位。② 实测方法 = 检索 DD/SD 是否可由 ruleCode 或 tierSeq 反查值；实测结果 = 纯函数无 I/O，且无冻结传入路径。③ 实测方法 = 对照 `N-143` 两值集；实测结果 = SET/ADD_SPREAD/RATE_OFF/AMOUNT_OFF 与 ADD/MULTIPLY/OVERRIDE 无一一映射，不能推定。④ 实测方法 = 检查 b8 交付；实测结果 = `applyLayer` 整方法 UOE，并有 javadoc / 测试封住。
- **影响**：折扣分层叠加核心计算不可实现，并连带 N-5 计算段缓存（`N-125`）。若后续补值对象分量、DDL 列或签名，需同步改 PF-36、N-5 与测试。
- **严重度**：**P0**。阻塞编码——无输入且无唯一算法，不可在不臆造的前提下产出。
- **实现期处置**：`applyLayer` 整方法 UOE；javadoc 登记 `G-PF-B8-01`；与 `N-143` 联动，待 DD 一并裁定后补落地。
- **状态**：待处置

### N-125 N-5 叠加计算段依赖 PF-36 与 digest(trace)，前置守卫落地、计算段缓存（原 pf_b8 编号 `G-PF-B8-02`）

- **位置**：DD §3.2 N-5（DiscountStacker）；`tmp_rsk\pf_b8_report.md` §5。
- **现象**：N-5 计算段依赖 PF-36 `applyLayer` 的逐层产出，并需对 trace 计算 digest；PF-36 因 `N-124` 整方法缓存，导致 N-5 无合法中间结果可消费。
- **实测证据**：① 实测方法 = 拆解 N-5 输入链与执行顺序；实测结果 = 入参非空、层序等前置守卫可独立落地，核心叠加段依赖 PF-36。② 实测方法 = 检索 digest(trace) 的输入装配；实测结果 = trace 必须来自真实叠加过程，不能凭空造固定串。③ 实测方法 = 检查交付；实测结果 = 前置守卫已实现，计算段 UOE，避免返回伪造 StackOutcome。
- **影响**：叠加器仅守卫可用，核心叠加结果与 trace digest 缺位；PF-36 裁定后需补计算段与端到端用例。
- **严重度**：**P1**。导致返工——缺口主因在 `N-124`，本条登记连带返工面。
- **实现期处置**：前置守卫落地 + 计算段 UOE；javadoc 登记 `G-PF-B8-02`。
- **状态**：待处置

### N-126 N-2 margin 公式存在加/乘两候选，按推定加法 scale6 落地（原 pf_b8 编号 `G-PF-B8-03`）

- **位置**：DD §3.2 N-2（TierSpread.applyMargin）；FTP 加法链 + PF-39 明文加法；`tmp_rsk\pf_b8_report.md` §5；冲突面见 `N-148`。
- **现象**：N-2 公式在 DD 中存在 `s1.add(targetMargin)`（加法）与乘法两种候选表述，未在 N-2 本段冻结唯一式。
- **实测证据**：① 实测方法 = 穷举 DD 两处候选公式；实测结果 = 加法与乘法并存。② 实测方法 = 与 FTP 加法链、PF-39 明文加法交叉印证；实测结果 = 推定 `s1.add(targetMargin)`、scale6 与相邻规则一致。③ 实测方法 = 检查实现；实测结果 = 仅 `applyMargin` 单方法采用该推定，javadoc 标明若裁定乘法需改。
- **影响**：若 DD 裁定乘法，利率 / 费率的数值结果将不同；返工面收敛 `applyMargin` 与其断言。
- **严重度**：**P2**。公式口径推定——有交叉印证，非无依据阻塞。
- **实现期处置**：按推定加法 scale6 落地 + javadoc 登记 `G-PF-B8-03`；冲突面登记 `N-148`。
- **状态**：待处置

### N-127 N-3 加点值在 TierHit 无承载位且合并策略无伪码，整方法缓存（原 pf_b8 编号 `G-PF-B8-04`）

- **位置**：DD §3.2 N-3；表 J TierHit（仅 dim/tierSeq 两分量）；`tmp_rsk\pf_b8_report.md` §5。
- **现象**：N-3 跨档加点需要每档加点值，但 TierHit 仅 dim/tierSeq，不含加点值；多档命中后的合并策略亦无伪码。
- **实测证据**：① 实测方法 = TierHit 分量对照 N-3 输入集；实测结果 = 加点值无承载。② 实测方法 = DD 合并策略全文检索；实测结果 = 无求和、取最大、优先级覆盖等唯一伪码。③ 实测方法 = 检查是否可由 tierSeq 在纯函数内推导加点；实测结果 = tierSeq 只是序号，不含数值，不能推导。
- **影响**：跨档加点合并不可实现；需表 J 补分量或 DD 给传递路径与合并算法。
- **严重度**：**P1**。导致返工——整方法 UOE，待裁定后补实现。
- **实现期处置**：N-3 整方法 UOE；javadoc 登记 `G-PF-B8-04`。
- **状态**：待处置

### N-128 N-4 公式多候选未裁定，整方法缓存（仅 BENCHMARK_PLUS 开关归 N-1 编排）（原 pf_b8 编号 `G-PF-B8-05`）

- **位置**：DD §3.2 N-4；`tmp_rsk\pf_b8_report.md` §5。
- **现象**：N-4 基准加点公式存在多个候选口径，DD 未冻结唯一式；区别于 N-2，本条没有 FTP / PF-39 等相邻明文可交叉印证。
- **实测证据**：① 实测方法 = DD 候选式穷举与相邻规则交叉检索；实测结果 = 多候选且无印证，推定依据不足。② 实测方法 = 检查可独立识别部分；实测结果 = BENCHMARK_PLUS 开关可在 N-1 编排侧识别，但不能据此反推完整公式。③ 实测方法 = 检查实现；实测结果 = N-4 整方法 UOE，不做推定落地。
- **影响**：基准加点方式不可实现；仅开关识别可保留，主计算待 DD 冻结公式。
- **严重度**：**P1**。导致返工——需 DD 冻结唯一公式后落地。
- **实现期处置**：N-4 整方法 UOE；BENCHMARK_PLUS 开关识别归 N-1 编排；javadoc 登记 `G-PF-B8-05`。
- **状态**：待处置

### N-129 N-1 Pricer S1 成本四要素透传无承载位，Pricer 整类缓交付（原 pf_b8 编号 `G-PF-B8-06`）

- **位置**：DD §3.2 N-1（Pricer 六步 S1）；`G-PF-52`「本表不发明」约束；`tmp_rsk\pf_b8_report.md` §5。
- **现象**：Pricer S1 需要成本四要素透传输入，但冻结签名与值对象表无承载位；`G-PF-52` 明确禁止自行新增分量，无法构造合法 `PricingInput`，因此不是单方法缺实现，而是 Pricer 整类不可建。
- **实测证据**：① 实测方法 = S1 输入集对照 PricingInput 候选承载；实测结果 = 四要素无承载位且禁止发明。② 实测方法 = 交付清单与 pf 53 类设计口径对账；实测结果 = 57 文件交付中唯一设计缺位为 Pricer 及其关联 `PricingInput` / `SixSteps`。③ 实测方法 = 检索是否可由 FTP / 额度等其他 pf 结果拼装；实测结果 = 四要素来源与装配时点未冻结，不能跨类猜测。
- **影响**：定价主流程六步整体缺位；待补参裁定后需一次新建 Pricer / PricingInput / SixSteps 与六步用例。
- **严重度**：**P0**。阻塞编码——整类缓交付。
- **实现期处置**：Pricer 及 PricingInput / SixSteps 缓建，登记 `G-PF-B8-06`；见 `N-149` 汇总。
- **状态**：待处置

### N-130 PF-65 读取 pr_gov_param_version 在签名无承载位，空白键落地 + 非空白键缓存（原 pf_b8 编号 `G-PF-B8-08`）

- **位置**：DD §3.2 PF-65（Param）；P-1 零 I/O；`tmp_rsk\pf_b8_report.md` §5。
- **现象**：PF-65 需读取 `pr_gov_param_version` 表参数，但冻结签名无表数据输入；纯函数又不能自行查库。
- **实测证据**：① 实测方法 = PF-65 签名与表读取需求对照；实测结果 = 非空白键读取无承载。② 实测方法 = 分支拆解；实测结果 = 空白键可直接走 `PARAM_TBD_BLOCKED`，非空白键无法判定版本参数是否存在 / 有效。③ 实测方法 = 检查实现；实测结果 = 空白键判定落地，非空白键 UOE，避免把所有参数都误放行。
- **影响**：治理参数判定仅空白键分支可落地；需 DD 补参数透传或把表读取上移至 Port / service。
- **严重度**：**P1**。导致返工——非空白键路径待签名或分层裁定。
- **实现期处置**：空白键 `PARAM_TBD_BLOCKED` 落地 + 非空白键 UOE；javadoc 登记 `G-PF-B8-08`。
- **状态**：待处置

### N-131 PF-58 成功分支死结（Principal 无角色分量 + fieldScope 类型无桥接），失败判定落地、成功分支缓存（原 pf_b8 编号 `G-PF-B8-09`）

- **位置**：DD §3.2 PF-58（Permission）；DataScope 强制 roleCode 非空；表 U Principal；`tmp_rsk\pf_b8_report.md` §5；联动 `N-137`。
- **现象**：成功分支要构造 `DataScope`，但其强制 `roleCode` 非空，而表 U Principal 无角色分量；同时 `fieldScope` 的 Set→String 桥接未定义。两项叠加使成功结果不可合法构造。
- **实测证据**：① 实测方法 = 成功分支构造链逐要素核对；实测结果 = 角色分量缺失 + 类型桥接缺失构成死结。② 实测方法 = 分层拆解；实测结果 = L1/L3/L4/L5 失败判定可独立落地，L2 外部依赖由 `N-137` 处理。③ 实测方法 = 检查是否可填空 roleCode；实测结果 = 违反 DataScope 非空约束，且会伪造权限上下文，禁止。
- **影响**：权限纯函数只可实现失败侧；成功侧与 NO_PERM_ROLE 需 Port 层 `PermissionVerdict` 承载，分层契约必须补齐。
- **严重度**：**P0**。阻塞编码——成功分支整段缓存，不能返回伪造 DataScope。
- **实现期处置**：L1/L3/L4/L5 失败判定落地 + 成功分支 UOE；javadoc 登记 `G-PF-B8-09`。
- **状态**：待处置

### N-132 PF-60 levels 语义未定义 + 客户号前缀未冻结，base64 阈值推定 ≥32（原 pf_b8 编号 `G-PF-B8-10`）

- **位置**：DD §3.2 PF-60（PlaintextScan）；SD L2091；`tmp_rsk\pf_b8_report.md` §5。
- **现象**：`levels` 判定语义 DD 未定义，SD L2091 同样未补；客户号前缀规则未冻结；base64 判定阈值只能推定。
- **实测证据**：① 实测方法 = DD/SD 双文档检索 levels 与客户号规则；实测结果 = 两处均无定义。② 实测方法 = 对 base64 样本长度做误报 / 漏报权衡；实测结果 = 按 ≥32 推定并登记，非 DD 明文。③ 实测方法 = 检查实现；实测结果 = 可落地子集（含 base64 ≥32）实现，levels / 客户号前缀不伪造。
- **影响**：明文扫描级别判定与客户号识别口径不完整；阈值或前缀改判将影响扫描结果与测试样本。
- **严重度**：**P1**。导致返工——语义裁定后需补判定式。
- **实现期处置**：可落地子集实现；levels / 客户号前缀 javadoc 登记 `G-PF-B8-10`。
- **状态**：待处置

### N-133 PF-70 DDL 列方无承载位（归构建期脚本），DTO 排除 static/synthetic 推定（原 pf_b8 编号 `G-PF-B8-11`）

- **位置**：DD §3.2 PF-70（ContractConsistency）；`tmp_rsk\pf_b8_report.md` §5；形参命名见 `N-147`。
- **现象**：PF-70 契约一致性需要 DTO 字段与 DDL 列两方输入，但运行期签名无 DDL 列方承载；DDL 只能由构建期脚本供给。DTO 反射字段是否排除 static/synthetic，DD 无明文。
- **实测证据**：① 实测方法 = PF-70 两形参形态与 DDL 来源检索；实测结果 = DDL 列方只能构建期供给。② 实测方法 = Java 反射字段清单对照业务字段；实测结果 = 不排除 static/synthetic 会引入非契约字段，故按排除推定。③ 实测方法 = 检查实现；实测结果 = DTO 侧可落地子集实现，构建期脚本契约待 DD 补。
- **影响**：契约校验需构建期脚本配合；排除规则若改判会影响一致性结果。
- **严重度**：**P1**。导致返工——构建期契约与推定口径均需追认。
- **实现期处置**：按 DTO 侧子集实现（排除 static/synthetic）；javadoc 登记 `G-PF-B8-11`。
- **状态**：待处置

### N-134 Row 值对象无 DD 表定义，按 PF-59 返回类型对称反推（原 pf_b8 编号 `G-PF-B8-12`）

- **位置**：DD §3.2 PF-59（L3Projection）；`model/ref` 包 Row；`tmp_rsk\pf_b8_report.md` §5。
- **现象**：Row 在 DD 值对象表无定义，但 PF-59 返回类型需要它；只能按与 DataScope 配对的对称关系反推。
- **实测证据**：① 实测方法 = DD 值对象表全量检索 Row；实测结果 = 无表定义。② 实测方法 = PF-59 返回签名与 DataScope 结构对照；实测结果 = 新建 Row 与返回类型自洽，且不额外发明业务字段。③ 实测方法 = 检查交付；实测结果 = Row 已按对称反推落地并 javadoc 标推定。
- **影响**：若 DD 另定 Row 分量或命名，模型与投影用例返工。
- **严重度**：**P1**。导致返工——反推新建类型待追认。
- **实现期处置**：按对称反推落地 Row（model/ref）；javadoc 登记 `G-PF-B8-12`。
- **状态**：待处置

### N-135 StackOutcome 构造期校验规则未冻结，按 cur scale==6 / digest 64hex 落地（原 pf_b8 编号 `G-PF-B8-13`）

- **位置**：DD 表 N StackOutcome；`tmp_rsk\pf_b8_report.md` §5。
- **现象**：StackOutcome 构造期不变式未冻结；实现只采用能由全局口径印证的 `cur scale==6` 与 `digest 64hex` 两项。
- **实测证据**：① 实测方法 = 表 N 分量与全局 scale/digest 口径对照；实测结果 = 两校验一致。② 实测方法 = 检索是否还有金额非负、trace 非空等强制约束；实测结果 = 无足够明文，不额外加守卫。③ 实测方法 = 检查构造器测试；实测结果 = 两项校验落地，其余不臆造。
- **影响**：若 DD 补其他不变式，构造器与测试需扩展；现不影响语义主流程。
- **严重度**：**P2**。校验口径推定——有全局口径印证。
- **实现期处置**：`cur scale==6` + `digest 64hex` 构造期校验落地；javadoc 登记 `G-PF-B8-13`。
- **状态**：待处置

### N-136 M-11 ④ 数据权限层序两处表述冲突，按 ORG→ROLE→PRODUCT→CUSTOMER→FIELD 落地（原 pf_b8 编号 `G-PF-B8-14`）

- **位置**：DD M-11 ④ L3153~3161 vs §0.5.7 + 表 U + SD §5.12.1；`tmp_rsk\pf_b8_report.md` §5；冲突面见 `N-144`；IAM 不可达见 `N-137`。
- **现象**：M-11 ④ 的一处层序表述，与 §0.5.7、表 U、SD §5.12.1 三方一致序冲突。
- **实测证据**：① 实测方法 = 四处层序逐位比对；实测结果 = 三方一致为 ORG→ROLE→PRODUCT→CUSTOMER→FIELD。② 实测方法 = 检查实现与 javadoc；实测结果 = 采用三方一致序，M-11 ④ 孤例登记。③ 实测方法 = 对 ROLE 层可达性复核；实测结果 = ROLE/IAM 需外部调用，纯函数内不可达，按 `N-137` 分层。
- **影响**：数据权限叠加顺序若采 M-11 ④ 另一表述，最终结果可能不同；需 DD 统一。
- **严重度**：**P1**。导致返工——层序裁定前按三方一致序。
- **实现期处置**：按 ORG→ROLE→PRODUCT→CUSTOMER→FIELD 落地；javadoc 登记 `G-PF-B8-14`；冲突面登记 `N-144`。
- **状态**：待处置

### N-137 L2 IAM evaluatePermission 外部依赖违反 P-1，纯函数不评估 L2、NO_PERM_ROLE 由 Port 层承载（原 pf_b8 编号 `G-PF-B8-15`）

- **位置**：DD §3.2 PF-58 L2；SD L2324（evaluatePermission 3 参）；P-1 零 I/O；`tmp_rsk\pf_b8_report.md` §5；签名冲突见 `N-146`。
- **现象**：L2 角色权限需调用 IAM `evaluatePermission` 外部服务，若在 PF-58 内实现即违反纯函数零 I/O。
- **实测证据**：① 实测方法 = PF-58 各层依赖梳理；实测结果 = L2 为唯一外部服务依赖层。② 实测方法 = 对照 P-1 与 Port 分层；实测结果 = 纯函数不评估 L2，由 Port 层调用 IAM 并以 PermissionVerdict 承载结果。③ 实测方法 = 检查 NO_PERM_ROLE 归属；实测结果 = 不在纯函数内伪造该失败码，避免绕过真实 IAM 判定。
- **影响**：角色权限判定需 Port 适配层；纯函数与 Port 的失败码分工需 DD 补定义。
- **严重度**：**P1**。导致返工——涉及跨层契约，不是单方法补丁。
- **实现期处置**：L2 不评估；NO_PERM_ROLE 由 Port 层 PermissionVerdict 承载；javadoc 登记 `G-PF-B8-15`。
- **状态**：待处置

### N-138 Code.*「含下级」匹配分隔符未冻结，按 startsWith 前缀匹配推定（原 pf_b8 编号 `G-PF-B8-16`）

- **位置**：DD §3.2 Code.* 匹配；`tmp_rsk\pf_b8_report.md` §5。
- **现象**：组织 / 产品 / 客户等 Code「含下级」时，编码分隔符是 `.`、`-`、其他分隔还是无分隔，DD 未冻结。
- **实测证据**：① 实测方法 = DD/SD 编码规则检索；实测结果 = 无分隔符明文。② 实测方法 = 比较精确前缀与分隔符边界匹配两方案；实测结果 = 在缺编码层级规则时，`startsWith` 是唯一不额外发明分隔符的推定。③ 实测方法 = 检查实现；实测结果 = 按 startsWith 落地并登记可能扩大 / 缩小匹配范围的风险。
- **影响**：含下级匹配范围可能因分隔符口径不同而偏差，例如 `A1` 是否属于 `A` 下级。
- **严重度**：**P1**。导致返工——匹配规则需 DD 冻结。
- **实现期处置**：按 `startsWith` 前缀匹配落地；javadoc 登记 `G-PF-B8-16`。
- **状态**：待处置

### N-139 coversCustomer（SD L2331 三参）分支序未冻结，推定任一覆盖即过 + 双 null fail-closed（原 pf_b8 编号 `G-PF-B8-17`）

- **位置**：SD L2331 coversCustomer 三参形态；`tmp_rsk\pf_b8_report.md` §5。
- **现象**：coversCustomer 同时给 tierCode / customerNo 等输入时，分支优先级与双 null 语义 DD/SD 未冻结。
- **实测证据**：① 实测方法 = SD 三参形态与分支组合穷举；实测结果 = 可采用 tierCode 或 customerNo 任一覆盖即通过。② 实测方法 = 权限 fail-closed 原则对照；实测结果 = 双 null 无任何覆盖证据，应拒绝。③ 实测方法 = 检查实现；实测结果 = 任一覆盖即过 + 双 null fail-closed 落地，标推定。
- **影响**：若 DD 要求 tierCode 优先或双 null 表示全量覆盖，边界结果会相反。
- **严重度**：**P1**。导致返工——分支序与 fail-closed 口径待追认。
- **实现期处置**：任一覆盖即过 + 双 null fail-closed；javadoc 登记 `G-PF-B8-17`。
- **状态**：待处置

### N-140 fieldsOf 无 DD 定义（G-PF-55 传导），allowedFields 退化交集由 PF-59 收口（原 pf_b8 编号 `G-PF-B8-18`）

- **位置**：DD §3.2 fieldsOf；既有缺口 `G-PF-55`；`tmp_rsk\pf_b8_report.md` §5。
- **现象**：fieldsOf 函数无 DD 定义，字段集来源无法判定；allowedFields 若伪造全集或按名称猜字段，均可能越权。
- **实测证据**：① 实测方法 = DD/SD fieldsOf 定义检索；实测结果 = 无定义，属 `G-PF-55` 传导。② 实测方法 = 比较退化策略；实测结果 = 交集是唯一不扩张权限的保守口径，并由 PF-59 统一收口。③ 实测方法 = 检查实现；实测结果 = allowedFields 退化交集落地，未自造 fieldsOf 规则。
- **影响**：字段级权限的字段集来源待 DD 补定义；补齐后需替换退化实现。
- **严重度**：**P1**。导致返工——功能可按保守子集运行，但不是完整语义。
- **实现期处置**：allowedFields 退化交集 + PF-59 收口；javadoc 登记 `G-PF-B8-18`。
- **状态**：待处置

### N-141 PF-59 白名单在签名内无承载位，按全集退化落地（原 pf_b8 编号 `G-PF-B8-19`，B8-07 空缺并入本条）

- **位置**：DD §3.2 PF-59（L3Projection）；`tmp_rsk\pf_b8_report.md` §5；B8-07 空缺并入本条不占号。
- **现象**：PF-59 投影需要白名单决定可输出字段，但冻结签名无白名单参数；不能从 fieldsOf 获得（见 `N-140`）。
- **实测证据**：① 实测方法 = PF-59 冻结签名逐参对照白名单输入；实测结果 = 无承载位。② 实测方法 = 对 b8 简报编号核查；实测结果 = `B8-07` 为空缺，简报明确并入 `B8-19`，故本台账不另设 N 号。③ 实测方法 = 检查实现；实测结果 = 按全集退化（不裁剪）落地，javadoc 标明补参后接入白名单。
- **影响**：L3 投影字段裁剪不可控；全集退化是可用性取向，需 DD 明确是否与最小权限原则冲突。
- **严重度**：**P1**。导致返工——签名补参即变更。
- **实现期处置**：全集退化落地；javadoc 登记 `G-PF-B8-19`；B8-07 不占号。
- **状态**：待处置

### N-142 M-08 ④「ALL_EXISTING 保留旧价」与 §4.12/SD/表 Z 冲突，按 applicable=true 落地（原 pf_b7 §五①）

- **位置**：DD M-08 ④ L3041 vs §4.12 L1146 + SD L2013 + 表 Z 注 935；`tmp_rsk\pf_b7_report.md` §五。
- **现象**：M-08 ④ 要求 ALL_EXISTING 时「保留旧价」，与 §4.12、SD、表 Z 三处口径冲突。
- **实测证据**：① 实测方法 = 四处规则逐句比对；实测结果 = 三方一致取 `applicable=true`，M-08 ④ 为孤例。② 实测方法 = 检查 b7 实现；实测结果 = 按 applicable=true 落地，javadoc 登记冲突。③ 实测方法 = 对「保留旧价」是否等价 applicable=false 做语义核查；实测结果 = 在该上下文中会导致另一分支结果，不可视为同义文案。
- **影响**：全量已存在场景的价差处理两口径结果不同；若 M-08 ④ 胜诉，分支与测试需改。
- **严重度**：**P1**。导致返工——建议 DD 修订 M-08 ④ L3041。
- **实现期处置**：按 `applicable=true` 落地；javadoc 登记 b7 §五① 冲突。
- **状态**：待处置

### N-143 M-05 ② apply_mode 值集两套（SET/ADD_SPREAD/RATE_OFF/AMOUNT_OFF vs PF-36 ADD/MULTIPLY/OVERRIDE）（原 pf_b8 §六①）

- **位置**：DD M-05 ② L2897~2905 vs PF-36；`tmp_rsk\pf_b8_report.md` §6；联动 `N-124`。
- **现象**：M-05 ② apply_mode 值集为 SET/ADD_SPREAD/RATE_OFF/AMOUNT_OFF，PF-36 为 ADD/MULTIPLY/OVERRIDE，两套未给映射。
- **实测证据**：① 实测方法 = 两值集逐项对照；实测结果 = 数量、命名、语义均不同，无一一映射。② 实测方法 = 尝试建立候选映射；实测结果 = ADD_SPREAD 可近似 ADD，但 SET/OVERRIDE、RATE_OFF/AMOUNT_OFF 与 MULTIPLY 关系不唯一，不可整体推定。③ 实测方法 = 检查 PF-36 落地前置；实测结果 = 值集未裁定是 `N-124` 不解封的核心原因之一。
- **影响**：叠加方式语义不唯一，PF-36 与 N-5 实现阻塞。
- **严重度**：**P1**。导致返工——值集映射裁定是 `N-124` 解封前置。
- **实现期处置**：PF-36 不落地（见 `N-124`）；javadoc 登记 b8 §六①。
- **状态**：待处置

### N-144 M-11 ④ 层序冲突（冲突面登记，同 N-136 缺口面）（原 pf_b8 §六②）

- **位置**：DD M-11 ④ L3153~3161 vs §0.5.7 + 表 U + SD §5.12.1；`tmp_rsk\pf_b8_report.md` §6。
- **现象**：同 `N-136` 所述层序冲突，本条为 DD 内部冲突面登记（双登记不重复计数）。
- **实测证据**：① 实测方法 = 与 `N-136` 同一次比对；实测结果 = 三方一致序 vs M-11 ④ 孤例。② 实测方法 = 对来源回溯核查；实测结果 = `N-136` 对应 b8 §5 编码缺口，`N-144` 对应 b8 §6 DD 内部冲突，保留两条可分别按来源检索。
- **影响**：同 `N-136`；不新增独立返工面。
- **严重度**：**P1**。导致返工——DD 需统一 M-11 ④ 表述。
- **实现期处置**：落地口径见 `N-136`；本条仅登记冲突面。
- **状态**：待处置

### N-145 六类敏感模式 L274 Q11 简表与 L2651 §9.6 定稿不一致，取 L2651（含 _cipher/base64）（原 pf_b8 §六③）

- **位置**：DD L274 Q11 简表 vs L2651 §9.6；`tmp_rsk\pf_b8_report.md` §6。
- **现象**：六类敏感模式两处列举不一致：L274 Q11 简表缺 `_cipher` / `base64`，L2651 §9.6 定稿含这两类。
- **实测证据**：① 实测方法 = 两处模式清单逐项比对；实测结果 = 取 L2651 §9.6 定稿口径。② 实测方法 = 检查 PF-60 实现；实测结果 = 按含 `_cipher` / `base64` 的定稿口径落地，未按简表缩小扫描范围。
- **影响**：敏感模式识别范围以定稿为准，简表需同步，否则读者会误判覆盖范围。
- **严重度**：**P2**。文档口径不一致——定稿明确，落地无推定。
- **实现期处置**：按 L2651 §9.6 落地；建议 DD 同步 L274 简表。
- **状态**：待处置

### N-146 DOC-48 SD evaluatePermission 2 参（L2313）vs 3 参（L2324），按 3 参落地（原 pf_b8 §六④）

- **位置**：SD L2313（2 参）vs L2324（3 参）；`tmp_rsk\pf_b8_report.md` §6。
- **现象**：SD 两处 `evaluatePermission` 签名参数个数不一致。
- **实测证据**：① 实测方法 = SD 两处签名对照；实测结果 = 前段 2 参、后段详细签名 3 参。② 实测方法 = 检查 IAM 适配与 Principal javadoc；实测结果 = 按后段 3 参落地，并登记差异。
- **影响**：IAM 适配层以 3 参为准；若按 2 参编写客户端将不匹配，需 SD 修订前段。
- **严重度**：**P2**。文档口径不一致——以后段详细签名为准。
- **实现期处置**：按 3 参落地；Principal javadoc 登记 b8 §六④。
- **状态**：待处置

### N-147 PF-70 两形参未命名，按 SD 成员访问形态落 dtoType/contractFields（原 pf_b8 §六⑤）

- **位置**：DD §3.2 PF-70；SD 成员访问形态；`tmp_rsk\pf_b8_report.md` §6。
- **现象**：PF-70 两形参 DD 未给名，影响可读性与调用文档一致性。
- **实测证据**：① 实测方法 = DD 签名与 SD 成员访问表达式对照；实测结果 = 推定 `dtoType` / `contractFields` 与 SD 访问形态自洽。② 实测方法 = 检查实现；实测结果 = 两形参按该命名落地，未改变参数类型或顺序。
- **影响**：若 DD 另定名称，需注释 / 文档级返工；语义不变。
- **严重度**：**P2**。命名推定——不影响语义。
- **实现期处置**：按 `dtoType` / `contractFields` 落地；javadoc 登记 b8 §六⑤。
- **状态**：待处置

### N-148 N-2 加法口径冲突面（同 N-126 缺口面），若为乘法仅改 applyMargin 单方法（原 pf_b8 §六⑥）

- **位置**：DD §3.2 N-2 两处候选公式；`tmp_rsk\pf_b8_report.md` §6。
- **现象**：同 `N-126` 所述 N-2 公式两候选，本条为 DD 内部冲突面登记（双登记不重复计数）。
- **实测证据**：① 实测方法 = 与 `N-126` 同一次交叉印证；实测结果 = 推定加法 scale6。② 实测方法 = 返工面定位；实测结果 = 若 DD 裁定乘法，仅 `applyMargin` 单方法及其测试断言需改，FTP / PF-39 其他链路不动。
- **影响**：返工面收敛 `applyMargin` 单方法。
- **严重度**：**P2**。公式口径推定——有交叉印证。
- **实现期处置**：落地口径见 `N-126`；本条仅登记冲突面。
- **状态**：待处置

### N-149 缓建 3 类汇总：TierMatcher / TierCoverage（见 N-114）+ Pricer（见 N-129），待 DD 补参裁定后一次补交付（原 pf 三批缓建登记）

- **位置**：DD §3.2 PF-30/31/33（`N-114`）+ N-1（`N-129`）；`tmp_rsk\pf_b6_report.md` §四 / `tmp_rsk\pf_b8_report.md` §5。
- **现象**：pf 三批共 3 个宿主类整类缓建：TierMatcher、TierCoverage（候选档位集 / 声明枚举集无承载）与 Pricer（S1 成本四要素无承载）；PricingInput / SixSteps 随 Pricer 缓建。
- **实测证据**：① 实测方法 = pf 包交付清单与 53 类设计口径比对；实测结果 = 57 文件交付中唯一设计缺位为 Pricer 及其关联类型，加上 b6 的 TierMatcher / TierCoverage 两组，合计 3 个宿主类。② 实测方法 = 缓建原因归类；实测结果 = 均为签名承载位缺口，且 `G-PF-52` 禁止发明，不是开发遗漏。③ 实测方法 = 对 `N-114` / `N-129` 处置互查；实测结果 = 两条已分别给输入缺口，本条只做汇总，不重复展开算法。
- **影响**：分档匹配、分档覆盖、定价主流程三项能力待 DD 补参后一次补交付；交付清单、测试基线与 DD 类位表需同时更新。
- **严重度**：**P0**。阻塞编码——整类缓交付汇总登记。
- **实现期处置**：缓建 + 补参建议已登记（`N-114` / `N-129`）；DD v2.0 裁定后一次补交付并更新 mvn 基线。
- **状态**：待处置

---

## 三、批次五严重度与返工面汇总

| 严重度 | 本批条数 | 编号 | 处置原则 |
|---|---:|---|---|
| P0 | 5 | `N-114`、`N-124`、`N-129`、`N-131`、`N-149` | 不臆造签名 / 分量 / 公式；整类或成功分支缓存，待 DD 裁定 |
| P1 | 24 | `N-113`、`N-115`、`N-118`~`N-122`、`N-125`、`N-127`~`N-128`、`N-130`、`N-132`~`N-134`、`N-136`~`N-144`（含双登记） | 可落地子集先落地并显式留痕；补参 / 改判后按返工面补齐 |
| P2 | 8 | `N-116`、`N-117`、`N-123`、`N-126`、`N-135`、`N-145`~`N-148` | 有交叉印证或属文档偏差；DD 补声明 / 统一表述即可 |
| **合计** | **37** | `N-113`~`N-149` | 与全台账 P0 9 / P1 52 / P2 42 对齐 |

> 注：P1 编号区间按连续编号计数，`N-136`/`N-144` 与 `N-126`/`N-148` 的双登记仍各占一个台账编号；§5.4 对主题去重另行说明，不改变 R1 的 103 条物理条目口径。

---

## 四、复核命令

全部命令为**只读**，不修改任何文件、不执行 `mvn`。工作目录 = 项目根 `D:\workspace\neo-banking-system`；`PY` = 任一 Python 3 解释器。

### R1 汇总表 vs 详情 vs 连续性 三重自证

```python
# 用途：证明「汇总表编号序列 == 详情标题编号序列」且「N-47..N-149 连续无重」
import io, re
p = r'docs/04-DD/DD-PRC-01-缺陷登记.md'
s = io.open(p, encoding='utf-8').read()
lines = s.split("\n")
# 汇总表行：以 "| <序号> | `N-xx` |" 开头
tbl = [re.match(r'^\| (\d+) \| `(N-\d+)` \|', l) for l in lines]
tbl = [(int(m.group(1)), m.group(2)) for m in tbl if m]
# 详情标题行："### N-xx "
det = [l[4:].split(' ')[0] for l in lines if re.match(r'^### N-\d+ ', l)]
print('汇总表行数 =', len(tbl), '| 详情条目数 =', len(det))
print('序列逐位相等 =', [n for _, n in tbl] == det)
nums = [int(n[2:]) for n in det]
print('连续无缺 =', nums == list(range(47, 150)), '| 无重复 =', len(set(nums)) == len(nums))
print('序号列 1..103 =', [i for i, _ in tbl] == list(range(1, 104)))
```

**期望输出**：`汇总表行数 = 103 | 详情条目数 = 103`；`序列逐位相等 = True`；`连续无缺 = True | 无重复 = True`；`序号列 1..103 = True`。

### R2 编号域避让复核

```python
# 用途：证明 N-47 起不与 DD v1.9 在用编号冲突
import io, re
dd = io.open(r'docs/04-DD/DD-PRC-01-PRC-价格管理系统-v1.9.md', encoding='utf-8').read()
for pref in ["N", "G", "D", "O", "H", "M"]:
    nums = sorted({int(x) for x in re.findall(r'(?<![A-Za-z0-9])%s-(\d+)' % pref, dd)})
    print('%s-: n=%d min=%d max=%d' % (pref, len(nums), nums[0], nums[-1]))
    assert not (pref == 'N' and max(nums) >= 47), 'N-47 已被占用！'
```

**期望输出**：`N-: n=46 min=1 max=46`（`assert` 不触发），其余前缀 max 分别为 15 / 9 / 12 / 12 / 18。

### R3 体例与编码复核（BOM / CRLF / 末行换行）

```python
import io, hashlib, os
p = r'docs/04-DD/DD-PRC-01-缺陷登记.md'
raw = io.open(p, "rb").read()
print('bytes =', len(raw), '| > 15000 =', len(raw) > 15000)
print('BOM =', raw[:3] == b'\xef\xbb\xbf', '| CR =', raw.count(b'\r'), '| 末行换行 =', raw.endswith(b'\n'))
print('lines =', raw.count(b'\n'), '| md5 =', hashlib.md5(raw).hexdigest())
```

**期望输出**：`bytes > 15000` 为 `True`；`BOM = False`、`CR = 0`、`末行换行 = True`。

### R4 来源回溯复核（6 主缺口 + 29 明细 + 8 条全在册）

```python
import io, re
s = io.open(r'docs/04-DD/DD-PRC-01-缺陷登记.md', encoding='utf-8').read()
# 6 主缺口：每条详情须出现其来源字母域
for g in "ABCDEF":
    assert ('G-%s' % g) in s, 'G-%s 未回溯' % g
# 29 明细：须出现 "明细 #1" .. "明细 #29"
for n in range(1, 30):
    assert ('明细 #%d' % n) in s, '明细 #%d 未回溯' % n
# 8 条 T 项：须出现 G-PRC-T-01..08
for n in range(1, 9):
    assert ('G-PRC-T-0%d' % n) in s, 'G-PRC-T-0%d 未回溯' % n
print('6 主缺口 + 29 明细 + 8 条 = 全部回溯通过')
```

**期望输出**：`6 主缺口 + 29 明细 + 8 条 = 全部回溯通过`。

### R5 严重度分布复核

```python
import io, re, collections
s = io.open(r'docs/04-DD/DD-PRC-01-缺陷登记.md', encoding='utf-8').read()
lines = s.split('\n')
# 汇总表严重度列
sev = [l.split('|')[5].strip().strip('*') for l in lines if re.match(r'^\| \d+ \| `N-\d+` \|', l)]
print(collections.Counter(sev), '| 总', len(sev))
print('非全同档 =', len(set(sev)) >= 2)
```

**期望输出**：`Counter({'P2': 42, 'P1': 52, 'P0': 9}) | 总 103`；`非全同档 = True`。

### R6 位置行号复核（抽查 6 处）

```python
import io
sd = io.open(r'docs/03-SD/SD-PRC-01-PRC-价格管理系统.md', encoding='utf-8').read().split('\n')
dd = io.open(r'docs/04-DD/DD-PRC-01-PRC-价格管理系统-v1.9.md', encoding='utf-8').read().split('\n')
chk = [('SD', 454, 'expected_status'), ('SD', 500, '四段业务键'), ('SD', 508, '四段业务键'),
       ('SD', 468, 'approval_conclusion'), ('SD', 381, 'pricing_method'), ('SD', 397, 'pricing_method')]
for src, ln, key in chk:
    body = (sd if src == "SD" else dd)[ln - 1]
    print('%s L%d 含 %r = %s' % (src, ln, key, key in body))
print('DD L1149 落列 approval_status =', 'approval_status' in dd[1148])
```

**期望输出**：6 行全部 `True`；末行 `DD L1149 落列 approval_status = True`（证明 DD 落列与 SD 列名不符，即 N-52 现象成立）。

### R7 缺口体量复核（42 表 / 3 张 4 列 / 39 张 3 列 / 11 张核心表）

```python
import io, re
sd = io.open(r'docs/03-SD/SD-PRC-01-PRC-价格管理系统.md', encoding='utf-8').read().split('\n')
dd = io.open(r'docs/04-DD/DD-PRC-01-PRC-价格管理系统-v1.9.md', encoding='utf-8').read().split('\n')
seg = sd[370:910]
h4 = sum(1 for l in seg if l.strip() == '| 列 | 类型 | 约束 | 说明 |')
h3 = sum(1 for l in seg if l.strip() == '| 列 | 类型 | 说明 |')
sec = sum(1 for l in seg if l.startswith('#### `'))
print('表节 =', sec, '| 4 列 =', h4, '| 3 列 =', h3, '| 合计 =', h4 + h3)
print('9.2 子节 =', sum(1 for l in dd[1944:2237] if l.startswith('#### 9.2.')))
print('DD record 命中 =', len(re.findall(r'\brecord\s+([A-Z]\w*)', '\n'.join(dd))))
```

**期望输出**：`表节 = 42 | 4 列 = 3 | 3 列 = 39 | 合计 = 42`；`9.2 子节 = 8`；`DD record 命中 = 0`。

### R8 第四批（Port 层）来源回溯复核（19 + 5 + 1 = 23 条全在册 + 别名可检索）

```python
# 用途：证明第四批 23 条全部可回溯到源报告，且原 G-xx 编号作检索别名保留
import io, re
s = io.open(r'docs/04-DD/DD-PRC-01-缺陷登记.md', encoding='utf-8').read()
# ① 19 条 Port 缺口别名：G-01..G-19 中除 G-07 / G-18（已被 N-85 / N-82 覆盖）外均须出现
for n in range(1, 20):
    alias = 'G-%02d' % n
    hit = alias in s
    if n in (7, 18):
        print('%-5s 已覆盖（N-%d）→ 正文出现 = %s' % (alias, 85 if n == 7 else 82, hit))
    else:
        assert hit, '%s 未回溯' % alias
# ② 未编号项定标 G-20 与 5 条 DD 内部不自洽
for tag in ['G-20'] + ['DD-0%d' % i for i in range(1, 6)]:
    assert tag in s, '%s 未回溯' % tag
# ③ 第四批 23 条编号齐备
nums = {int(x) for x in re.findall(r'### (N-(\d+)) ', s)}
missing = [n for n in range(90, 113) if n not in nums]
print('第四批缺失编号 =', missing)
print('第四批条数 =', len([n for n in nums if 90 <= n <= 112]))
```

**期望输出**：`G-07 已覆盖（N-85）→ 正文出现 = True`、`G-18 已覆盖（N-82）→ 正文出现 = True`；`第四批缺失编号 = []`；`第四批条数 = 23`。

### R9 第五批（pf 三批）来源回溯复核（37 条全在册 + 别名可检索 + 编号连续）

```python
# 用途：证明第五批 37 条全部可回溯到三份交付简报，G-PF-B6/B7/B8 临时编号作检索别名保留
import io, re
s = io.open(r'docs/04-DD/DD-PRC-01-缺陷登记.md', encoding='utf-8').read()
for n in range(113, 150):
    assert ('### N-%d ' % n) in s, 'N-%d 详情缺失' % n
for tag in ['G-PF-B6-01', 'G-PF-B6-02', 'G-PF-B7-09', 'G-PF-B8-19', 'G-PF-B8-06']:
    assert tag in s, '%s 别名未回溯' % tag
nums = {int(x) for x in re.findall(r'### (N-(\d+)) ', s)}
missing = [n for n in range(113, 150) if n not in nums]
print('第五批缺失编号 =', missing)
print('第五批条数 =', len([n for n in nums if 113 <= n <= 149]))
print('总条数 =', len(nums))
```

**期望输出**：`第五批缺失编号 = []`；`第五批条数 = 37`；`总条数 = 103`。

---

## 五、批次来源

### 5.1 批次一：编码 1a 输入裁定批（6 条，`N-47` ~ `N-52`）

| 项 | 内容 |
|---|---|
| 来源文件 | `prc_domain_spec.md`（882 行 / UTF-8 无 BOM / 纯 LF） |
| 来源章节 | `## 五、缺口清单（待 DD v2.0 处置）` L798 ~ L882 |
| 主缺口定位 | `G-A` L800、`G-B` L804、`G-C` L810、`G-D` L814、`G-E` L818、`G-F` L833 |
| 附带证据章节 | 第一节「命名约定裁定 / 类型映射」L1~L35、第四节「枚举列映射」L740~L797 |
| 登记条数 | 6（`N-47` ~ `N-52`） |
| 触发背景 | 编码 1a（`domain.model` 42 表 record）开工前，对 SD/DD 契约完整性做全量核查，发现两文档 `record` 定义命中 0、39 表无约束列、`approval_conclusion` 三处值集不等、§4.12 五处落列错 |

### 5.2 批次二：归属列明细批（29 条，`N-53` ~ `N-81`）

| 项 | 内容 |
|---|---|
| 来源文件 | `prc_domain_spec.md` |
| 来源章节 | `## 五、缺口清单` 之「**附：逐项推定 / 缺口明细（29 条）**」表 L851 ~ L881 |
| 表结构 | `| # | 表 | 问题 | 原文 |`，29 行数据（#1 ~ #29） |
| 映射规则 | 明细 #n → `N-(52+n)`，`n` = 1..29，**逐行一一对应，不合并、不遗漏** |
| 登记条数 | 29（`N-53` ~ `N-81`） |
| 分布 | 19 张表：`pr_scheme_publish_attempt` 2、`pr_tier_spread` 1、`pr_tier_validate_result` 1、`pr_disc_promotion` 1、`pr_disc_promotion_version` 2、`pr_disc_coupon_batch` 1、`pr_disc_coupon` 2、`pr_disc_waiver` 1、`pr_disc_stack_rule` 1、`pr_exec_adjust` 3、`pr_cmp_check_record` 1、`pr_recon_batch` 2、`pr_recon_diff` 2、`pr_recon_uncomparable` 1、`pr_recon_hierarchy_check` 1、`pr_serve_contract` 2、`pr_serve_subscription` 2、`pr_serve_receipt` 2、`pr_gov_perm_domain` 1 |
| 与批次一的关系 | 批次二 = 批次一 `G-C`（29 归属列类型未声明）的**逐条展开**，故 `N-49` 与 `N-53`~`N-81` 构成「总—分」两级登记，`N-49` 保留总述不删 |

### 5.3 批次三：Port 支撑类型批（8 条，`N-82` ~ `N-89`）

| 项 | 内容 |
|---|---|
| 来源文件 | `prc_types_report.md`（13,174 B / 131 行 / UTF-8 无 BOM） |
| 来源章节 | `## 表 4 —— 新登记缺口` L99 ~ L109 |
| 表结构 | `| 编号 | 级别 | 位置 | 现象 | 影响 |`，8 行数据（`G-PRC-T-01` ~ `G-PRC-T-08`） |
| 映射规则 | `G-PRC-T-0n` → `N-(81+n)`，`n` = 1..8 |
| 登记条数 | 8（`N-82` ~ `N-89`） |
| 报告时点 | `mvn -o test` 完成于 2026-11-09T11:34:21+08:00（`Tests run: 220, Failures: 0, Errors: 0, Skipped: 0`） |
| 交付背景 | 29 个 Port 支撑类型（`com.data.prc.domain.model.ref`）交付批，逐条登记该批暴露的 DD 缺口 |
| 与批次一/二的关系 | 批次一/二针对 **42 表 record**（`domain.model`）契约；批次三针对 **29 值对象**（`domain.model.ref`）契约。二者集合不重叠（`ref` 29 类 ⊄ 42 表），故分别登记、不合并 |

### 5.4 五批合计与去重说明

| 批 | 条数 | 编号区间 | 针对对象 | 与相邻批重叠 |
|---|---|---|---|---|
| 批次一 | 6 | `N-47` ~ `N-52` | 42 表 record 契约（总体） | 与批次二为「总—分」关系（`G-C`） |
| 批次二 | 29 | `N-53` ~ `N-81` | 42 表 record 契约（逐列） | 上承 `N-49`，不重复计数 |
| 批次三 | 8 | `N-82` ~ `N-89` | 29 值对象契约 | 与批次一/二集合不重叠 |
| 批次四 | 23 | `N-90` ~ `N-112` | Port 层（20 接口 / 56 方法 / 20 桩）契约 | `G-07` 并入 `N-85`、`G-18` 并入 `N-82`，**不重复计数**（见 5.5） |
| 批次五 | 37 | `N-113` ~ `N-149` | pf 纯函数（§3.2 PF 表 51 类位 + §3.3 N-1~N-5）冻结签名承载位缺口与 DD v2.0 内部冲突 | 与批次一~四集合不重叠；`N-126`/`N-148`、`N-136`/`N-144` 为「缺口面 + 冲突面」双登记（处置互引），不重复计数（见 5.6） |
| **合计** | **103** | `N-47` ~ `N-149` | — | — |

> **去重判据**：`N-49`（29 归属列类型未声明）与 `N-53`~`N-81`（逐列明细）为同一缺口的「总述 + 分项」，**按体例保留两级**（总述给统计与影响面，分项给可执行的逐条裁定）；`N-90`（5 类型整体缺声明）与 `N-92` / `N-93`（字段集细则）同为「总—分」两级，`N-91`（命名二义）为同批第 5 个类型的独立子问题。除此之外 66 条两两不重复。判据：任意两条的「位置」行不指向同一 `(文件, 行号, 列名/要素)` 三元组。

### 5.5 批次四：Port 层实测缺口批（23 条，`N-90` ~ `N-112`）

| 项 | 内容 |
|---|---|
| 来源文件 | `prc_port_spec.md`（Port 层冻结规格 + §五/§六 缺口）、`prc_port_p1_report.md` ~ `prc_port_p9_report.md`（9 批实测报告）、`prc_port_p9_report.md` §8「缺口汇总」 |
| 来源章节 | `prc_port_spec.md` L594~L630（§六 缺口登记 `G-01`~`G-18`）；`prc_port_p9_report.md` §8.2（`G-19`）；`prc_port_p8_report.md` §11（`DD-01`~`DD-05`）；`prc_port_p5_report.md` §8.1（`FTP_` 未编号项） |
| 触发背景 | Port 层 20 接口 / 56 方法 / 20 桩交付完成（`data-prc-service` 实测 **1,114 用例 / 0 失败 / 0 错误 / 0 跳过**，62 个测试类 surefire 报告汇总），把 P0~P9 九批实测中发现的契约缺口统一入账 |
| 登记条数 | 23（`N-90` ~ `N-112`） |
| 编号避让 | 来源用 `G-01`~`G-20`，与 DD v1.9 的 `G-1`~`G-15` 撞号（根因十一），故一律改 `N-` 前缀；原编号保留为检索别名 |
| 推定项处置 | P0~P8 各批共 **32 条「实现期推定口径」**（实测：`P2-01`~`P2-07` 7 条 + `T-1`~`T-11` 11 条 + `P-1`~`P-5`（P6 批）5 条 + `P-1`~`P-6`（P7 批）6 条 + P3 批混在 `L-*` 遗留清单中的推定口径 3 条，即 `L-2` / `L-3` / `L-4`）**本批不登记**：台账 §1.1 第 4 条规定推定项须标「待 DD v2.0 追认」，与缺口条目的 8 要素体例不同，混登会破坏台账结构，留待下一批单列登记。**注**：`P2` / `P3` / `P7` 三批的 `L-*` 族（8 + 8 + 6 = 22 条）多数为「遗留 / 限制 / 未实现」项而非推定口径，不计入上述 32 条 |

**逐条映射（新编号 ↔ 原 Port 层编号 ↔ 严重度 ↔ 来源批次）**：

| 新编号 | 原编号 | 缺口要点 | 严重度 | 来源批次（实测：该编号在 `p0`~`p9` 报告中出现处） |
|---|---|---|---|---|
| `N-90` | `G-01` | 5 个 Port 依赖类型无声明源、无字段表 | P0 | p9（§8.2 汇总表） |
| `N-91` | `G-02` | `ExecutionResult` vs `ExecResult` 命名二义 | P1 | p0 / p7 / p9 |
| `N-92` | `G-03` | `RangeRow`/`QuotaDelta`/`LedgerRow`/`Range` 无声明源 + 工厂签名互斥 | P1 | p0 / p9 |
| `N-93` | `G-04` | `QuotaState`/`DataScope` 无字段定义表 | P1 | p7 / p9 |
| `N-94` | `G-05` | `readPerAccountFtp` 零数值 | P1 | p0 / p1 / p9 |
| `N-95` | `G-06` | `ApprovalRequest` 缺 `scene` | P1 | p0 / p9 |
| — | `G-07` | `ApprovalConclusion` 同名二义 → **已被 `N-85` 覆盖，不重复登记** | （P1，见 N-85） | P3 批 |
| `N-96` | `G-08` | §5.2 失败码与 §11 抛出层口径缺口 | P1 | p9（§8.2 汇总表） |
| `N-97` | `G-09` | 12 方法裸返回 vs PT-01 | P1 | p0 / p7 / p8 / p9 |
| `N-98` | `G-10` | `acquireInstance` 形参个数内部冲突 | P2 | p4（p9 §8.2 汇总表**漏列** `G-10`，本批补登） |
| `N-99` | `G-11` | §2.1 多出 3 个 Port | P1 | p4 / p6 / p9 |
| `N-100` | `G-12` | `redeliver` 缺 `attemptNo` | P1 | p5 / p9 |
| `N-101` | `G-13` | T2 原子性无归属 | P1 | p7 / p9 |
| `N-102` | `G-14` | `planCode`/`planVersion` 类型口径 | P2 | p7 / p9 |
| `N-103` | `G-15` | `reportOutcome` 层间参数不一致 | P2 | p9（§8.2 汇总表） |
| `N-104` | `G-16` | `decryptL3` 失败码 `#40` 语义相反 | P1 | p5 / p9 |
| `N-105` | `G-17` | PT-05 幂等键无统一落点 | P1 | p5 / p6 / p9 |
| — | `G-18` | 282 类口径 → **已被 `N-82` 覆盖，不重复登记** | （P2，见 N-82） | P7 / P9 批 |
| `N-106` | `G-19` | 五层编号口径三方冲突 | P1 | p9（p4 原标 `G-11`，p9 改标 `G-19`） |
| `N-107` | （未编号，本台账定标 `G-20`） | `FTP_` 前缀无落点 | P1 | p5 / p9 |
| `N-108` | `DD-01` | T3 模板与四动作不自洽 | P1 | p8 / p9 |
| `N-109` | `DD-02` | `affected=0` 二分口径相反 | P1 | p8 / p9 |
| `N-110` | `DD-03` | PF-40 与 §9.2.5 L2140 互斥（RETURN 后必然 `+delta`） | **P0** | p8 / p9 |
| `N-111` | `DD-04` | PF-41 `+delta` 只对 RESERVE 成立 | P1 | p8 / p9 |
| `N-112` | `DD-05` | 仅 RESERVE 含 `pool_status` 守卫 | P2 | p8 / p9 |

> **本批不重复登记的两条（覆盖关系实测）**：① `G-07`（`ApprovalConclusion` 同名枚举与 record 冲突、§5.2 未标包位）与 `N-85`（标题「`ApprovalConclusion` 同名枚举与 record 冲突」，位置「DD L1149（§4.12）vs DD L1300（§5.2）」）**同一三元组**，覆盖成立；② `G-18`（282 类口径与实测不一致）与 `N-82`（「DD §1.3 类数基线 282 漏计 29 个 Port 支撑类型，实际 main 类数应为 311」）**同一缺口**，覆盖成立，且 `prc_port_spec.md` 自身已注明「台账 `N-82` 已登记；本文件仅引用，不重复登记」。

### 5.6 批次五：pf 三批编码缺口批（37 条，`N-113` ~ `N-149`）

| 项 | 内容 |
|---|---|
| 来源文件 | `tmp_rsk\pf_b6_report.md`（B6 批 Tier/区间/分档组）、`tmp_rsk\pf_b7_report.md`（B7 批 Quota/重价组）、`tmp_rsk\pf_b8_report.md`（B8 批 gov/审计组） |
| 来源章节 | b6 §四（`G-PF-B6-01~02`）、b7 §四（`G-PF-B7-01~09`）+ §五①（ALL_EXISTING 冲突）、b8 §5（`G-PF-B8-01~19`，`B8-07` 空缺并入 `B8-19` 不占号）+ §6（DD 内部冲突 6 项） |
| 触发背景 | DD v2.0 §3.2/§3.3 pf 纯函数三批编码交付完成（20 宿主类 + 16 值对象 + 240 用例，mvn 基线 1647→1718→1809→1887 全绿；缓建 3 类 TierMatcher / TierCoverage / Pricer），把三批 javadoc 与简报登记的冻结签名承载位缺口、推定项与 DD 内部冲突统一入账 |
| 登记条数 | 37（`N-113` ~ `N-149`） |
| 编号避让 | 来源用 `G-PF-B6/B7/B8-xx` 临时编号，本台账一律改 `N-` 前缀承接；临时编号保留为检索别名（同批次四口径）。DD v2.0 自身在用 `G-PF-47`/`G-PF-52`~`G-PF-63` 与本批临时号分属不同子域（见 §1.2 第五套 G 域行），不冲突 |
| 与批次一~四的关系 | 批次一~四针对 42 表 record / 29 值对象 / Port 层契约；批次五针对 pf 纯函数冻结签名的承载位缺口与 DD v2.0 内部冲突，集合不重叠、不重复计数（`N-126` 与 `N-148`、`N-136` 与 `N-144` 为同一主题的「缺口面 + 冲突面」双登记，处置互引） |

**逐条映射（新编号 ↔ 原临时编号 ↔ 严重度 ↔ 来源）**：

| 新编号 | 原编号 | 严重度 | 来源 |
|---|---|---|---|
| `N-113` | `G-PF-B6-01` | P1 | b6 §四 |
| `N-114` | `G-PF-B6-02` | P0 | b6 §四 |
| `N-115` | `G-PF-B7-01` | P1 | b7 §四 |
| `N-116` | `G-PF-B7-02` | P2 | b7 §四 |
| `N-117` | `G-PF-B7-03` | P2 | b7 §四 |
| `N-118` | `G-PF-B7-04` | P1 | b7 §四 |
| `N-119` | `G-PF-B7-05` | P1 | b7 §四 |
| `N-120` | `G-PF-B7-06` | P1 | b7 §四 |
| `N-121` | `G-PF-B7-07` | P1 | b7 §四 |
| `N-122` | `G-PF-B7-08` | P1 | b7 §四 |
| `N-123` | `G-PF-B7-09` | P2 | b7 §四 |
| `N-124` | `G-PF-B8-01` | P0 | b8 §5 |
| `N-125` | `G-PF-B8-02` | P1 | b8 §5 |
| `N-126` | `G-PF-B8-03` | P2 | b8 §5 |
| `N-127` | `G-PF-B8-04` | P1 | b8 §5 |
| `N-128` | `G-PF-B8-05` | P1 | b8 §5 |
| `N-129` | `G-PF-B8-06` | P0 | b8 §5 |
| — | `G-PF-B8-07` | — | 编号空缺，并入 `B8-19` 不占号（b8 简报 §5 明示） |
| `N-130` | `G-PF-B8-08` | P1 | b8 §5 |
| `N-131` | `G-PF-B8-09` | P0 | b8 §5 |
| `N-132` | `G-PF-B8-10` | P1 | b8 §5 |
| `N-133` | `G-PF-B8-11` | P1 | b8 §5 |
| `N-134` | `G-PF-B8-12` | P1 | b8 §5 |
| `N-135` | `G-PF-B8-13` | P2 | b8 §5 |
| `N-136` | `G-PF-B8-14` | P1 | b8 §5 |
| `N-137` | `G-PF-B8-15` | P1 | b8 §5 |
| `N-138` | `G-PF-B8-16` | P1 | b8 §5 |
| `N-139` | `G-PF-B8-17` | P1 | b8 §5 |
| `N-140` | `G-PF-B8-18` | P1 | b8 §5 |
| `N-141` | `G-PF-B8-19` | P1 | b8 §5 |
| `N-142` | （b7 §五①） | P1 | b7 §五 |
| `N-143` | （b8 §六①） | P1 | b8 §六 |
| `N-144` | （b8 §六②） | P1 | b8 §六 |
| `N-145` | （b8 §六③） | P2 | b8 §六 |
| `N-146` | （b8 §六④） | P2 | b8 §六 |
| `N-147` | （b8 §六⑤） | P2 | b8 §六 |
| `N-148` | （b8 §六⑥） | P2 | b8 §六 |
| `N-149` | （b6 §四 + b8 §5 B8-06） | P0 | b6 + b8（缓建汇总） |

---

## 六、本文件变更记录

| 版本 | 日期 | 性质 | 变更摘要 | 条数 | 编号区间 |
|---|---|---|---|---|---|
| **v1.0** | 2026-11-09 | **首版建账** | 首次建立 PRC DD 缺口台账。① 确立编号体系：`N-` 前缀沿用 DD 评审发现项域，从 `N-47` 起（DD v1.9 已用到 `N-46`），止于 `N-89`，连续无跳号无重复；② 登记批次一 `N-47`~`N-52`（6 条主缺口 `G-A`~`G-F`，来源 `prc_domain_spec.md` L800~L847）；③ 登记批次二 `N-53`~`N-81`（29 条归属列明细，来源同文件 L851~L881）；④ 登记批次三 `N-82`~`N-89`（8 条 Port 支撑类型缺口，来源 `prc_types_report.md` 表 4 L102~L109）；⑤ 建立 §四 复核命令 7 条（R1~R7，只读、不跑 `mvn`）；⑥ 严重度按「阻塞编码 / 导致返工 / 仅文档偏差」三档区分，分布 P0 2 / P1 12 / P2 29 / P3 0。 | **43** | `N-47` ~ `N-89` |
| **v1.1** | 2026-11-09 | **追加批次四（Port 层）** | ① 新增批次四 23 条：`N-90`~`N-106` 承接 `prc_port_spec.md` §五/§六 的 19 条 Port 层实测缺口（`G-01`~`G-19`，其中 `G-07` 并入 `N-85`、`G-18` 并入 `N-82`，实落 17 号）、`N-107` 承接 `FTP_` 前缀无落点的未编号项（定标 `G-20`）、`N-108`~`N-112` 承接 `DD-01`~`DD-05` 五条 DD 内部不自洽；② **编号避让**：来源第三套 `G-01`~`G-20` 与 DD 内 `G-1`~`G-15` 同前缀同数字形态撞号（根因十一「缺陷编号两套体系并行撞号」），一律改 `N-` 前缀，原编号保留为检索别名；§1.2 补第三套 `G` 域一行与「第三套存在与避让」专段；③ **本批最严重项 `N-110`（原 `DD-03`）**：PF-40 守恒式 `granted == reserved + consumed + returned + available` 与 §9.2.5 L2140 派生式 `available = limit - reserved - consumed` 互斥，RETURN 后 `returned` 与 `available` 双重计数，用例实测偏差 `+20.00`，后果为「执行一次 RETURN 即永久误报 `QUOTA_CONSERVATION_BROKEN`(#52)」，定 **P0**；④ 严重度分布更新为 P0 4 / P1 29 / P2 33 / P3 0；⑤ §四 复核命令增至 8 条（新增 **R8** 第四批来源回溯），R1 / R5 期望值同步更新为 66 / `N-47`~`N-112`；⑥ 新增 §5.5 批次四来源与逐条映射表（新编号 ↔ 原编号 ↔ 严重度 ↔ 来源批次），§5.4 更名「四批合计」；⑦ P0~P8 各批 **32 条实现期推定口径不登记**（实测口径见 §5.5；体例不同，留待下一批单列）。 | **66** | `N-47` ~ `N-112` |
| **v1.2** | 2026-11-26 | **追加批次五（pf 三批）** | ① 新增批次五 37 条：`N-113`~`N-149` 承接 pf 三批编码交付（B6/B7/B8 批，20 宿主类 + 16 值对象 + 240 用例，mvn 基线 1647→1887 全绿）简报登记的冻结签名承载位缺口、推定项与 DD 内部冲突，`G-PF-B6/B7/B8-xx` 临时编号保留为检索别名（`B8-07` 空缺并入 `B8-19` 不占号）；② 缓建 3 类（TierMatcher / TierCoverage / Pricer）汇总登记为 `N-149`（P0），待 DD 补参裁定后一次补交付；③ §1.2 编号域补第五套 `G-PF-*` 域一行（14 套），§1.2.2 实测表同步补行，§1.2.3 硬规则改「五套 `G` 前缀域并存」，§1.3 分配表补第五批行、映射规则补 ⑤；④ 本批 P0 五项：`N-114`（TierMatcher/TierCoverage 整类缓交付）、`N-124`（PF-36 整方法缓存）、`N-129`（Pricer 整类缓交付，G-PF-52 传导）、`N-131`（PF-58 成功分支死结）、`N-149`（缓建汇总）；⑤ 严重度分布更新为 P0 9 / P1 52 / P2 42 / P3 0；⑥ §四 复核命令增至 9 条（新增 **R9** 第五批来源回溯），R5 期望值同步更新为 103 条 / `Counter({'P2': 42, 'P1': 52, 'P0': 9})`；⑦ 新增 §5.6 批次五来源与逐条映射表，§5.4 更名「五批合计」。 | **103** | `N-47` ~ `N-149` |

> **后续版本约束**：① 编号只增不改，`N-47`~`N-149` 永久占用；② 新增缺口从 `N-150` 起；③ 状态流转仅允许 `待处置` → `已处置待追认` → `已闭环`，每次流转须在 §六 追加一行版本记录并注明 DD 追认版本号；④ 关闭条目不得删除，仅改状态并在 §六 留痕；⑤ 批次四的 23 条正文均保留原 Port 层编号（`G-01`~`G-20`、`DD-01`~`DD-05`）、批次五的 37 条正文均保留原 pf 三批临时编号（`G-PF-B6/B7/B8-xx`）作检索别名，后续追认关闭时**不得删除别名**（读者需双向对照）。
