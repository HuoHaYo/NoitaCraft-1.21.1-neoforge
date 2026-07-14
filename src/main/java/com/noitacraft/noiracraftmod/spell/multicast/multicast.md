# 多重施法 (Multicast Spell) 实现说明

## 概述

多重施法是一种法术类型 (`SpellType.MULTICAST`)，它不直接发射投射物，而是**扩展读法数 (readCount)**，使法杖能继续向下读取更多法术。读取到的法术会被装载 (loaded)，统一上膛后按多重施法指定的**形状 (ShapeType)** 分配发射方向。

## 核心机制

### 1. 读法链 (Read Chain)

```
法杖槽位: [MULTICAST, 投射物A, 投射物B, ...]
                │
                ▼
         readCount += spellCount - 1
         (例如 I_SHAPE 的 spellCount=2 → readCount+1)
                │
                ▼
         继续读取后续法术（如上膛投射物A、投射物B）
         当 readCount == 0 时停止读取
```

- 若 `spellCount` 耗尽前已读取完所有法术 → 尝试从已释放法术中**召回 (recall)**
- 召回到已上膛法术或 readCount 再次耗尽 → 停止召回，上膛所有已读取法术

### 2. 方向优先级 (Direction Priority)

发射时，法术按以下优先级分配方向槽：

1. **前方优先** — 与玩家朝向 (forward) 夹角最小的方向优先填充
2. **夹角相同** → 上方优先（Y 分量更大）
3. **上下相同** → 左方优先（以玩家右侧向量 `right` 为参考，-right 方向优先）

未被填充的方向槽留空。若上膛法术数 > 方向数，则循环分配 (`i % directions.size()`)。

## ShapeType 枚举

| 类型 | 方向数 | 描述 | 示意图 |
|------|--------|------|--------|
| `NONE` | 可变 | 全部向前，无特殊形状 | `→ → →` |
| `BURST` | 可变 | 全部向前，快速连射 | `→ → → →` |
| `SCATTER` | 可变 | 在 spread 角度圆锥内随机散射 | `↗ ↘ ↙ ↖` |
| `I_SHAPE` | 2 | 一前一后：forward + backward | `← · →` |
| `Y_SHAPE` | 2 | 左前右前：forward 绕 playerUp 旋转 ±45° | `↖ · ↗` |
| `T_SHAPE` | 3 | 前左右：forward + left + right（±90°） | `← · →` (3向) |
| `W_SHAPE` | 3 | 前/上偏30°/下偏30°：绕 right 轴旋转 | `↗ → ↘` |
| `CIRCLE` | 可变 | 完全随机方向（单位球面上均匀采样） | 360° 全向 |
| `PENTAGRAM` | 5 | 水平面均分5向，起始于 forward，按72°间隔 | 五芒星 |

## 坐标系 (Player-Relative Axes)

所有方向计算基于玩家的**本地坐标系**：

```
Forward = player.getLookAngle()           // 玩家视线方向
Right   = forward × worldUp(0,1,0)        // 玩家右侧
Up      = right × forward                  // 玩家上方
```

当玩家看向正上/正下时（forward 与 worldUp 平行），right 退化为 `(1,0,0)` (东方)。

## 方向计算算法

### Rodrigues' 旋转公式

所有方向的旋转使用 Rodrigues' 旋转公式：

```
v_rot = v·cos(θ) + (axis × v)·sin(θ) + axis·(axis·v)·(1-cos(θ))
```

其中：
- `v` — 待旋转向量
- `axis` — 旋转轴（单位向量）
- `θ` — 旋转角度（弧度）

### 各形状的生成逻辑

- **I_SHAPE**: direction[0]=forward, direction[1]=forward.reverse()
- **Y_SHAPE**: forward 绕 playerUp 旋转 -45° 和 +45°
- **T_SHAPE**: forward 绕 playerUp 旋转 0°, -90°, +90°
- **W_SHAPE**: forward 绕 right 旋转 0°, +30°, -30°
- **CIRCLE**: 在单位球面上均匀采样（θ∈[0,2π), φ∈[0,π]）
- **PENTAGRAM**: 生成5向 → 按角度距forward排序 → 等角优先左/上
- **SCATTER**: forward 绕 playerUp 随机偏航 + 绕 right 随机俯仰
- **BURST/NONE**: 全部取 forward 方向

### 额外散布 (Additional Spread)

计算完形状方向后，每个投射物还会叠加**总散布 (totalSpread)**：
```
totalSpread = wandSpread + sum(所有参与施法法术的spread)
```
散布以 `direction.yRot(randomYaw).xRot(randomPitch)` 方式施加。

## 文件结构

```
spell/multicast/
├── ShapeType.java                  # 形状枚举定义
└── MulticastShapeCalculator.java   # 方向计算工具类
    ├── calculateShapeDirections()  # 主入口：根据形状返回方向列表
    └── rotateAroundAxis()          # Rodrigues' 旋转公式实现

spell/
├── SpellCasterEngine.java          # 法术引擎（调用 MulticastShapeCalculator）
├── CastContext.java                # 施法上下文（存储 currentShape, shapeSpread）
├── SpellData.java                  # 法术数据（triggerCount 存储 shapeType.ordinal()）
└── SpellDefinition.java            # 法术定义（从 JSON 解析 shape_type）
```

## 数据流

```
JSON (shape_type: "I_SHAPE")
  → SpellDefinition.fromJson() → shapeType = ShapeType.I_SHAPE
    → SpellDefinition.createSpellData() → .shapeType(shapeType)
      → SpellData.triggerCount = I_SHAPE.ordinal()  // 注意：.shapeType() 必须在 .triggerCount() 之后调用
        → SpellItem.getSpellData() → 始终从 supplier 重新生成（忽略持久化的旧数据）
          → processMulticastSpell() → ctx.setShape(data.shapeType(), data.spread())
            → fireLoadedSpells() → MulticastShapeCalculator.calculateShapeDirections(shape, ...)
              → 各投射物按方向优先级分配
```

## 关键注意事项

1. **`.shapeType()` 必须在 `.triggerCount()` 之后调用** — 两者写入同一个字段 (`triggerCount`)。`.triggerCount(0)` 会覆盖形状序数为 NONE。
2. **`getSpellData()` 始终重新生成** — 静态定义字段（shape, type, manaCost 等）从 supplier 重新获取，仅保留动态字段（uses, maxUses）。防止持久化数据冻结旧的定义。
3. **spellCount 控制读法数而非方向数** — 上膛的法术数由 spellCount 间接决定（通过 readCount 机制），方向数由 ShapeType 固定或 `count` 参数动态决定。
# 历史设计稿（已归档）

> 当前每个法术块使用独立 `SpellBlockState`，每个 `LoadedSpell` 保存自己的 group/shape/spread。
> 请以 `docs/CASTING_ENGINE_SPECIFICATION.md` 和 `docs/ADDING_SPELLS.md` 为准。
