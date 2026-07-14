# NoitaCraft 施法引擎规范

> **版本**: 1.1 — 基于重构后的 SpellCasterEngine @ 2026-07-14
> **目标**: 完整、可实现的 Noita 风格施法逻辑规范，作为所有后续增量开发的权威参考
> **覆盖范围**: 施法循环、法术类型处理、触发/载荷系统、多重施法、修正、召回、Divide By、被动法术、始终施放、材料法术

> **1.1 实现说明**: 本文中的施法语义保持不变；实现已将共享状态拆为
> `CastContext`（牌库游标、召回池、总消耗、最终发射计划）和
> `SpellBlockState`（读法数、修正栈、pending triggers、Divide By、形状与散射）。
> 主链、HIT/TIMER/DEATH 载荷及嵌套载荷各自创建独立 `SpellBlockState`，不再依赖
> `snapshotModifiers()/restoreModifiers()` 对共享可变状态做人工回滚。新增法术的数据格式与
> 扩展步骤见 [ADDING_SPELLS.md](ADDING_SPELLS.md)。

---

## 目录

1. [核心概念与术语](#1-核心概念与术语)
2. [法杖属性](#2-法杖属性)
3. [法术类型与属性](#3-法术类型与属性)
4. [施法流程总览](#4-施法流程总览)
5. [主施法循环详解](#5-主施法循环详解)
6. [各法术类型处理详解](#6-各法术类型处理详解)
7. [触发/载荷系统](#7-触发载荷系统)
8. [一分为多 (Divide By)](#8-一分为多-divide-by)
9. [多重施法语义](#9-多重施法语义)
10. [修正系统](#10-修正系统)
11. [召回系统](#11-召回系统)
12. [始终施放 (Always Cast)](#12-始终施放-always-cast)
13. [法力计算](#13-法力计算)
14. [延迟与充能](#14-延迟与充能)
15. [散射与方向](#15-散射与方向)
16. [被动法术预处理](#16-被动法术预处理)
17. [加载与发射](#17-加载与发射)
18. [投射物实体层](#18-投射物实体层)
19. [法术数据模型](#19-法术数据模型)
20. [十四示例详解](#20-十四示例详解)
21. [边缘情况与错误处理](#21-边缘情况与错误处理)
22. [未来扩展点](#22-未来扩展点)

---

## 1. 核心概念与术语

| 术语 | 英文 | 变量/类 | 定义 |
|------|------|---------|------|
| **施法数** | Casts Per Click | `CastContext.remainingCasts` | 本次右键点击将产生的独立法术链数量。初始值 = `wand.spellsPerCast`，不再由多重施法修改 |
| **读法数** | Read Count | `SpellBlockState.remainingReads` | 当前法术链中还需读取的法术数。每读取一个投射物消耗1，多重施法增加 N-1 |
| **触发数** | Trigger Count | `SpellExecutionData.triggerCount` | 触发型投射物携带的载荷层数，与投射物数量和多重施法数量相互独立 |
| **法术链** | Spell Chain | `LoadedSpell` 列表(同链) | 一次 `remainingCasts` 迭代中加载的所有投射物法术。属于同一施法数下的子批次 |
| **法术块** | Spell Block | `payloads` Map | 触发式投射物的载荷(被触发的法术)。是一个独立的迷你施法上下文，与主链的延迟/散射隔离 |
| **装载/上膛** | Load | `CastContext.loadedSpells` | 已读取完毕、准备发射的投射物。`loadedSpells` 是所有法术链投射物的并集 |
| **已释放** | Casted | `CastContext.castedSpells` | 已经处理过的法术(用于召回)。触发载荷中的法术也会被标记为 casted |
| **召回** | Recall | `CastContext.drawNext(block)` | 当 spellQueue 为空且 `remainingReads>0` 时，从 `castedSpells` 重新读取；防重集合属于当前 block |
| **载荷** | Payload | `LoadedSpell.payloads` | 触发式投射物携带的子法术块。按 `TriggerType` 分类(HIT/TIMER/DEATH) |
| **修正修饰数** | Modifier Application Count | `SpellModifierData.remainingApplications` | 修正可作用的投射物数量。多重施法可放大此计数 |
| **速度加成** | Speed Multiplier | `wand.speedMultiplier` | 法杖隐藏属性，修饰投射物飞行速度(默认1.0) |
| **累加器** | Pending Accumulator | `SpellBlockState.pendingTriggers` | block 内按 TriggerType 保存，在下一个投射物处原子取出并清零 |

### 1.1 施法数 vs 读法数 vs 触发数的区别

```
右键点击(一次) — spellsPerCast=3 的示例
├── 法术链#1 (remainingCasts=2) ← 施法数控制链数
│   ├── 投射物A (readCount -= 1) ← 读法数控制块内法术
│   ├── 修正修饰B (readCount 不变) ← 不消耗,粘附后续
│   └── 投射物C (readCount -= 1) ← A与C共享修正B
├── 法术链#2 (remainingCasts=1) ← 新链,修正栈被清除
│   └── 投射物D
├── 法术链#3 (remainingCasts=0) ← 最后一链
│   └── 投射物E
(remainingCasts=0 → 循环终止, 剩余法术留在队列下轮右键)
```

触发数仅用于触发式投射物的载荷层：
```
触发火花弹 (triggerCount=2)
├── 命中时发射载荷#1 ← 独立的法术块，不贡献主链延迟/散射
└── 命中时发射载荷#2
```

---

## 2. 法杖属性

| 属性 | Java 字段 | 默认值 | 说明 |
|------|-----------|--------|------|
| `shuffle` | `WandData.shuffle()` | false | 乱序：每次充能后法术队列重新随机排列 |
| `spellsPerCast` | `WandData.spellsPerCast()` | 1 | 初始施法数(法术链数) |
| `castDelay` | `WandData.castDelay()` | 0 | 法杖基础施放延迟(刻) |
| `rechargeTime` | `WandData.rechargeTime()` | 0 | 法杖基础充能时间(刻) |
| `manaMax` | `WandData.manaMax()` | 100 | 法力最大值 |
| `manaChargeSpeed` | `WandData.manaChargeSpeed()` | 10 | 自然法力回复速度(每刻) |
| `capacity` | `WandData.capacity()` | 4 | 法杖可装载的法术数上限 |
| `spread` | `WandData.spread()` | 0 | 基础散射角(度) |
| `speedMultiplier` | `speedMultiplier`(构造器参数) | 1.0 | 速度加成(隐藏属性，已显化) |
| `currentMana` | `currentMana`(构造器参数) | manaMax | 施法时的当前法力值 |

---

## 3. 法术类型与属性

### 3.1 SpellType 枚举(完整)

```java
PROJECTILE        // 投射物：向前发射
STATIC_PROJECTILE // 静态投射物：原地生成(velocity=0)
MODIFIER          // 修正：修改后续投射物属性(不消耗 readCount)
MULTICAST         // 多重施放：扩大 readCount/remainingCasts
TRIGGER_HIT       // 追加触发(命中)：为下一个投射物附加 HIT 触发层
TRIGGER_TIMER     // 追加定时触发：为下一个投射物附加 TIMER 触发层
TRIGGER_DEATH     // 追加死亡触发：为下一个投射物附加 DEATH 触发层
DIVIDE_BY         // 一分为多：将下一个投射物复制 N 次
MATERIAL          // 材料：发射投射物,命中时放置方块
OTHER             // 其他：特殊法术(随机/音乐/混乱)
UTILITY           // 实用：非攻击性功能(传送/变形/建造)
PASSIVE           // 被动：预处理阶段应用效果,施法时等同空法术
```

### 3.2 SpellData 核心字段

```java
record SpellData(
    String id,           // 唯一标识符(如 "spark_bolt")
    SpellType type,      // 法术类型
    int manaCost,        // 蓝耗
    int castDelay,       // 施放延迟修正(刻)
    int rechargeTime,    // 充能时间修正(取max)
    int uses,            // 当前使用次数
    int maxUses,         // 最大使用次数
    float spread,        // 散射修正(度)
    int spellCount,      // 兼容字段: MULTICAST的重数 / DIVIDE_BY的份数
    boolean isUnlimited, // 无限使用
    int flags,           // 位标志: bit0=isTriggered, bit1=isExhaustive, bit2=isAlwaysCast
    int triggerCount,    // 触发层数(0=非触发) / MULTICAST时存ShapeType.ordinal()
    float damage,        // 伤害值
    float speed,         // 基础速度倍率
    SpellExecutionData execution // 明确的形状、触发、投射物数和数据驱动效果
)
```

`SpellExecutionData` 明确区分 `shape`、`triggerType`、`triggerCount`、
`projectileCount` 和修正效果。旧 JSON 中投射物的 `spell_count` 仍会在定义加载边界转换为
`projectileCount`，引擎内部不再用 `spellCount > 1` 猜测触发层。

### 3.3 flags 位标志解读

| 位 | 掩码 | 含义 | 说明 |
|----|------|------|------|
| 0 | 1 | `isTriggered` | 内置触发投射物(触发火花弹等) |
| 1 | 2 | `isExhaustive` | 穷举多重施法(BURST_X:读取链中所有剩余法术) |
| 2 | 4 | `isAlwaysCast` | 始终施放(0蓝耗,每次右键必定装载) |

### 3.4 类型处理路由表

| 类型 | readCount 消耗 | 装载投射物 | 特殊行为 |
|------|---------------|-----------|---------|
| PROJECTILE | -1 | 是(含 divide factor 乘数) | 快照触发的累加器 → 递归读载荷 |
| STATIC_PROJECTILE | -1 | 是(velocity=0) | 同上 |
| MODIFIER | 不变 | 否 | 推入 activeModifiers 栈 |
| MULTICAST | 不变 | 否 | readCount+=N-1, extendModifiers / BURST_X→穷举 |
| TRIGGER_HIT | 不变 | 否 | pendingHitTrigger++ |
| TRIGGER_TIMER | 不变 | 否 | pendingTimerTrigger++ |
| TRIGGER_DEATH | 不变 | 否 | pendingDeathTrigger++ |
| DIVIDE_BY | 不变 | 否 | `divideFactor=min(divideFactor*N,4096)`；饱和后忽略后续 Divide By |
| MATERIAL | -1 | 是 | 不预消耗使用次数(投射物成功放置后才消耗) |
| UTILITY/OTHER | -1 | 否 | processOtherSpell |
| PASSIVE | -1 | 否 | 只减 readCount,不产生任何效果 |

---

## 4. 施法流程总览

```
右键点击
  │
  ├── Step 0: 前置检查 (冷却/法力非空)
  │
  ├── Step 1: 预处理被动法术
  │   └── processPassiveSpells(spells) → List<PassiveEffect>
  │
  ├── Step 2: 排序法术队列
  │   └── getSpellsInOrder(inventory, shuffle: boolean)
  │       shuffle=true  → Collections.shuffle(spells)
  │       shuffle=false → 保持物品栏原始顺序
  │
  ├── Step 3: 构造 CastContext
  │   ├── remainingCasts = spellsPerCast
  │   ├── readCount = 1
  │   ├── spellQueue = LinkedList<>(spells)
  │   ├── castedSpells = []
  │   ├── loadedSpells = []
  │   ├── activeModifiers = []
  │   ├── divideFactor = 1
  │   └── pending*Trigger = 0
  │
  ├── Step 4: 主施法循环
  │   └── while (remainingCasts > 0) && hasMoreSpells() && !forceBreak:
  │       ├── resetReadCount()          // readCount = 1
  │       ├── clearRecalledSpells()      // 清空召回记录
  │       ├── clearModifiersForNewChain() // 清空非 always-cast 修正
  │       ├── processSpellBlock()        // 内部循环: 按 readCount 读取
  │       └── remainingCasts--           // 每链后递减
  │
  ├── Step 5: 持久化施法状态
  │   └── queue空→充能(重建队列+清空召回池) / queue非空→存储剩余队列+召回池
  │
  ├── Step 5: 结果判定
  │   ├── loadedSpells 为空 → CAST_FAIL / MANA_DEPLETED
  │   └── loadedSpells 非空 → CAST_SUCCESS
  │
  ├── Step 6: 发射
  │   └── fireLoadedSpells(level, player, ctx, hand)
  │       ├── 计算 multi-shape 方向
  │       └── 逐投射物: 应用散射 → 创建实体 → 传载荷 → 应用修正 → 生成
  │
  └── Step 7: 应用消耗
      ├── 扣除总法力
      ├── 进入施放延迟(cooldown)
      └── 启动充能计时器(recharge)
```

---

## 5. 主施法循环详解

### 5.1 外层循环条件

```
while (remainingCasts > 0) && hasMoreSpells() && !forceBreak:
```

**关键设计**：`hasMoreSpells()` 直接进入循环条件——若队列已空，`remainingCasts` 的剩余链不会开启。法术跨右键循环通过**持久化施法状态**实现：每次施法后，剩余队列和召回池存回法杖。下次右键从上次停下的位置继续。当队列耗尽时，立即充能——从物品栏重建队列、清空召回池（若 `shuffle=true` 则洗牌）。召回仅在同一链内（`readCount > 0` 且 queue 为空）生效。

### 5.2 每次法术链迭代的初始化

```java
ctx.resetReadCount();            // readCount = 1 (每链起始读1个法术)
ctx.clearRecalledSpells();        // 清零召回集合
ctx.clearModifiersForNewChain();  // 清空修正栈(保留 always-cast 修正)
```

`clearModifiersForNewChain()` 实现：
```java
// 只保留标记为 AlwaysCast 的修正
activeModifiers = activeModifiers.stream()
    .filter(mod -> mod.isAlwaysCast())
    .collect(toList());
```

### 5.3 法术块内层循环 (processSpellBlock)

```
while readCount > 0 && !forceBreak:
    spellStack = getNextSpell()       // 从队列取出(或召回)
    if spellStack == null → break     // 无更多可读法术
    
    spellData = spellStack.getSpellData()
    
    if !spellData.hasUses() → readCount--; continue  // 耗尽,跳过
    
    if !canAfford(spellData.manaCost) → forceBreak; break  // 蓝不够
    
    processSpellByType(ctx, stack, data, item)
        ↓ 调用对应的 process*Spell() 方法
```

### 5.4 getNextSpell() — 队列与召回

```
优先从 spellQueue.poll() 取
如果 spellQueue 为空 AND readCount > 0 → 尝试召回(castedSpells)
如果 spellQueue 为空 AND readCount <= 0 → 返回 null (链已满足,自然终止)
    召回规则:
    - 遍历 castedSpells
    - 跳过已在 recalledSpells 或 loadedSpells 中的法术(防无限循环)
    - 找到第一个可用 → 返回
    - 无可用 → 返回 null
```

**原理**: 不消耗 readCount 的法术(修正/多重施法/触发/Divide By)需要一个投射物来完成自身作用——召回就是为了找到那个法术。`readCount > 0` 即表示"当前链还需要法术"，此时触发召回是正确的。当 `readCount == 0`，链已满足，不召回。

**外循环守卫**: 每轮法术链结束后，外循环检查 `hasMoreSpells()`(即 `spellQueue` 是否为空)。若队列已空，`break` 退出外循环——防止 `remainingCasts` 开启一个队列为空的新链。下次右键时物品栏重新读取法术队列，若 `shuffle=true` 则洗牌。

---

## 6. 各法术类型处理详解

### 6.1 PROJECTILE / STATIC_PROJECTILE — `processProjectileSpell()`

**步骤**:

```
1. readCount -= 1                    // 消耗读法数
2. 累加 manaCost, castDelay, rechargeTime(max), spread
3. 从 SpellExecutionData 读取内置 triggerType/triggerCount；投射物数量由 projectileCount 单独表示
4. 快照 pending 累加器:
   addLayers = pendingHitTrigger; pendingHitTrigger = 0
   timerLayers = pendingTimerTrigger; pendingTimerTrigger = 0
   deathLayers = pendingDeathTrigger; pendingDeathTrigger = 0
   addLayers += builtinTrigger      // 内置触发+外部追加合并
5. totalLayers = addLayers + timerLayers + deathLayers
6. consume divideFactor → divideCopies (若1则只装1份)
7. 若有 totalLayers:
   a. 为 HIT 创建独立 SpellBlockState → readPayloadSpells(addLayers)
   b. 为 TIMER 创建独立 SpellBlockState → readPayloadSpells(timerLayers)
   c. 为 DEATH 创建独立 SpellBlockState → readPayloadSpells(deathLayers)
8. 装载 divideCopies 份:
   for i in 0..<divideCopies:
       if i == last → loadProjectileWithPayload(stack, data, payloads) // 消耗修正
       else        → loadProjectileWithPayloadNoConsume(stack, data, payloads) // 共享修正
9. markAsCasted(stack)
10. 消耗使用次数: spellData.consumeUse()
```

**重要**: 每个载荷拥有独立 block，修正、pending trigger、Divide By、形状和散射均不存在共享引用。

### 6.2 MODIFIER — `processModifierSpell()`

```
1. 累加 manaCost, castDelay, rechargeTime(max), spread
2. activeModifiers.add(createModifierData(data))
3. markAsCasted(stack)
4. 不消耗 readCount ← 关键！修正"穿透"到后续法术
```

修正有 `remainingApplications` 属性(默认1)。每次修正被应用到投射物时消耗一次，归零后移除。

**NoitaCraft 与 Noita 的区别**:
- **Noita**: 修正作用于当前施法轮的所有投射物
- **NoitaCraft**: 修正仅作用于当前法术链中后续的投射物(不跨链，不跨触发块)

### 6.3 MULTICAST — `processMulticastSpell()`

**唯一语义**: 多重施法永远在当前链内扩展读法数，不区分首位/中位:

```
N重施法:
    readCount += N-1          // 当前链中多读N-1个法术
    extendModifiers(N-1)      // 修正修饰数也扩展N-1
```

**穷举多重施法(BURST_X, isExhaustive=true)**:
```
remaining = estimateRemainingSpells()  // queue + 可召回且本 block 未见的法术数
extra = max(0, remaining - readCount)
readCount += extra
extendModifiers(extra)
```

不消耗 readCount，不改变 remainingCasts。`hasMoreSpells()` 在外循环条件中自然地防止了队列空时开启新链。

### 6.4 TRIGGER_HIT / TRIGGER_TIMER / TRIGGER_DEATH — `processTriggerSpell()`

```
1. 累加 manaCost, castDelay, rechargeTime, spread
2. 递增对应累加器:
   TRIGGER_HIT   → pendingHitTrigger++
   TRIGGER_TIMER → pendingTimerTrigger++
   TRIGGER_DEATH → pendingDeathTrigger++
3. markAsCasted(stack)
4. 不消耗 readCount  // 触发法术"粘附"到下一个投射物
```

这些累加器在下一个 PROJECTILE 处理时被一次性清零并转移。

### 6.5 DIVIDE_BY — `processDivideBySpell()`

```
1. 累加 manaCost, castDelay, rechargeTime, spread
2. divideFactor = min(divideFactor * spellCount, MAX_DIVIDE_COPIES)
3. 若达到 4096，锁定本 block 的 Divide By 累加器
4. markAsCasted(stack)
5. 不消耗 readCount
```

锁定后、目标投射物之前读到的其他 Divide By 均作为空卡跳过：不扣法力、不扣使用次数、
不增加延迟、不进入召回池，也不消耗 readCount。下一个投射物消费 `divideFactor` 后重置为 1
并解除锁定。

详见 [第8节](#8-一分为多-divide-by)。

### 6.6 MATERIAL — `processMaterialSpell()`

```
1. readCount -= 1
2. 累加 manaCost, castDelay, rechargeTime(max), spread
3. consume divideFactor → divideCopies
4. 装载 divideCopies 份投射物(同 PROJECTILE)
5. markAsCasted(stack)
6. 不消耗使用次数 ← 由 SpellProjectileEntity.placeMaterialBlock() 在成功放置时消耗
```

### 6.7 PASSIVE

```
1. readCount -= 1
2. 无其他效果(被动效果已在预处理阶段应用)
```

### 6.8 UTILITY / OTHER — `processOtherSpell()`

```
1. readCount -= 1
2. 累加 manaCost, castDelay, rechargeTime(max), spread
3. markAsCasted(stack)
```

---

## 7. 触发/载荷系统

### 7.1 三种触发类型

| 类型 | 触发时机 | 坐标系 | 典型法术 |
|------|---------|--------|---------|
| HIT | 投射物首次命中实体/方块 | 命中点 + 父投射物方向 | TRIGGER_SPARK_BOLT |
| TIMER | 投射物存在60刻(timerDelay倒计时) | 当前投射物位置 + 方向 | ADD_TIMER |
| DEATH | 投射物被discard()(过期/命中后/超时) | 当前投射物位置 + 方向 | DEATH_TRIGGER |

### 7.2 载荷产生流程

```
主链读到 TRIGGER_HIT  → pendingHitTrigger++     (累加)
主链读到 PROJECTILE   → 快照累加器 → 清零累加器
                         ↓
                    递归 readPayloadSpells(layers)
                         ↓
                    存储到 LoadedSpell.payloads[TriggerType.HIT]
                         ↓
                    SpellCasterEngine.fireProjectile()
                         ↓
                    projectile.setPayloads(payloads)
                         ↓
                    投射物飞行 → onHit/tick/discard → firePayloadAt()
```

### 7.3 readPayloadSpells() — 载荷迷你引擎

这是触发系统中最关键的部分。载荷法术在一个独立的上下文中读取：

```
readPayloadSpells(layerCount) → List<LoadedSpell>:
    remaining = layerCount
    while remaining > 0:
        spellStack = getNextSpell()       // 继续消耗主 spellQueue
        if PROJECTILE:
            remaining--
            处理嵌套触发(子 add/timer/death + 内置 trigger → 递归 readPayloadSpells)
            consume divideFactor → 复制N份
            装载到 payload 列表
            consumeUse()
        if MULTICAST:
            remaining += N-1              // 载荷中多重施法同样生效
        if MODIFIER:
            推入载荷修正栈(不消耗 remaining)
        if TRIGGER_HIT/TIMER/DEATH:
            递增载荷内的 pending 累加器(不消耗 remaining)
        if DIVIDE_BY:
            乘入载荷内的 divideFactor(不消耗 remaining)
        default:
            remaining--
```

**关键隔离**:
- 载荷内修正栈独立(由每次递归创建新的 `SpellBlockState` 保证)
- 载荷内延迟/散射**不累加**到主链(只有蓝耗累加)
- 载荷内触发的投射物同样递归处理(嵌套触发)

### 7.4 firePayloadAt() — 载荷发射

```java
firePayloadAt(hitPos, parentDir, payloadSpells):
    for each payload:
        在 hitPos 位置创建新 SpellProjectileEntity
        方向 = parentDir (父投射物的坐标系)
        应用载荷携带的修正
        传递嵌套子载荷(payload.payloads → proj.setPayloads())
```

**用户核心需求**: "触发的法术块应用本法术的坐标系" — 载荷发射方向基于父投射物的飞行方向，而非原始玩家朝向。

---

## 8. 一分为多 (Divide By)

### 8.1 乘法叠加模型

```
divideFactor 初始 = 1
DIVIDE_BY_2  → divideFactor *= 2   (=2)
DIVIDE_BY_10 → divideFactor *= 10  (=20)
DIVIDE_BY_3  → divideFactor *= 3   (=60)
SPARK_BOLT   → consume divideFactor → 创建60个火花弹
```

两个 DIVIDE_BY_10 叠加 = 100 个投射物(不是20个)。

叠加采用饱和乘法，硬上限集中定义在
`SpellBlockState.MAX_DIVIDE_COPIES = 4096`：

```java
divideFactor = min((long) divideFactor * spellCount, MAX_DIVIDE_COPIES);
```

首次达到上限的 Divide By 正常结算并锁定累加器；锁定后、目标投射物之前的 Divide By
直接免费丢弃，不再参与计算。这样既不会整数溢出，也不会因恶意或错误牌组无限读取和扣费。

### 8.2 消耗语义

当 PROJECTILE/MATERIAL/STATIC_PROJECTILE 消费 divideFactor 时:

```java
int divideCopies = block.consumeDivideFactor(); // 返回副本数、重置为1并解除锁定
for (int i = 0; i < divideCopies; i++) {
    drafts.add(new LoadedSpell(...));
}
block.consumeModifiers(); // 一张目标法术只消费一次修正应用数
```

资源按“卡”结算而不是按“副本”结算：生效的 Divide By 卡各扣一次自身法力和使用次数，
目标法术只扣一次法力和使用次数；生成的 N 个 `LoadedSpell` 副本不重复扣费。所有副本共享
同一份修正与触发载荷快照，目标法术只消费一次修正应用数。

### 8.3 载荷内 Divide By

载荷通过与主链相同的 `processResolvedSpell()` 解释流程处理 DIVIDE_BY，但使用独立的
`SpellBlockState`，因此其 `divideFactor`、4096 上限和锁定状态均不会泄漏到主链或兄弟载荷。

---

## 9. 多重施法语义

### 9.1 唯一语义: 扩展读法数

多重施法不分首位/中位——永远在当前法术链内扩展读法数:

```
N重施法 → readCount += N-1
         extendModifiers(N-1)  // 修正修饰数同步扩展
```

不消耗 readCount，不改变 remainingCasts。

### 9.2 示例: 四重施法

```
法杖: 四重施法 火花弹 火花弹 火花弹 火花弹
spellsPerCast = 1

处理:
  remainingCasts=1
  四重施法 → readCount = 1 + 3 = 4
  火花弹#1 → readCount=3
  火花弹#2 → readCount=2
  火花弹#3 → readCount=1
  火花弹#4 → readCount=0
  remainingCasts=0 → 循环结束

结果: 1条法术链,4个投射物(共享修正)
```

### 9.3 示例: 法术链中多重施法

```
法杖: 火花弹 四重施法 火花弹 火花弹 火花弹
spellsPerCast = 1

处理:
  火花弹#1 → readCount=0, chain#1结束, remainingCasts=0
  hasMoreSpells=true → 外循环继续
  四重施法 → readCount=1+3=4
  火花弹#2 → readCount=3
  火花弹#3 → readCount=2
  火花弹#4 → readCount=1

结果: 第1链1个,第2链3个投射物
```

### 9.4 修正扩展

多重施法调用的 `extendModifiers(N-1)` 将每个活跃修正修饰数增加 N-1:

```
法杖: 暴击 二重施法 火花弹 火花弹
处理:
  暴击 → activeModifiers = [暴击 ×1]
  二重施法 → extendModifiers(1) → [暴击 ×2]
  火花弹#1 → 消耗暴击1次 → [暴击 ×1]
  火花弹#2 → 消耗暴击1次 → []
```

### 9.5 穷举多重施法(BURST_X)

```
法杖: 暴击 BURST_X 火花弹 火花弹 火花弹 爆炸
spellsPerCast = 1

处理:
  暴击 → modifier
  BURST_X → estimateRemaining = 4, readCount = 4
  火花弹#1 → readCount=3
  火花弹#2 → readCount=2
  火花弹#3 → readCount=1
  爆炸   → readCount=0
  remainingCasts=0 → 循环结束

结果: 4个投射物(共享暴击修正)
```

---

## 10. 修正系统

### 10.1 SpellModifierData

```java
class SpellModifierData {
    String id;
    int remainingApplications;  // 还能生效的次数(默认为1)
    boolean light, homing, critical;
    float homingStrength, criticalChance, explosionRadius;
    float manaCostModifier, spreadModifier, speedModifier, damageModifier;
    float castDelayModifier, rechargeTimeModifier;
    boolean alwaysCast;

    // consume: remainingApplications--, 归零返回null
    SpellModifierData consume();

    // extendApplications: remainingApplications += n, 返回新实例
    SpellModifierData extendApplications(int n);
}
```

### 10.2 修正作用模型(NoitaCraft vs Noita)

```
Noita:
  暴击 火花弹 火花弹
  → 暴击修饰两个火花弹(全局作用)

NoitaCraft:
  暴击 火花弹 火花弹
  → 暴击只修饰第一个火花弹(remainingApplications=1,消耗即移除)
```

**理由**: NoitaCraft 采用链式作用模型——修正沿法术链向后流动，每次应用消耗1次修饰数。这与 Noita 不同，是一个刻意的设计选择(用户明确需求)。

### 10.3 修正不跨法术链

```
施法数=1
第1次右键:
  暴击 → modifier
  火花弹 → 消耗暴击 → 发射(带暴击)
  
第2次右键(新链):
  火花弹 → 无修正(新链清空了非alc)
```

### 10.4 修正不跨触发边界

```
主链: 修正 触发火花弹(triggerCount=1) → 修正作用于触发火花弹
载荷: 火花弹 → 不受该修正影响(载荷有独立修正栈)
```

### 10.5 已实现的修正效果

| 修正ID | 效果 | 实现 |
|--------|------|------|
| `light_modifier` | 投射物发光 | `projectile.setLight(true)` |
| `critical_hit` | 30%暴击 | `projectile.setExplosionRadius(1.0f)` |
| `homing_short` | 短距制导 | `projectile.setHoming(true, 0.5f)` |
| `speed_up` | 加速 | `projectile.speed *= 1.5` |
| `damage_up` | 增伤 | `projectile.damage *= 1.5` |

---

## 11. 召回系统

### 11.1 触发条件

当 `spellQueue` 为空且 `readCount > 0` 时触发。不消耗 readCount 的法术(修正/多重施法/触发/Divide By)需要另一个法术来完成自身作用，召回从 `castedSpells` 中寻找那个法术。

```
getNextSpell():
    if !spellQueue.isEmpty() → poll and return
    if readCount <= 0 → return null     // 链已满足,不召回
    // 以下为召回逻辑:
    for each spell in castedSpells:
        if !recalledSpells.contains(spell)
           && !loadedSpells.contains(spell)  // 防召回已上膛法术
           → recalledSpells.add(spell)
           → return spell
```

### 11.2 召回 vs 充能洗牌

| 机制 | 层级 | 触发条件 | 效果 |
|------|------|---------|------|
| **召回** | 链内(intra-chain) | readCount > 0 且 queue 为空 | 从 castedSpells 重新读取法术，继续当前链 |
| **充能洗牌** | 右键间(inter-click) | 外循环检测到 queue 为空 → break | 下次右键时从物品栏重新读取，`shuffle=true` 时洗牌 |

**关键规则**: 外循环每轮链结束后检查 `hasMoreSpells()`。若队列为空，直接 `break`——`remainingCasts` 不会开启一个队列为空的新链。下次右键时物品栏重新读取法术队列，若 `shuffle=true` 则洗牌，法术跨右键循环由此实现。

### 11.3 召回终止条件

- `readCount <= 0` → 立即返回 null，链已满足
- 所有 `castedSpells` 都已被召回 → 返回 null → 循环终止
- 即将召回的法术已在 `loadedSpells` 中(本次已上膛) → 跳过,继续搜索
- 所有法术都已上膛 → 无法召回,循环终止

### 11.4 示例

```
法杖: 光 火花弹 火花弹 八重施法 火花弹 火花弹 火花弹 暴击
spellsPerCast=1

第1次右键: 光 → 火花弹 → 上膛。队列剩6法术,外循环不break。
          但 remainingCasts=0,循环结束。
第2次右键: 物品栏重新读取 → 队列全满 → 光 → 火花弹 → 上膛
第3次右键:
  光(队列) → 暴击(队列) → 八重施法 → readCount=8
  → 火花弹#1(队列) → readCount=7
  → 火花弹#2(队列) → readCount=6
  → 火花弹#3(队列) → readCount=5
  → (队列空, readCount=5 > 0 → 召回) → 火花弹#1(召回) → readCount=4
  → 火花弹#2(召回) → readCount=3
  → 火花弹#3(召回) → readCount=2
  → 光(召回) → readCount=1
  → 暴击(召回) → readCount=1 (修正不消耗)
  → 火花弹#1(召回,已在loadedSpells) → 跳过
  → 无更多 → readCount仍为1,但无新法术可召回 → 循环终止
  链结束, queue为空 → hasMoreSpells=false → 外循环break
  下次右键: 物品栏重新读取,洗牌(若shuffle=true)
```

### 11.5 召回与施法数的关系

**施法数不触发召回**。外循环在每轮链结束后检查队列是否为空——若空则 `break`，不会给 `remainingCasts` 机会开启空队列的新链。召回仅在同一链内(`readCount > 0` 且 queue 为空)生效。

---

## 12. 始终施放 (Always Cast)

### 12.1 特性

- 蓝耗强制为 0(即使 JSON 中定义非零,也好似为0)
- 每次右键必定装载,不消耗使用次数
- 在 NoitaCraft 中的放置:
  - 始终施放的**修正法术** → 放到法术链最前方(第一个装载)
  - 始终施放的**投射物法术** → 放到法术链最后方(最后一个装载)

### 12.2 跨链保留

`clearModifiersForNewChain()` 只保留标记为 AlwaysCast 的修正。这意味着始终施放的修正会在链间持续存在。

---

## 13. 法力计算

### 13.1 蓝耗累计

```
totalManaCost += spellData.manaCost  (每个被处理的法术)
```

修正法术的蓝耗只在读取时计算一次，**不会**因为修饰了多个投射物而倍增。

### 13.2 蓝量不足处理

```
if !canAfford(spellData.manaCost):
    forceBreak = true
    if loadedSpells.isEmpty():
        manaDepletedBeforeProjectile = true  // 返回"魔力不足"
    break
```

**关键**: 中断发生在读取阶段。如果已经装载了一些投射物(loadedSpells 非空)，则这部分投射物仍会被发射，只是后续法术不会被读取。

### 13.3 载荷法力

载荷内法术的蓝耗累加到主 `totalManaCost`，因为 `readPayloadSpells()` 会调用 `ctx.addManaCost()`。但载荷内法术**不贡献**主链的 castDelay 和 spread。

---

## 14. 延迟与充能

### 14.1 施放延迟 (Cast Delay)

```
totalCastDelay = wand.castDelay + Σ(每个法术的castDelay修正)
```

- 每次右键施放后,法杖进入 `totalCastDelay` 刻的冷却
- 在冷却期间无法再次施法
- 最低0刻

### 14.2 充能时间 (Recharge Time) 

```
totalRechargeTime = max(wand.rechargeTime, 每个法术的rechargeTime修正)
```

- **取最大值**而非累加
- 每次右键施放后,法杖进入 `totalRechargeTime` 刻的充能
- 最低1刻

### 14.3 冷却与充能的关系

```
实际无法施法时间 = max(totalCastDelay, totalRechargeTime)
```

两者同时开始倒计时，取较长的那个作为实际等待时间。

### 14.4 触发载荷的延迟豁免

触发载荷中的法术**不贡献** castDelay 和 rechargeTime 到主法杖。这是因为载荷法术由触发投射物"代为发射"，而非由法杖直接发射。

实现方式：
```java
// readPayloadSpells() 中：
ctx.addManaCost(spellData.manaCost());    // 蓝耗计入
ctx.updateRechargeTime(spellData.rechargeTime());  // 充能计入
// 但 NOT ctx.addCastDelay() 和 ctx.addSpread()
```

---

## 15. 散射与方向

### 15.1 散射累计

```
totalSpread = wand.spread + Σ(每个法术的spread修正)
```

- 散射可正可负(负值缩小散射锥)
- 如果 `totalSpread < 0`，钳制为 0

### 15.2 散射应用

```java
// 发射时:
float spreadRad = (float) Math.toRadians(totalSpread);
float randomYaw = (random - 0.5) * spreadRad;        // 随机偏航
float randomPitch = (random - 0.5) * spreadRad * 0.5; // 随机俯仰(半幅)
direction = direction.yRot(randomYaw).xRot(randomPitch);
```

### 15.3 多重施放方向(Shape)

每个 `LoadedSpell` 保存其 `groupId/shape/shapeSpread/spread`，发射时按 group 分组后调用
`MulticastShapeCalculator.calculateShapeDirections()`；后续链的形状不会覆盖已装载链：

| Shape | 行为 |
|-------|------|
| NONE | 所有投射物同方向 |
| BURST | 稍微散布(轻微随机偏移) |
| SCATTER | 扇形散布 |
| I_SHAPE | 竖直排列(沿Y轴) |
| Y_SHAPE | Y字形分叉 |
| T_SHAPE | T字形排列 |
| W_SHAPE | W形波浪排列 |
| CIRCLE | 环形排列(当前用6方向近似) |
| PENTAGRAM | 五芒星排列(当前用6方向近似) |

---

## 16. 被动法术预处理

### 16.1 处理时机

在主施法循环**之前**进行：

```java
List<PassiveEffect> effects = processPassiveSpells(spells);
applyPassiveEffects(ctx, effects);
```

### 16.2 处理逻辑

```java
for (ItemStack stack : spells) {
    if (stack.getItem() instanceof SpellItem spellItem) {
        SpellData data = spellItem.getSpellData(stack);
        if (data.type() == SpellType.PASSIVE && data.hasUses()) {
            effects.add(createPassiveEffect(data));
        }
    }
}
```

### 16.3 后续行为

- 被动法术的效果在整个施法过程中持续
- 在主施法循环中遇到 PASSIVE 类型时，只执行 `readCount--`
- 被动法术**不消耗**使用次数(在预处理时已检查)

---

## 17. 加载与发射

### 17.1 loadProjectile() vs loadProjectileNoConsume()

```
loadProjectile(stack, data, triggerCount):
    loadedSpells.add(new LoadedSpell(stack, data, copyOf(activeModifiers), triggerCount))
    castedSpells.add(stack)          // 标记可被召回
    consumeModifiers()               // 修正修饰数-1

loadProjectileNoConsume(stack, data, triggerCount):
    loadedSpells.add(new LoadedSpell(stack, data, copyOf(activeModifiers), triggerCount))
    castedSpells.add(stack)
    // 不消耗修正 ← Divide By中间副本使用此方法
```

### 17.2 fireLoadedSpells()

```java
for each loadedSpell:
    方向 = MulticastShapeCalculator.getDirection(i, shape)
    应用 totalSpread 随机偏移
    创建 SpellProjectileEntity
    if 来源是 MaterialSpellItem:
        转移 materialBlockId, tintColor, caster 到投射物
    if hasPayload:
        转移 payloads 到投射物
    应用 modifiers
    生成到世界(level.addFreshEntity)
```

### 17.3 发射后的消耗

```java
// 法杖蓝量扣除
currentMana -= totalManaCost;

// 冷却倒计时
cooldownTicks = totalCastDelay;

// 充能倒计时
rechargeTicks = totalRechargeTime;
```

---

## 18. 投射物实体层

### 18.1 SpellProjectileEntity 同步数据

```java
DATA_SPELL_ID         String   // 法术ID
DATA_DAMAGE           int      // 伤害值
DATA_LIFETIME         int      // 存活时间
DATA_HOMING           boolean  // 制导
DATA_HOMING_STRENGTH  float    // 制导强度
DATA_LIGHT            boolean  // 发光
DATA_EXPLOSION_RADIUS float    // 爆炸半径
DATA_MATERIAL_BLOCK_ID String  // 材料法术方块ID(空=非材料)
DATA_TINT_COLOR       int      // 着色(ARGB)
```

### 18.2 生命周期

```
tick():
    ticksAlive++
    if timerDelay > 0: timerDelay--; if ==0 → fire TIMER payloads
    if ticksAlive > maxLifetime: fireDeathPayloads(); discard()
    制导追踪(如果启用)
    粒子效果

onHitEntity(EntityHitResult):
    伤害处理(对非拥有者)
    if !hasHit && has HIT payload: fire HIT payloads; hasHit=true
    爆炸(如有)
    fireDeathPayloads()
    discard()

onHitBlock(BlockHitResult):
    if materialBlockId 非空: placeMaterialBlock() → fireDeathPayloads(); discard()
    if !hasHit && has HIT payload: fire HIT payloads; hasHit=true
    爆炸(如有)
    fireDeathPayloads()
    discard()
```

### 18.3 材料方块放置 (placeMaterialBlock)

```
1. 解析 blockId → BlockState
2. 计算目标位置 = result.blockPos + direction(方块面朝向)
3. 检查现有方块:
   if canReplaceExisting(spellBlock, existingBlock):
       非空气→destroyBlock(dropItems=true, 基岩除外)
       setBlock(targetPos, spellBlock); placed=true
   else:
       搜索相邻6个位置(AIR)
       找到→setBlock(neighbor, spellBlock); placed=true
4. if placed: consumeMaterialUse(blockId) → 在法杖物品栏中查找并消耗使用次数
```

### 18.4 hasHit 标志

`hasHit` 确保 HIT 触发载荷只在首次命中时发射(支持未来多命中投射物)。

DEATH 载荷在每次 `discard()` 前都会发射(不受 `hasHit` 限制)。

---

## 19. 法术数据模型

### 19.1 从 JSON 到 SpellData 到 ItemStack

```
noitacraft_spells.json
  → SpellDefinition.fromJson(JsonObject)
    → SpellDefinition.createSpellData()
      → SpellData (record)
        → SpellItem (on ItemStack via DataComponent)
          → SpellCasterEngine 读取
```

### 19.2 SpellDefinition 中的 material 字段

```java
String blockId;      // "minecraft:dirt" / "" (非材料)
boolean isFluid;     // 流体法术(使用次数按桶/瓶计算)
int tintColor;       // ARGB 着色
```

这些字段参与 `createSpellData()` 但 SpellData record 当前不直接存储它们——material 数据通过独立的 `MaterialSpellData` DataComponent (`MATERIAL_SPELL_DATA`) 存储在 ItemStack 上。

### 19.3 SpellData merge 逻辑(SpellItem.getSpellData)

```java
persisted ← stack.get(MOD_SPELL_COMPONENTS.SPELL_DATA)
fresh ← spellDataSupplier.get()

if persisted != null:
    if persisted.uses != fresh.uses || persisted.maxUses > fresh.maxUses:
        merged = fresh.withUses(persisted.uses).withMaxUses(max(persisted.maxUses, fresh.maxUses))
        stack.set(merged)
        return merged

stack.set(fresh)
return fresh
```

**目的**: 代码变更(JSON 修改)能传播到已有物品，同时保留运行时状态(uses)。

---

## 20. 十四示例详解

> 以下示例均基于 `施法数(spellsPerCast) = 1`，使用简写。

### 示例1: 修正+多重施法

```
法术队列: 光 四重施法 火花弹 火花弹 火花弹 暴击 火花弹

过程(同一链内):
  光(MODIFIER) → activeModifiers = [光×1], readCount=1
  四重施法 → readCount=1+3=4, extendModifiers(3) → [光×4]
  火花弹#1 → 消耗光1次, readCount=3, [光×3]
  火花弹#2 → 消耗光1次, readCount=2, [光×2]
  火花弹#3 → 消耗光1次, readCount=1, [光×1]
  暴击 → activeModifiers=[暴击×1], readCount=1
  火花弹#4 → 消耗暴击, loaded with 光+暴击, readCount=0
  remainingCasts=0 → 循环结束

结果: 4个火花弹——前3个带光修正,第4个带光+暴击修正
     全部在同一链内,修正共享范围完整
```

### 示例2: 修正+多重施法+召回

```
法术队列: 光 火花弹 火花弹 四重施法 火花弹 火花弹 火花弹 暴击
spellsPerCast=1

第1次右键:
  光(修正) → 火花弹#1(投射物) → 上膛
  发射: 光修正的火花弹 → 进入冷却

第2次右键 (冷却结束后,未充能):
  光(修正) → 火花弹#2(投射物) → 上膛
  发射: 光修正的火花弹 → 进入冷却

第3次右键 (冷却结束后):
  光(修正) → 火花弹#3 → 火花弹#4 → 四重施法(读法数+3)
  → 火花弹#5 → 暴击(修正)
  → 队列空,读法数>0 → 召回: 光 → 火花弹#1 → 火花弹#2(已上膛,跳过)
  发射: 三个普通火花弹,一个带有暴击与光修正的火花弹
  队列耗尽 → 充能(下次右键若乱序则洗牌)

结果: 第1次1个,第2次1个,第3次4个(3普通+1光+暴)
```

### 示例3: 八重施法+防重入召回

与示例2的区别: 四重→八重(多读7个法术)。

```
法术队列: 光 火花弹 火花弹 八重施法 火花弹 火花弹 火花弹 暴击
spellsPerCast=1

第1~2次右键: 与示例2相同(光→火花弹)

第3次右键:
  光(修正) → 火花弹#3 → 火花弹#4 → 八重施法(读法数+7)
  → 火花弹#5 → 暴击(修正)
  → 队列空,读法数>0 → 召回: 光 → 火花弹#1 → 火花弹#2
  → 继续召回: 八重施法(已召回,跳过) → 火花弹#3(已上膛,跳过) → ...
  发射: 四个普通火花弹,一个带有暴击与光修正的火花弹
  充能

结果: 第1~2次各1个,第3次5个(4普通+1暴击+光修正)

关键: 八重施法比四重多扩展4个读法数,召回2个火花弹后仍有余量,
      但下一个召回的火花弹已在本次上膛列表中 → isInCurrentChain守卫拦截,
      防止无限循环。
```

### 示例4: 触发火花弹 + 普通火花弹

```
法术队列: 触发火花弹 火花弹

过程:
  触发火花弹(PROJECTILE, isTriggered=true, triggerCount=1)
    → addLayers = 0 + 1(builtin) = 1
    → 创建独立 HIT SpellBlockState
    → readPayloadSpells(1):
        → 火花弹(队列) → payload=[火花弹]
    → 主链 block 从未被载荷修改，无需恢复
    → loadProjectileWithPayload(触发火花弹, payloads[HIT]=[火花弹])
  markAsCasted, consumeUse

结果: 发射1个触发火花弹。命中后发射1个火花弹(在命中点,沿父方向)。
冷却 = 法杖冷却 + 触发火花弹冷却(载荷火花弹不贡献延迟)
充能 = max(法杖充能, 触发火花弹充能)(载荷火花弹不贡献充能)
```

### 示例5: 双重施法 + 触发火花弹 + 火花弹

```
法术队列: 双重施法 触发火花弹 火花弹
spellsPerCast=1

过程:
  双重施法 → readCount=2
  触发火花弹(PROJECTILE, isTriggered) → readCount=1, addLayers=1
    readPayloadSpells(1): 火花弹(队列) → payload=[火花弹]
  队空, readCount=1>0 → 召回(双重施法→readCount扩展,但无更多可加载法术)
  remainingCasts=0 → 循环结束

结果: 1个触发火花弹,命中后发射1个火花弹
```

### 示例6: 双重施法 + 触发火花弹 + 火花弹 + 火花弹

```
法术队列: 双重施法 触发火花弹 火花弹 火花弹

过程:
  双重施法(首位) → remainingCasts=2
  触发火花弹 → chain#1, 读载荷(剩余1个火花弹)
    → readPayloadSpells(1): 火花弹#1 → payload
    主队列剩余: 火花弹#2
  remainingCasts=1
  火花弹#2(队列) → chain#2
  loaded: [带paylaod的触发火花弹, 火花弹#2]

结果: 发射1个触发火花弹(载荷1个火花弹) + 1个普通火花弹
冷却 = 法杖冷却 + 触发火花弹冷却 + 普通火花弹冷却
```

### 示例7: 触发火花弹 + 双重施法 + 火花弹 + 火花弹

```
法术队列: 触发火花弹 双重施法 火花弹 火花弹

过程:
  触发火花弹 → chain#1, addLayers=1, 读载荷
    → readPayloadSpells(1):
        双重施法(载荷内) → payload中的remaining += 2-1 = 2
        火花弹#1 → remaining=1
        火花弹#2 → remaining=0
        payload = [火花弹#1, 火花弹#2]
  remainingCasts=0, 队列空, 循环结束

结果: 发射1个触发火花弹。命中后发射2个火花弹。
冷却 = 法杖冷却 + 触发火花弹冷却
```

### 示例8: 修正+触发+多重施法

```
法术队列: 火花弹 触发火花弹 四重施法 火花弹 火花弹

第1次右键:
  火花弹#1 → chain#1
  冷却

第2次右键:
  火花弹(召回) → chain#1, remainingCasts=0
  (spellQueue: [触发火花弹, 四重施法, 火花弹, 火花弹])
  触发火花弹 → chain#2, addLayers=1, 读载荷
    → readPayloadSpells(1):
        四重施法(载荷内) → remaining += 3 = 4
        火花弹#1(队列) → remaining=3
        火花弹#2(队列) → remaining=2
        (队列空,召回) → 火花弹#1(召回) → remaining=1
        (召回,但触发火花弹在loadedSpells中) → 跳过
        四重施法(召回且在loadedSpells中) → 跳过
        火花弹#2(召回且在loadedSpells中) → 跳过
        无更多 → 终止

结果: 触发火花弹命中后释放3个火花弹(2个队列+1个召回)。
```

### 示例9: 火花弹 + 触发火花弹(触发召回)

```
法术队列: 火花弹 触发火花弹

第1次右键:
  火花弹 → chain#1

第2次右键:
  火花弹(召回) → chain#1, remainingCasts=0
  触发火花弹(PROJECTILE, isTriggered=true, triggerCount=1) → chain#2
    addLayers=1, 读载荷
    → readPayloadSpells(1):
        队列空, 召回: 火花弹(可召回) → payload=[火花弹]

结果: 触发数也能触发召回(作为载荷层)。
```

### 示例10: 火 二 触火 二

```
法术队列: 火花弹 二重施法 触发火花弹 二重施法

第1次右键:
  火花弹 → chain#1
  loaded: [火花弹#1]

第2次右键:
  火花弹(召回) → chain#1, remainingCasts=0
  二重施法(中位) → readCount=2
  触发火花弹 → read内置触发+读载荷
    → readPayloadSpells(1):
        二重施法(载荷内) → remaining=2
        (队列空,召回) → 火花弹(可召回) → payload=[火花弹]
  loaded: [火花弹(链1), 触发火花弹+payload(链2)]

结果: 1个普通 + 1个触发(载荷1个火花弹)
```

### 示例11: 火 暴 (召回修正)

```
法术队列: 火花弹 暴击
spellsPerCast=1

第1次右键:
  火花弹 → 上膛,发射
  进入冷却

第2次右键 (冷却结束后):
  暴击(修正) → 队空,读法数>0 → 召回: 火花弹 → 上膛
  发射: 暴击修正的火花弹
  进入冷却, 充能(队列耗尽)

第3次右键: 同第1次(充能后重新开始)

结果: 暴击在下次右键通过召回修饰火花弹。充能后重置,循环往复。
```

### 示例12: 修正+触发边界

```
法术队列: 火花弹 暴击 触发火花弹 火花弹

第1次: 火花弹

第2次:
  火花弹(召回)
  暴击 → activeModifiers=[暴击], readCount不变
  触发火花弹 → 消耗暴击修饰, addLayers=1, readPayload:
    火花弹(队列) → payload=[火花弹]
  loaded=[火花弹(召回), 暴击→触发火花弹(载荷=火花弹)]

结果:
- 暴击只修饰触发火花弹自身,不修饰其载荷(正确的触发边界)
```

变体 `火 触火 暴 火`:

```
第1次: 火花弹

第2次:
  火花弹(召回)
  触发火花弹 → addLayers=1, snapshot→读载荷, restore
    载荷读取: 暴击(队列) → 载荷内修正, 火花弹(队列) → 载荷投射物
    payload=[暴击→火花弹]
  loaded=[火花弹(召回), 触发火花弹(载荷暴击+火花弹)]

结果:
- 暴击只修饰载荷火花弹(在载荷修正栈中)
- 主链触发火花弹无修正
```

### 示例13: 施法数严格控制链数 + 充能洗牌

```
法杖: spellsPerCast=2
法术队列: 火花弹 火花弹 火花弹

第1次右键:
  火花弹#1 → chain#1, remainingCasts=1
  hasMoreSpells=true → 继续
  火花弹#2 → chain#2, remainingCasts=0
  循环终止 (remainingCasts=0)
  loaded=[火花弹#1, 火花弹#2], 队列剩[火花弹#3]

第2次右键:
  物品栏重新读取 → 队列=[火花弹#3]
  火花弹#3 → chain#1, readCount=0, remainingCasts=1
  hasMoreSpells=false → break! (不进入chain#2)
  loaded=[火花弹#3]
  队列空 → 下次右键物品栏重新读取, shuffle时洗牌

第3次右键:
  物品栏重新读取 → 队列=[火花弹#1, 火花弹#2, 火花弹#3](可能乱序)
  行为与第1次右键完全相同:
  火花弹#x → chain#1, remainingCasts=1
  火花弹#y → chain#2, remainingCasts=0
  loaded=[火花弹#x, 火花弹#y]

结果: remainingCasts严格控制每次右键的链数;
      队列空时外循环break,不开启空链;
      法术跨右键循环通过物品栏重新读取(+洗牌)实现;
      召回仅在同一链内(readCount>0且queue空)生效。
```

### 示例14: 暴 火 火 (修正作用范围)

```
法术队列: 暴击 火花弹 火花弹

过程:
  暴击 → activeModifiers=[暴击×1]
  火花弹#1 → 消耗暴击, activeModifiers=[]
  火花弹#2 → 无修正
  loaded=[暴击→火花弹#1, 火花弹#2]

结果: 暴击只修饰第1个火花弹(不修饰第2个)

Noita差异: Noita中暴击会修饰所有火花弹(全局作用)
这是NoitaCraft的刻意的设计选择
```

---

## 21. 边缘情况与错误处理

### 21.1 空法杖

```
WandSpellInventory 为空或 null → CastResult.fail("No spells in wand!")
```

### 21.2 全部法术耗尽

```
all spells hasUses()=false → loadedSpells 为空
  → if manaDepletedBeforeProjectile: CastResult.invalid()
  → else: CastResult.fail("No projectile spells to cast!")
```

### 21.3 蓝量不足以装载任何投射物

```
首个投射物前蓝量不足 → forceBreak + manaDepletedBeforeProjectile=true
  → CastResult.invalid(manaCost)
```

### 21.4 蓝量不足以装载后续投射物

```
已有 loadedSpells 非空 → 蓝量不足 → forceBreak
  → 已装载的投射物正常发射
  → CastResult.partial(manaCost, delay, recharge)
```

### 21.5 散射钳制

```
totalSpread < 0 → totalSpread = 0
```

### 21.6 延迟钳制

```
totalCastDelay < 0 → totalCastDelay = 0
totalRechargeTime < 1 → totalRechargeTime = 1  (最低1刻)
```

### 21.7 无限使用 vs 有限使用

```
isUnlimited=true  → 永不消耗使用次数(hasUses() 始终为 true)
isUnlimited=false → uses 归零后 hasUses() 返回 false,法术被跳过
```

### 21.8 空法术槽

```
getSpellsInOrder() 中: stack.isEmpty() → 不加入 spells 列表(跳过空槽)
```

### 21.9 非 SpellItem 的 ItemStack

```
spellStack.getItem() instanceof SpellItem == false
  → readCount--, continue
```

### 21.10 乱序 + 充能

```
每次充能后重新 shuffle(如果 wand.shuffle=true)
→ 施法时精灵队列已是乱序后的结果
```

### 21.11 Divide By factor=1 (无Divide By法术)

```
consumeDivideFactor() 返回 1 → 装载1份投射物(正常流程)
```

### 21.12 触发载荷层=0

```
totalLayers == 0 → 不执行 readPayloadSpells
  → 装载无载荷的投射物
```

---

## 22. 未来扩展点

### 22.1 Lambda/希腊字母法术

```
ALPHA: 施放法杖中第一个法术 (类似 recall + 固定索引)
GAMMA: 施放法杖中最后一个法术
TAU: 施放法杖中倒数第二个法术
OMEGA: 施放法杖中所有法术 (类似穷举但跨链)
MU: 施放法杖中所有 MODIFIER 类法术
PHI/SIGMA: 在前一个投射物位置施放
ZETA: 随机施放法杖中一个法术
```

需要在 `processOtherSpell()` 中添加 `spellQueue` 的直接索引访问。

这些带有索引的法术在读取时进行索引，不在装填完法杖后进行。
例如：
一分为十 ZETA
效果是十个不尽相同的法术
而非预先随即好的某个法术施放十次

### 22.2 条件法术(IF/ELSE)

```
IF_ENEMY / IF_PROJECTILE / IF_HP / IF_HALF / IF_END / IF_ELSE
```

需要在 CastContext 中添加条件块栈和跳过模式。
需要添加投射物附近实体索引功能
#### 判断法术
IF_ENEMY 如果附近敌人少于15个，则跳过下一个法术
IF_PROJECTILE
IF_HP
IF_HALF
#### 结束标签
IF_END “判断法术”仅能作用其下一个法术，如果“判断法术”和“否则标签”后有IF_END则会作用于两者之间所有法术
#### 否则标签
IF_ELSE 带有IF_END的效果基础上，如果其前面的“判断法术”为真则跳过后面的一个法术

### 22.3 随机法术

```
RANDOM_SPELL / DRAW_RANDOM / GENERATE_RANDOM_DECK
```

需要法术注册表查询和随机抽取机制。

### 22.4 路径修饰器

```
SINEWAVE / CHAOTIC_ARC / PINGPONG_PATH / ORBIT / SPIRALING
```

需要在 SpellProjectileEntity.tick() 中重写运动逻辑。

### 22.5 射线法术

```
LASER / LIGHTNING / BALL_LIGHTNING / LASER_EMITTER
```

需要全新的实体类型(非 AbstractHurtingProjectile)，可能需要 RayTrace 即时命中。

### 22.6 静态投射物完整支持

```
CIRCLE_FIRE / SEA_LAVA / WALL_HORIZONTAL / ENERGY_SHIELD
```

- 速度=0生成
- 圆形/扇形区域效果
- 持续存在的场地实体

### 22.7 颜色/轨迹修饰器

```
COLOUR_RED / RAINBOW_TRAIL / WATER_TRAIL / FIRE_TRAIL
```

- 修改投射物纹理着色
- spawn 尾迹粒子

### 22.8 弹跳系统

```
BOUNCE / BOUNCE_EXPLOSION / BOUNCE_LASER
```

- 修改 `getInertia()` 反射逻辑
- onBounce 回调

### 22.9 命中效果修饰器

```
EXPLOSION / FIRE_BLAST / CHARM_FIELD / POLYMORPH_FIELD
```

- 扩展现有的 explosionRadius 处理
- 添加 AOE 效果区域

### 22.10 完全实现制导系统

当前只有 `HOMING_SHORT` 的基本实现。需要添加：
- 加速追踪 (加速度递增)
- 光标追踪 (射线检测光标目标)
- 反制导 (远离目标)

---

## 附录A: 数据流全景图

```
JSON (noitacraft_spells.json)
  │
  ├── SpellDefinition.fromJson()
  │     └── SpellDefinition (包含所有字段)
  │
  ├── SpellDefinition.createSpellData()
  │     └── SpellData (record, 16字段内)
  │
  ├── ModSpells.registerSpell()
  │     └── SpellItem(Supplier<SpellData>)
  │           或 MaterialSpellItem(Supplier<SpellData>, blockId, ...)
  │
  ├── ItemStack.set(DataComponentType<SpellData>, SpellData)
  │     └── 持久化到 NBT
  │
  └── [玩家装备法杖]
        │
        └── WandItem.use() / 右键
              │
              ├── 取得 WandSpellInventory
              │     └── List<ItemStack> (每个槽位的法术)
              │
              ├── 取得 WandData
              │     └── shuffle, spellsPerCast, castDelay, etc.
              │
              └── SpellCasterEngine.cast()
                    │
                    ├── [PASSIVE 预处理]
                    │
                    ├── [构造 CastContext]
                    │     ├── spellQueue (排序后)
                    │     └── spellQueue, castedSpells, loadedSpells, aggregate costs
                    │
                    ├── [主施法循环]
                    │     ├── processSpellBlock()
                    │     │     └── processResolvedSpell()（主链/载荷/复制共用）
                    │     │           ├── PROJECTILE → processProjectileSpell()
                    │     │           ├── MODIFIER → processModifierSpell()
                    │     │           ├── MULTICAST → processMulticastSpell()
                    │     │           ├── TRIGGER_* → processTriggerSpell()
                    │     │           ├── DIVIDE_BY → processDivideBySpell()
                    │     │           └── MATERIAL → processMaterialSpell()
                    │     │
                    │     └── [载荷读取] readPayloadSpells()
                    │
                    ├── [结果判定]
                    │
                    └── [发射]
                          └── fireLoadedSpells()
                                └── fireProjectile()
                                      └── SpellProjectileEntity(level, player, dir, data, hand)
                                            │
                                            ├── setPayloads(payloads)
                                            ├── setMaterialBlockId(blockId)
                                            ├── setCaster(player, hand)
                                            │
                                            └── [飞行中]
                                                  ├── tick() → TIMER 触发
                                                  ├── onHitEntity() → HIT/DEATH 触发
                                                  └── onHitBlock() → material放置 / HIT/DEATH 触发
```

---

## 附录B: 关键约束清单

1. ✅ 修正法术不消耗 readCount，只推入 activeModifiers 栈
2. ✅ 修正仅作用于当前链的后续投射物，不跨链、不跨触发块
3. ✅ 触发载荷不贡献主链 castDelay 和 spread(蓝耗贡献)
4. ✅ 触发载荷使用父投射物坐标系发射
5. ✅ Divide By 乘法叠加，所有副本共享修正栈(最后一份消耗修正)
6. ✅ 多重施法统一语义：永远扩展当前链读法数(N-1)，BURST_X=穷举
7. ✅ 召回不召回已 loaded 法术，防无限循环
8. ✅ 新链清空非 always-cast 修正
9. ✅ 材料法术不预消耗使用次数(投射物成功放置后消耗)
10. ✅ castDelay 累加，rechargeTime 取最大
11. ✅ spread 累加，钳制>=0
12. ✅ 主循环由 remainingCasts 严格控制；每链后检查 hasMoreSpells，队列空则 break；法术跨右键循环通过物品栏重新读取(+洗牌)实现
13. ✅ HIT 载荷仅首次命中时发射(hasHit 门控)
14. ✅ DEATH 载荷在每次 discard() 前发射
15. ✅ PASSIVE 在预处理阶段应用，施法时等同空法术

---

> **此后所有施法逻辑的增量开发应以此文档为权威参考。若实际代码行为与本文档冲突，应更新本文档以反映最新实现。**
