# 触发系统 (Trigger System) 设计文档

## 概述

触发系统是 NoitaCraft 施法引擎的核心子系统，负责处理 ADD_TRIGGER（追加触发）、TIMER（定时触发）、DEATH_TRIGGER（死亡触发）三种触发法术，以及它们与 MULTICAST（多重施法）的交互。

与 Noita 的关键区别：**NC中修正/触发仅作用于紧随其后的一个法术**（Noita作用于整组）。

---

## 1. 已确认规则

| # | 规则 |
|---|------|
| 1 | 修正/触发仅作用于紧随其后的**一个**法术 |
| 2 | `T`个触发法术 + `M`重施法 → 后续`M`个投射物各获`T`层触发 |
| 3 | 触发法术形成独立"法术块"，载荷以**递归迷你引擎**读取（含修正栈快照/恢复） |
| 4 | 首位MULTICAST → `remainingCasts=N`；中位MULTICAST → "装载N个投射物" |
| 5 | 触发数不足时尝试召回，召回仍为空则浪费剩余层数 |
| 6 | 载荷中修正/触发打包进投射物，不影响主链 |
| 7 | 载荷法术也进入castedSpells，与父投射物一同视为"已上膛" |
| 8 | 多触发类型独立读载荷（方案B），按法杖中触发法术的先后顺序分配 |
| 9 | 使用次数在装载时消耗 |

---

## 2. 数据结构变更

### 2.1 CastContext 新增字段

```java
// === 触发累加器（pending accumulators） ===
int pendingHitTrigger = 0;    // 追加触发层数
int pendingTimerTrigger = 0;  // 定时触发层数
int pendingDeathTrigger = 0;  // 死亡触发层数

// === 修正栈快照（用于载荷边界的恢复） ===
List<SpellModifierData> savedModifiers = null;
```

### 2.2 LoadedSpell 新增字段

```java
public static class LoadedSpell {
    // ... 现有字段 ...

    // 触发层数（装载时从 pending accumulator 获取并清零）
    public final int addTriggerLayers;     // 命中时触发层数
    public final int timerTriggerLayers;   // 定时触发层数
    public final int deathTriggerLayers;   // 死亡触发层数

    // 载荷法术（在装载父投射物时递归读取，不参与主链发射）
    // key: "add"/"timer"/"death", value: 该触发类型读到的载荷法术列表
    public final Map<String, List<LoadedSpell>> payloads;
}
```

### 2.3 SpellType 建议新增

```java
public enum SpellType {
    PROJECTILE,
    STATIC_PROJECTILE,
    MODIFIER,
    MULTICAST,
    TRIGGER_HIT,     // 追加触发 — 为下一投射物添加 onHit 触发
    TRIGGER_TIMER,   // 定时触发 — 为下一投射物添加 onTimer 触发
    TRIGGER_DEATH,   // 死亡触发 — 为下一投射物添加 onDeath 触发
    MATERIAL,
    OTHER,
    UTILITY,
    PASSIVE
}
```

> 如果不想修改 SpellType 枚举，也可以用 `SpellType.OTHER` + `SpellData` 中的 `triggerCount`/`isTriggered` 标识来区分。但独立的枚举值让路由更清晰。

### 2.4 触发类型枚举 (TriggerType)

```java
public enum TriggerType {
    ADD,    // 投射物命中时触发载荷
    TIMER,  // 投射物存在 N tick 后触发载荷
    DEATH   // 投射物被销毁时触发载荷
}
```

---

## 3. 核心算法

### 3.1 主处理循环 — processSpellBlock()

```java
private static void processSpellBlock(ServerLevel level, Player player, CastContext ctx) {
    while (ctx.getReadCount() > 0 && !ctx.isForceBreak()) {
        ItemStack spellStack = ctx.getNextSpell();
        if (spellStack == null || spellStack.isEmpty()) break;

        if (!(spellStack.getItem() instanceof SpellItem spellItem)) {
            ctx.decrementReadCount();
            continue;
        }

        SpellData spellData = spellItem.getSpellData(spellStack);
        if (!spellData.hasUses()) {
            ctx.decrementReadCount();
            continue;
        }
        if (!ctx.canAfford(spellData.manaCost())) {
            ctx.setForceBreak();
            if (ctx.getLoadedSpells().isEmpty()) {
                ctx.setManaDepletedBeforeProjectile();
            }
            break;
        }

        processSpellByType(ctx, spellStack, spellData, spellItem);
    }
}
```

### 3.2 类型路由 — processSpellByType()

```java
private static void processSpellByType(CastContext ctx, ItemStack stack,
                                       SpellData data, SpellItem item) {
    switch (data.type()) {
        case PROJECTILE, STATIC_PROJECTILE -> processProjectileSpell(ctx, stack, data, item);
        case MULTICAST -> processMulticastSpell(ctx, stack, data);
        case MODIFIER -> processModifierSpell(ctx, stack, data);
        case TRIGGER_HIT -> processTriggerSpell(ctx, stack, data, TriggerType.HIT);
        case TRIGGER_TIMER -> processTriggerSpell(ctx, stack, data, TriggerType.TIMER);
        case TRIGGER_DEATH -> processTriggerSpell(ctx, stack, data, TriggerType.DEATH);
        case MATERIAL -> processMaterialSpell(ctx, stack, data, item);
        case PASSIVE -> ctx.decrementReadCount();
        case UTILITY, OTHER -> processOtherSpell(ctx, stack, data);
    }
}
```

### 3.3 触发法术处理 — processTriggerSpell()

```java
/**
 * 触发法术自身不产生投射物，它像一个"标记"——
 * 将 pendingTrigger 累加，下一个被装载的投射物继承全部层数。
 */
private static void processTriggerSpell(CastContext ctx, ItemStack stack,
                                        SpellData data, TriggerType triggerType) {
    // 触发法术不消耗 readCount — 它需要继续读下一个法术
    // 但它在装载下一个投射物时被"消耗"（pending accumulator 归零）

    ctx.addManaCost(data.manaCost());
    ctx.addCastDelay(data.castDelay());
    ctx.updateRechargeTime(data.rechargeTime());
    ctx.addSpread(data.spread());

    // 累加到对应的 pending accumulator
    switch (triggerType) {
        case ADD    -> ctx.pendingHitTrigger++;
        case TIMER  -> ctx.pendingTimerTrigger++;
        case DEATH  -> ctx.pendingDeathTrigger++;
    }

    // 检查并发数上限（Noita原作为5层，我们沿用）
    int total = ctx.pendingHitTrigger + ctx.pendingTimerTrigger + ctx.pendingDeathTrigger;
    if (total > 5) {
        // 超出部分浪费（可在日志中 warning）
    }

    ctx.markAsCasted(stack);
    // 不调用 ctx.decrementReadCount() — 触发法术不占读法配额
}
```

### 3.4 投射物装载（带触发） — processProjectileSpell()

这是整个系统最关键的改动。装载投射物时：
1. 将所有 pending trigger 转移给该投射物
2. 对每种触发类型，递归读取载荷法术
3. 载荷读取结束后恢复主链状态

```java
private static void processProjectileSpell(CastContext ctx, ItemStack stack,
                                           SpellData data, SpellItem item) {
    ctx.decrementReadCount();

    ctx.addManaCost(data.manaCost());
    ctx.addCastDelay(data.castDelay());
    ctx.updateRechargeTime(data.rechargeTime());
    ctx.addSpread(data.spread());

    // === 1. 收集待转移的触发层数 ===
    int addLayers    = ctx.pendingHitTrigger;
    int timerLayers  = ctx.pendingTimerTrigger;
    int deathLayers  = ctx.pendingDeathTrigger;
    int totalLayers  = addLayers + timerLayers + deathLayers;

    // === 2. 清零 pending accumulator ===
    ctx.pendingHitTrigger   = 0;
    ctx.pendingTimerTrigger = 0;
    ctx.pendingDeathTrigger = 0;

    // === 3. 如果沒有任何触发，走简单路径 ===
    if (totalLayers == 0) {
        ctx.loadProjectile(stack, data, 0);
        ctx.markAsCasted(stack);
        item.setSpellData(stack, data.consumeUse());
        return;
    }

    // === 4. 有触发：保存主链状态，为每种触发类型读载荷 ===
    // 快照当前修正栈（载荷中可能会修改它，读完后恢复）
    List<SpellModifierData> mainChainModifiers = ctx.getActiveModifiers();

    Map<TriggerType, List<CastContext.LoadedSpell>> payloads = new HashMap<>();

    // 按触发类型在法杖中出现的顺序读载荷
    // （先 ADD → 再 TIMER → 再 DEATH，这是触发法术被处理时的自然顺序）
    if (addLayers > 0) {
        payloads.put(TriggerType.HIT,
            readPayloadSpells(ctx, addLayers, TriggerType.HIT));
    }
    if (timerLayers > 0) {
        payloads.put(TriggerType.TIMER,
            readPayloadSpells(ctx, timerLayers, TriggerType.TIMER));
    }
    if (deathLayers > 0) {
        payloads.put(TriggerType.DEATH,
            readPayloadSpells(ctx, deathLayers, TriggerType.DEATH));
    }

    // === 5. 恢复主链修正栈 ===
    ctx.restoreModifiers(mainChainModifiers);

    // === 6. 装载投射物（带载荷）===
    ctx.loadProjectileWithPayload(stack, data, payloads);

    // 注意：载荷法术也在 readPayloadSpells 中标记为 casted
    // 它们和父投射物一同进入 castedSpells，可被召回
    ctx.markAsCasted(stack);
    item.setSpellData(stack, data.consumeUse());
}
```

### 3.5 载荷读取引擎 — readPayloadSpells()

递归迷你引擎，读满 `layerCount` 个投射物作为载荷。读到的修正打包进载荷，不泄露到主链。

```java
/**
 * 为一种触发类型读取 layerCount 个法术（或法术块）作为载荷。
 *
 * 读取规则：
 * - 修饰法术（MODIFIER）：打包进当前载荷，继续读
 * - 投射物法术：消耗1层，打包
 * - 多重施法（MULTICAST）：扩展剩余层数 (readCount += N-1)
 * - 触发法术（TRIGGER_*）：累加到"子 pending"，当前投射物的触发层数+1
 * - 若队列+召回均空 → 剩余层数浪费
 *
 * 返回的 LoadedSpell 列表即为"载荷法术"，存入父投射物的 payloads map。
 */
private static List<CastContext.LoadedSpell> readPayloadSpells(
        CastContext ctx, int layerCount, TriggerType triggerType) {

    List<CastContext.LoadedSpell> payload = new ArrayList<>();
    int remaining = layerCount;  // 还需读取的投射物数

    while (remaining > 0 && !ctx.isForceBreak()) {
        ItemStack spellStack = ctx.getNextSpell();
        if (spellStack == null || spellStack.isEmpty()) break;

        if (!(spellStack.getItem() instanceof SpellItem spellItem)) {
            remaining--;
            continue;
        }

        SpellData spellData = spellItem.getSpellData(spellStack);
        if (!spellData.hasUses()) {
            remaining--;
            continue;
        }
        if (!ctx.canAfford(spellData.manaCost())) {
            ctx.setForceBreak();
            break;
        }

        switch (spellData.type()) {
            case PROJECTILE, STATIC_PROJECTILE -> {
                remaining--;  // 消耗1个载荷配额
                ctx.addManaCost(spellData.manaCost());
                ctx.updateRechargeTime(spellData.rechargeTime());
                // 注意：载荷的 castDelay / spread 不累加（触发法术块特征）

                // 递归：载荷投射物自身也可能有触发
                int subAdd   = ctx.pendingHitTrigger;
                int subTimer = ctx.pendingTimerTrigger;
                int subDeath = ctx.pendingDeathTrigger;
                ctx.pendingHitTrigger   = 0;
                ctx.pendingTimerTrigger = 0;
                ctx.pendingDeathTrigger = 0;

                Map<TriggerType, List<CastContext.LoadedSpell>> subPayloads =
                    readSubPayloads(ctx, subAdd, subTimer, subDeath);

                CastContext.LoadedSpell loaded = new CastContext.LoadedSpell(
                    spellStack, spellData,
                    ctx.getActiveModifiers(),  // 载荷继承当前修正
                    subPayloads
                );
                payload.add(loaded);

                // 载荷法术进入 castedSpells（规则7）
                ctx.markAsCasted(spellStack);
                item.setSpellData(spellStack, spellData.consumeUse());
            }

            case MULTICAST -> {
                // 载荷中的多重施法：扩展剩余配额
                remaining += spellData.spellCount() - 1;
                ctx.addManaCost(spellData.manaCost());
                ctx.markAsCasted(spellStack);
            }

            case MODIFIER -> {
                // 修正打包进载荷，不影响后续主链（规则6）
                ctx.addManaCost(spellData.manaCost());
                ctx.addModifier(createModifierData(spellData));
                ctx.markAsCasted(spellStack);
                // 不消耗 remaining
            }

            case TRIGGER_HIT -> {
                ctx.pendingHitTrigger++;
                ctx.addManaCost(spellData.manaCost());
                ctx.markAsCasted(spellStack);
                // 不消耗 remaining
            }
            case TRIGGER_TIMER -> {
                ctx.pendingTimerTrigger++;
                ctx.addManaCost(spellData.manaCost());
                ctx.markAsCasted(spellStack);
            }
            case TRIGGER_DEATH -> {
                ctx.pendingDeathTrigger++;
                ctx.addManaCost(spellData.manaCost());
                ctx.markAsCasted(spellStack);
            }

            default -> {
                remaining--;
                ctx.addManaCost(spellData.manaCost());
                ctx.markAsCasted(spellStack);
            }
        }
    }

    return payload;
}
```

### 3.6 多重施法处理（区分首位/中位） — processMulticastSpell()

```java
/**
 * 多重施法有两种语义，取决于在法杖中的位置：
 *
 * 首位（即 remainingCasts 刚被重置为 spellsPerCast，且 loadedSpells 为空）
 *   → "本次右击共施放 N 个法术链"
 *   → remainingCasts = N
 *
 * 中位（readCount 消耗中遇到 MULTICAST）
 *   → "在当前链中装载 N 个投射物"
 *   → readCount += N-1 （不修改 remainingCasts）
 */
private static void processMulticastSpell(CastContext ctx, ItemStack stack, SpellData data) {
    int count = data.spellCount();

    // 判断是否为首位多重施法
    boolean isFirstInCast = ctx.getRemainingCasts() == ctx.getWandSpellsPerCast()
                         && ctx.getLoadedSpells().isEmpty();

    ctx.addManaCost(data.manaCost());
    ctx.addCastDelay(data.castDelay());
    ctx.updateRechargeTime(data.rechargeTime());
    ctx.addSpread(data.spread());
    ctx.setShape(data.shapeType(), data.spread());

    if (data.isExhaustive()) {
        // BURST_X：读空剩余所有法术
        int remaining = ctx.estimateRemainingSpells();
        ctx.addReadCount(remaining);
    } else if (isFirstInCast) {
        // 首位：设定施法次数
        // 当前施法次数需调整为 N（覆盖 wand 默认的 spellsPerCast）
        int currentRemaining = ctx.getRemainingCasts();
        if (count > currentRemaining) {
            ctx.addRemainingCasts(count - currentRemaining);
        }
        // 不修改 readCount — 每次 cast 仍从 readCount=1 开始
    } else {
        // 中位：装载 N 个投射物
        ctx.addReadCount(count - 1);
        ctx.extendModifiers(count - 1);
    }

    ctx.markAsCasted(stack);
}
```

### 3.7 载荷投射物命中时的触发 — SpellProjectileEntity.onHit()

```java
@Override
protected void onHitBlock(BlockHitResult result) {
    // ... 材料法术处理 ...

    // === 触发载荷：追加触发 (ADD) ===
    List<LoadedSpell> addPayload = this.payloads.get(TriggerType.HIT);
    if (addPayload != null && !addPayload.isEmpty()) {
        // 在命中位置逐层施放载荷
        Vec3 hitPos = result.getLocation();
        firePayloadAt(hitPos, addPayload);
    }

    this.discard();
}

@Override
public void tick() {
    super.tick();

    // === 触发载荷：定时触发 (TIMER) ===
    if (this.timerDelay > 0) {
        this.timerDelay--;
        if (this.timerDelay == 0) {
            List<LoadedSpell> timerPayload = this.payloads.get(TriggerType.TIMER);
            if (timerPayload != null && !timerPayload.isEmpty()) {
                firePayloadAt(this.position(), timerPayload);
            }
        }
    }
}

@Override
public void onRemovedFromWorld() {
    // === 触发载荷：死亡触发 (DEATH) ===
    if (this.removalReason == RemovalReason.DISCARDED) {
        List<LoadedSpell> deathPayload = this.payloads.get(TriggerType.DEATH);
        if (deathPayload != null && !deathPayload.isEmpty()) {
            firePayloadAt(this.position(), deathPayload);
        }
    }
}
```

---

## 4. 运算示例（走查）

### 例1：基础
```
法杖: [追加触发] [三重施法] [火花弹] [火球] [炸弹] [导弹] [能量球] [链锯]
```

| 步骤 | 操作 | 状态 |
|------|------|------|
| 1 | 读追加触发 | pendingHitTrigger=1 |
| 2 | 读三重施法(中位) | readCount += 2 → readCount=3 |
| 3 | 读火花弹① | addLayers=1, 载荷读[火球], remainingCasts=2 |
| 4 | 读炸弹② | addLayers=1, 载荷读[导弹], remainingCasts=1 |
| 5 | 读能量球③ | addLayers=1, 载荷读[链锯], remainingCasts=0 |
| 6 | 发射 | 火花弹→火球, 炸弹→导弹, 能量球→链锯 |

### 例2：多层触发
```
法杖: [追加触发] [追加触发] [双重施法] [火花弹] [火球] [炸弹] [导弹] [能量球] [链锯]
```

| 步骤 | 操作 | 状态 |
|------|------|------|
| 1 | ADD_TRIGGER×2 | pendingHitTrigger=2 |
| 2 | 双重施法(中位) | readCount += 1 → readCount=2 |
| 3 | 火花弹① | addLayers=2, 载荷读[火球, 炸弹] |
| 4 | 导弹② | addLayers=2, 载荷读[能量球, 链锯] |
| 5 | 发射 | 火花弹→火球+炸弹, 导弹→能量球+链锯 |

### 例3：首位多重施法
```
法杖: [三重施法(首位)] [追加触发] [火花弹] [火球] [炸弹] [导弹] [能量球] [链锯]
```

| 步骤 | 操作 | 状态 |
|------|------|------|
| 1 | 三重施法(首位) | remainingCasts=3 |
| 2 | 第1次施法: 追加触发→火花弹(触发→火球)→炸弹→导弹 | 发射3个 |
| 3 | 第2次施法: 能量球 | 发射1个 |
| 4 | 第3次施法: 链锯 | 发射1个 |

### 例4：载荷中有修正
```
法杖: [追加触发] [三重施法] [火花弹] [暴击提升] [火球] [炸弹] [导弹]
```

| 步骤 | 操作 | 状态 |
|------|------|------|
| 1 | ADD_TRIGGER→pendingHitTrigger=1 | |
| 2 | 三重施法(中位)→readCount=3 | |
| 3 | 火花弹①载荷读[暴击提升, 火球] | 载荷={暴击提升→火球} |
| 4 | 炸弹②无载荷(readCount消耗) | 单纯炸弹 |
| 5 | 发射 | 火花弹→暴击火球, 炸弹→导弹 |
| 6 | 主链修正栈恢复 | 暴击提升不泄露到炸弹 |

### 例5：载荷不够+召回
```
法杖: [追加触发] [四重施法] [火花弹] [火球] [炸弹] [链锯]
(假设上次施法后castedSpells中有[激光])
```

| 步骤 | 操作 | 状态 |
|------|------|------|
| 1 | ADD_TRIGGER→1, 四重施法→readCount=4 | |
| 2 | 火花弹①载荷读[火球] | remaining=2 left |
| 3 | 炸弹②载荷读[链锯] | remaining=1 left |
| 4 | 无更多队列法术→召回 激光③ | 载荷读空 |
| 5 | 发射3个 | 火花弹→火球, 炸弹→链锯, 激光→(no payload) |
| 6 | 第四重浪费 | 没召回到了 |

---

## 5. 集成点：现有代码需修改的位置

### 5.1 CastContext
- 新增字段: `pendingHitTrigger`, `pendingTimerTrigger`, `pendingDeathTrigger`, `savedModifiers`
- 新增方法: `snapshotModifiers()`, `restoreModifiers(List<SpellModifierData>)`, `estimateRemainingSpells()`, `addRemainingCasts(int)`
- `LoadedSpell` 新增构造器支持 `Map<TriggerType, List<LoadedSpell>> payloads`

### 5.2 SpellCasterEngine
- `processSpellByType()` 增加 `TRIGGER_HIT/TIMER/DEATH` 分支
- 新增 `processTriggerSpell()` 方法
- 新增 `readPayloadSpells()` 方法（递归载荷引擎）
- 新增 `readSubPayloads()` 方法（处理载荷投射物自身也有 pending trigger 的情况）
- `processMulticastSpell()` 区分首位/中位语义
- `processProjectileSpell()` 整合触发转移+载荷读取+修正恢复

### 5.3 SpellProjectileEntity
- 新增 `Map<TriggerType, List<LoadedSpell>> payloads` 字段
- 新增 `timerDelay` 字段（定时触发用）
- `onHitBlock()` / `onHitEntity()` 中调用 `firePayloadAt()` 处理 ADD_TRIGGER
- `tick()` 中递减 `timerDelay` 并处理 TIMER
- `onRemovedFromWorld()` 中处理 DEATH_TRIGGER
- 新增 `firePayloadAt(Vec3 pos, List<LoadedSpell>)` 方法 — 在给定位置创建投射物并发射

### 5.4 SpellData
- `triggerCount` 字段兼职 shape ordinal → 需要在 MULTICAST 以外的类型上也正确区分
- 建议：新增 `TriggerType` 属性而非复用 `triggerCount`

### 5.5 SpellDefinition
- 已支持 `isTriggered` 和 `triggerCount` 字段
- 需新增 `triggerType` 字段（"ADD"/"TIMER"/"DEATH"）
- JSON 格式示例：
```json
{
  "id": "ADD_TRIGGER",
  "type": "TRIGGER_HIT",
  "mana_cost": 10,
  "trigger_type": "ADD",
  "spell_count": 1
}
```

---

## 6. 文件结构

```
spell/
├── trigger/
│   ├── trigger.md            # 本文档
│   └── TriggerType.java      # 触发类型枚举
├── CastContext.java           # 施法上下文（需修改）
├── SpellCasterEngine.java     # 施法引擎（需修改）
├── SpellData.java             # 法术数据（需修改）
├── SpellDefinition.java       # 法术定义（需修改）
├── SpellType.java             # 法术类型（需新增 TRIGGER_HIT/TIMER/DEATH）
│
entity/
├── SpellProjectileEntity.java # 投射物实体（需修改：payloads + 触发逻辑）
```
# 历史设计稿（已归档）

> 本文描述的是 2026-05 的共享 `CastContext` 快照方案，代码已不再按此实现。
> 当前权威语义见 `docs/CASTING_ENGINE_SPECIFICATION.md`，当前扩展方式见
> `docs/ADDING_SPELLS.md`。载荷现在通过独立 `SpellBlockState` 隔离，禁止照本文复制旧 switch。
