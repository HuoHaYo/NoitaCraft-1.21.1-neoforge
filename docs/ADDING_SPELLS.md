# 新增法术指南

本项目的普通增量法术应优先做成数据驱动：只要新法术能归入已有 `SpellType`，通常只需修改
`src/main/resources/data/noitacraft/spells/noitacraft_spells.json`，不应再向施法引擎添加基于 ID 的分支。

## 一、先选择执行类型

| 类型 | 当前底层行为 |
|---|---|
| `PROJECTILE` | 消耗一个读法数，创建移动投射物，可携带触发载荷 |
| `STATIC_PROJECTILE` | 同投射物，但基础速度为 0 |
| `MATERIAL` | 投射物命中后放置方块，成功放置时才消耗次数 |
| `MODIFIER` | 不消耗读法数，把数据驱动效果加入当前 block 的修正栈 |
| `MULTICAST` | 不消耗读法数，增加 `spell_count - 1` 个读法数 |
| `TRIGGER_HIT/TIMER/DEATH` | 不消耗读法数，为下一个投射物增加对应载荷层 |
| `DIVIDE_BY` | 不消耗读法数，将下一投射物副本数乘以 `spell_count` |
| `LAMBDA` | 复制法术；目前仅支持 ALPHA/GAMMA/TAU/OMEGA/MU/PHI/SIGMA/ZETA |
| `PASSIVE` | 预处理发现，读取时等同空卡；具体被动效果仍需被动系统实现 |
| `UTILITY/OTHER` | 当前只处理读取和消耗；有世界效果的新行为必须先实现处理器 |

不要把尚未实现的特殊法术标成 `OTHER` 后就视为完成：它只会被读取，不会自动获得效果。

## 二、不要复用计数字段

- `spell_count`：只给 `MULTICAST` 和 `DIVIDE_BY` 使用。
- `projectile_count`：一张投射物卡产生的物理投射物数量。
- `trigger_type`：内置触发类型，值为 `HIT`、`TIMER` 或 `DEATH`。
- `trigger_count`：该触发类型读取的载荷投射物数量。
- `shape_type`：多重施法形状。

旧数据中投射物的 `spell_count` 会在加载边界兼容转换为 `projectile_count`，新数据必须写明确字段。

## 三、可直接配置的执行字段

```json
{
  "id": "EXAMPLE_HOMING_BURST",
  "name": "$action_example_homing_burst",
  "description": "$actiondesc_example_homing_burst",
  "texture": "example_homing_burst",
  "type": "PROJECTILE",
  "mana_cost": 20,
  "cast_delay": 3,
  "recharge_time": 0,
  "max_uses": -1,
  "is_unlimited": true,
  "spread": 1.0,
  "spell_count": 1,
  "projectile_count": 3,
  "trigger_type": "TIMER",
  "trigger_count": 1,
  "timer_delay_ticks": 40,
  "damage": 6.0,
  "speed": 1.2,
  "explosion_radius": 0.0,
  "spawn_levels": ["1", "2"],
  "spawn_probabilities": [0.5, 0.25],
  "never_unlimited": false
}
```

修正法术目前可配置：

- `damage_multiplier`
- `speed_multiplier`
- `projectile_count_multiplier`
- `modifier_applications`
- `light`
- `homing_strength`
- `critical_chance`
- `explosion_radius`

已有 `LIGHT`、`HOMING_SHORT`、`CRITICAL_HIT`、`SPEED`、`DAMAGE` 都使用这些字段，不再由
`SpellCasterEngine` 硬编码 ID。

## 四、注册时校验

启动时 `SpellDefinition.loadFromJson()` 会拒绝：

- 重复 ID；
- 非法 ID；
- `spawn_levels` 与 `spawn_probabilities` 长度不一致；
- 重数小于 2 的普通 `MULTICAST`/`DIVIDE_BY`；
- 非投射物携带内置触发；
- 没有已注册行为的 `LAMBDA`；
- 当前不支持类型的 `always_cast`。

校验失败会终止法术注册并指出具体 ID，避免错误拖到玩家施法时才出现。

## 五、需要 Java 行为时

1. 先确认效果不能由现有投射物或修正字段表达。
2. 若新增 `SpellType`，同时更新 `SpellType`、`SpellItem.formatType()` 和
   `SpellCasterEngine.processResolvedSpell()`。
3. 世界交互应放在投射物实体或独立服务中；牌库读取语义留在引擎中。
4. 主链与载荷必须共用 `processResolvedSpell()`，禁止再复制一套 payload switch。
5. 新的局部状态必须放进 `SpellBlockState`，不能放回共享 `CastContext`。
6. 为字段校验和 block 隔离补测试，然后运行 `gradlew.bat test`。

## 六、必须保持的边界

- 每条主链、每种触发载荷、每层嵌套载荷使用不同 `SpellBlockState`。
- 只有牌库游标、召回池、总法力/延迟和最终发射计划跨 block 共享。
- 法术使用次数在形成有效发射计划后统一提交；规划失败不得部分扣次数。
- `LoadedSpell` 必须保存自己的 group/shape/spread，不能使用“最后一次多重施法”的全局形状。
- Divide By 使用饱和乘法，总副本数硬上限为 4096。首次达到上限的 Divide By 正常结算；
  同一目标前的后续 Divide By 免费丢弃，直到目标投射物消费副本数并解除锁定。不要在新法术
  中绕过 `SpellBlockState.MAX_DIVIDE_COPIES`。
