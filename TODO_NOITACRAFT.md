# NoitaCraft — Noita 三维化 TODO 清单

> 目标：将 Noita 的完整内容适配到 Minecraft 3D 世界 (NeoForge 1.21.1)
> 当前状态：法术系统核心已完成 (Projectile, Modifier, Multicast, SpellCasterEngine)
> 数据来源：noita-data/ (514 法术, 105+ 天赋, 100+ 生物, 150+ 生物群系)

---

## 一、法术系统 (Spell System) — 扩展现有框架

### 1.1 触发/定时法术系统 (Trigger/Timer/Death Trigger)
**Noita 原作**: 投射物命中/定时/死亡时触发后续法术块
**NoitaCraft 现状**: ✅ 核心引擎已实现 (2026-05-23)

- [x] **1.1.1 触发法术 (Trigger)** — 投射物击中实体/方块时触发载荷法术 ✅
  - ✅ SpellType.TRIGGER_HIT 类型：追加触发标记
  - ✅ SpellProjectileEntity: onHitBlock/onHitEntity 触发 ADD 载荷
  - ✅ 载荷以递归迷你引擎读取 (readPayloadSpells)，支持修正/多重施法/嵌套触发
  - ✅ 载荷使用父投射物坐标系 (firePayloadAt)
  - ✅ LIGHT_BULLET_TRIGGER (spark_bolt_trigger) 和 LIGHT_BULLET_TRIGGER_2 (spark_bolt_double_trigger) JSON 已配置
  - [ ] 其余 ~28 个触发法术 JSON 需添加 `is_triggered`/`trigger_count` 字段
- [x] **1.1.2 定时法术 (Timer)** — 投射物存在 N 帧后触发载荷法术 ✅
  - ✅ SpellType.TRIGGER_TIMER 类型：定时触发标记
  - ✅ SpellProjectileEntity.tick(): timerDelay 倒计时 → 触发 TIMER 载荷
  - ✅ ADD_TIMER JSON 已配置 (TRIGGER_TIMER 类型)
  - [ ] 其余 ~15 个定时法术 JSON 需更新
- [x] **1.1.3 死亡触发法术 (Death Trigger)** — 投射物生命周期结束时触发 ✅
  - ✅ SpellType.TRIGGER_DEATH 类型：死亡触发标记
  - ✅ SpellProjectileEntity.tick()/discard: 过期时触发 DEATH 载荷
  - [ ] BLACK_HOLE_DEATH_TRIGGER 等 JSON 需更新
- [x] **1.1.4 Lambda/希腊字母法术** — 法术复制/调用其他法术 ✅
  - ✅ SpellType.LAMBDA 类型 + processLambdaSpell() 拷贝引擎
  - ✅ ALPHA/GAMMA: 复制魔杖首/尾法术
  - ✅ TAU: 复制队列中后2个法术
  - ✅ OMEGA: 复制魔杖全部法术(跳过自身和魔杖刷新)
  - ✅ MU/PHI/SIGMA: 按类型筛选复制(修正/投射物/静态投射物，无视延迟/充能/法力)
  - ✅ ZETA: 随机复制另一魔杖中某个法术
- [x] **1.1.5 除法法术 (Divide By)** — 复制法术多次执行 ✅
  - ✅ DIVIDE_2/3/4/10: 将后续法术复制 N 次（法力仅扣一次，使用次数仅扣一次）
- [ ] **1.1.6 法术描述系统** — 为所有法术添加游戏内描述
  - 在 SpellData 中添加 description 字段（翻译键）
  - 在 SpellItem 工具提示中显示描述文本
  - 为 noitacraft_spells.json 中所有法术添加有意义的 description
  - 为 en_us.json / zh_cn.json 添加对应的 actiondesc_* 翻译

### 1.2 静态投射物 (Static Projectile) — 原地施放
**Noita 原作**: 在玩家位置施放投射物（不发射），常与触发性投射物配合
**NoitaCraft 现有**: SpellType.STATIC_PROJECTILE 枚举值存在但未实现特殊逻辑

- [ ] **1.2.1 静态投射物核心逻辑**
  - processStaticProjectile(): 在玩家位置生成投射物实体(velocity=0)
  - 46个静态投射物法术需要适配
- [ ] **1.2.2 盾牌系静态投射物**
  - ENERGY_SHIELD: 玩家前方能量护盾
  - ENERGY_SHIELD_SECTOR: 扇形能量护盾
  - ENERGY_SHIELD_SHOT: 发射护盾投射物
- [ ] **1.2.3 场地系静态投射物**
  - CIRCLE_FIRE/ACID/OIL/WATER: 玩家周围环形火焰/酸/油/水
  - SEA_LAVA/ALCOHOL/OIL/WATER/SWAMP/ACID/ACID_GAS/MIMIC: 大片区域效果
  - CLOUD_WATER/BLOOD/ACID/THUNDER: 云雾区域效果
- [ ] **1.2.4 墙壁/平台系静态法术**
  - WALL_HORIZONTAL/VERTICAL/SQUARE: 在玩家前方生成墙壁
  - TEMPORARY_WALL/PLATFORM: 临时墙壁/平台

### 1.3 实用法术 (Utility Spells) — 非攻击性功能
**Noita 原作**: 25种实用法术 (ACTION_TYPE_UTILITY)
**NoitaCraft 现有**: SpellType.UTILITY 枚举值存在，SpellCasterEngine 将其归入 processOtherSpell()

- [ ] **1.3.1 传送法术**
  - TELEPORT_PROJECTILE: 发射传送弹(命中后传送玩家)
  - TELEPORT_PROJECTILE_SHORT: 短距离传送
  - TELEPORT_PROJECTILE_STATIC: 静态传送投射物
  - TELEPORT_PROJECTILE_CLOSER: 将目标传送到玩家处
  - SWAPPER_PROJECTILE: 与目标交换位置
  - TELEPORT_HOME: 传送到神圣之山
- [ ] **1.3.2 变形法术**
  - POLYMORPH: 将目标变成羊 (Minecraft 已有羊实体)
  - CHAOS_POLYMORPH: 随机变形
  - MASS_POLYMORPH: 范围变形
- [ ] **1.3.3 吸尘器法术**
  - VACUUM_POWDER: 吸引粉末材料
  - VACUUM_LIQUID: 吸引液体
  - VACUUM_ENTITIES: 吸引实体
- [ ] **1.3.4 投掷/召唤法术**
  - SUMMON_ROCK/EGG/HOLLOW_EGG: 投掷物理物体
  - SUMMON_WANDGHOST: 召唤幽灵之杖
  - SUMMON_PORTAL: 召唤传送门
- [ ] **1.3.5 建筑/建造法术**
  - BUILDING_BOARD_WOOD: 放置木板
  - BUILDING_BACK_WALL_ROCK: 放置石墙
  - BUILDING_PRESSURE_PLATE: 放置压力板
  - BUILDING_PHYSICS_TEMPLEDOOR: 放置圣殿门
- [ ] **1.3.6 触手法术**
  - TENTACLE: 从玩家延伸触手
  - TENTACLE_TIMER: 定时版
  - BLOODTENTACLE: 血腥触手
- [ ] **1.3.7 破坏法术**
  - DESTRUCTION: 大规模破坏周围方块
  - NUKE/NUKE_GIGA: 核弹
  - METEOR_RAIN/WORM_RAIN: 天降陨石/蠕虫雨
- [ ] **1.3.8 其他实用法术**
  - MAGIC_SHIELD/BIG_MAGIC_SHIELD: 魔法护盾
  - HEAL_BULLET/ANTIHEAL: 治疗/反治疗弹
  - X_RAY: 透视
  - BLINDNESS: 致盲
  - TELEPORTATION: 随机传送
  - TELEPATHY: 心灵感应
  - CHARM/BERSERK: 魅惑/狂暴

### 1.4 被动法术 (Passive Spells)
**Noita 原作**: 5个被动法术 (ACTION_TYPE_PASSIVE)
**NoitaCraft 现有**: SpellType.PASSIVE, SpellCasterEngine 中只做 readCount-- 无其他效果

- [ ] **1.4.1 被动法术效果实现**
  - MANA: 增加法力回复速度
  - SKULL: 产生一个跟随玩家的头骨
  - OTHERS: 其他被动效果

### 1.5 其他法术 (Other Spells) — 特殊/随机
**Noita 原作**: 43个OTHER类型法术

- [ ] **1.5.1 随机法术**
  - RANDOM_SPELL: 随机施放一个法术
  - RANDOM_PROJECTILE: 随机施放一个投射物法术
  - RANDOM_MODIFIER: 随机施放一个修饰器法术
  - RANDOM_STATIC_PROJECTILE: 随机施放一个静态投射物
  - DRAW_RANDOM/DRAW_RANDOM_X3/DRAW_3_RANDOM: 从法杖随机抽取法术
  - GENERATE_RANDOM_DECK_5: 生成5个随机法术
- [ ] **1.5.2 全类法术**
  - ALL_NUKES/ALL_DISCS/ALL_ROCKETS/ALL_DEATHCROSSES/ALL_BLACKHOLES/ALL_ACID: 施放同类型所有法术
  - ALL_SPELLS: 施放全部法术
- [ ] **1.5.3 音乐法术 (Ocarina/Kantele)**
  - OCARINA_A~F/GSHARP/A2: 陶笛音符 (8个)
  - KANTELE_A/D/DIS/E/G: 康特勒琴音符 (5个)
- [x] **1.5.4 法术复制/触发附加** ✅ 核心引擎已实现 (2026-05-23)

  **ADD_TRIGGER / ADD_TIMER / ADD_DEATH_TRIGGER** — 为下一个投射物法术动态附加触发属性

  **已实现的架构**:
  - `SpellType.TRIGGER_HIT` / `TRIGGER_TIMER` / `TRIGGER_DEATH` — 三种触发标记
  - `CastContext.pendingHitTrigger` / `pendingTimerTrigger` / `pendingDeathTrigger` — 累加器
  - `processTriggerSpell()` — 触发法术不消耗 readCount，只累加 pending 计数器
  - `processProjectileSpell()` — 装载时快照 pending → 清零 → 递归 readPayloadSpells() → 存入 LoadedSpell.payloads
  - `readPayloadSpells()` — 递归迷你引擎，载荷修正/多重施法/嵌套触发打包而不泄露到主链
  - 修正栈快照/恢复机制 (snapshotModifiers/restoreModifiers) 确保载荷边界
  - `processMulticastSpell()` — 区分首位 (remainingCasts=N) / 中位 (readCount+=N-1)
  - `SpellProjectileEntity.setPayloads()` → onHit → firePayloadAt(hitPos, parentDir)
  - 载荷使用父投射物坐标系 (用户需求)
  - 设计文档: `spell/trigger/trigger.md`

  **已完成法术**:
  - ✅ ADD_TRIGGER (追加触发) — type: TRIGGER_HIT
  - ✅ ADD_TIMER (追加定时触发) — type: TRIGGER_TIMER
  - ✅ LIGHT_BULLET_TRIGGER (带触发的火花弹) — is_triggered:true, trigger_count:1
  - ✅ LIGHT_BULLET_TRIGGER_2 (带双重触发的火花弹) — is_triggered:true, trigger_count:2

  - [ ] **DUPLICATE_ON_DEATH**: 死亡时复制 (独立法术，非触发系统)
- [ ] **1.5.5 混乱/错误法术**
  - LARPA_CHAOS/LARPA_DOWNWARDS/LARPA_UPWARDS/LARPA_CHAOS_2/LARPA_DEATH: 混乱路径效果
  - MISFIRE/MISFIRE_CRITICAL: 哑火/暴击哑火
  - CESSATION: 终止一切

### 1.6 条件法术 (Conditional Spells)
**Noita 原作**: 条件判断法术块

- [ ] **1.6.1 IF/ELSE 条件系统**
  - IF_ENEMY: 如果有敌人在附近 → 执行后续法术
  - IF_PROJECTILE: 如果有投射物在飞行 → 执行后续法术
  - IF_HP: 如果生命值高于阈值 → 执行后续法术
  - IF_HALF: 如果生命值低于一半 → 执行后续法术
  - IF_END: 结束条件块
  - IF_ELSE: 否则分支

### 1.7 颜色法术 (Color/Visual Modifiers)
- [ ] **1.7.1 颜色修饰器**
  - COLOUR_RED/ORANGE/GREEN/YELLOW/PURPLE/BLUE: 为投射物染色
  - COLOUR_RAINBOW: 彩虹色(循环变色)
  - COLOUR_INVIS: 隐形(透明)
  - RAINBOW_TRAIL: 彩虹尾迹

### 1.8 轨迹法术 (Trail Modifiers)
- [ ] **1.8.1 材料轨迹**
  - WATER_TRAIL/BLOOD_TRAIL/OIL_TRAIL/ACID_TRAIL/POISON_TRAIL/GUNPOWDER_TRAIL: 投射物留下材料轨迹
  - FIRE_TRAIL/BURN_TRAIL: 火焰/燃烧轨迹
  - TORCH/TORCH_ELECTRIC: 火把/电火把

### 1.9 弹跳法术 (Bounce Modifiers)
- [ ] **1.9.1 弹跳修饰器**
  - BOUNCE: 使投射物弹跳
  - REMOVE_BOUNCE: 移除弹跳
  - BOUNCE_EXPLOSION/SPARK/LASER/LASER_EMITTER/LARPA/SMALL_EXPLOSION/LIGHTNING/HOLE: 弹跳时触发效果

### 1.10 制导法术 (Homing System)
- [ ] **1.10.1 制导系统实现**
  - HOMING: 追踪最近敌人
  - HOMING_SHORT: 短距离追踪
  - HOMING_ROTATE: 旋转追踪
  - HOMING_SHOOTER: 追踪射击者
  - HOMING_ACCELERATING: 加速追踪
  - HOMING_CURSOR: 追踪光标
  - HOMING_AREA: 区域追踪
  - HOMING_PROJECTILE: 追踪其他投射物
  - HOMING_WAND: 追踪法杖
  - AUTOAIM: 自动瞄准
  - ANTI_HOMING: 反制导

### 1.11 路径修饰器 (Path Modifiers)
- [ ] **1.11.1 弹道路径系统**
  - SINEWAVE: 正弦波路径
  - CHAOTIC_ARC: 混沌弧线
  - PINGPONG_PATH: 乒乓路径(来回)
  - AVOIDING_ARC: 避让弧线
  - FLOATING_ARC: 漂浮弧线
  - HORIZONTAL_ARC: 水平弧线
  - LINE_ARC: 直线弧线
  - FLY_DOWNWARDS/FLY_UPWARDS: 向下/向上飞行
  - PHASING_ARC: 相位弧线
  - ORBIT_SHOT: 轨道射击
  - SPIRALING_SHOT: 螺旋射击
  - TRUE_ORBIT: 真实轨道(绕玩家旋转)
  - ORBIT_DISCS/FIREBALLS/NUKES/LASERS/LARPA: 轨道系列

### 1.12 命中效果修饰器 (Hit Effect Modifiers)
- [ ] **1.12.1 命中特效系统**
  - EXPLOSION/EXPLOSION_LIGHT: 命中时爆炸/轻爆炸
  - FIRE_BLAST/POISON_BLAST/ALCOHOL_BLAST/THUNDER_BLAST: 元素爆炸
  - CHARM_FIELD/BERSERK_FIELD/POLYMORPH_FIELD/CHAOS_POLYMORPH_FIELD: 状态场地
  - ELECTROCUTION_FIELD/FREEZE_FIELD/REGENERATION_FIELD/TELEPORTATION_FIELD/LEVITATION_FIELD: 其他场地
  - SHIELD_FIELD: 护盾场地
  - PROJECTILE_TRANSMUTATION_FIELD/THUNDER_FIELD/GRAVITY_FIELD: 投射物转化/雷电/重力场地
- [ ] **1.12.2 暴击修饰器**
  - CRITICAL_HIT: 增加暴击率
  - HITFX_BURNING_CRITICAL_HIT: 燃烧暴击
  - HITFX_CRITICAL_WATER/OIL/BLOOD: 对应液体暴击效果

### 1.13 射线法术 (Ray Spells)
- [ ] **1.13.1 射线系统**
  - LASER: 激光射线
  - MEGALASER: 巨型激光
  - LIGHTNING: 闪电
  - BALL_LIGHTNING: 球状闪电
  - LASER_EMITTER/LASER_EMITTER_FOUR/LASER_EMITTER_CUTTER: 激光发射器
  - FIREBALL_RAY/LIGHTNING_RAY/TENTACLE_RAY/LASER_EMITTER_RAY: 元素射线
  - FIREBALL_RAY_LINE/ENEMY 变种

### 1.14 材料转化修饰器 (Material Conversion)
- [ ] **1.14.1 材料转化系统**
  - WATER_TO_POISON/BLOOD_TO_ACID/LAVA_TO_BLOOD/LIQUID_TO_EXPLOSION/TOXIC_TO_ACID/STATIC_TO_SAND
  - TRANSMUTATION: 物质转化
  - RANDOM_EXPLOSION: 随机爆炸
  - NECROMANCY: 亡灵法术

### 1.15 其他修饰器
- [ ] **1.15.1 电击系列**
  - ELECTRIC_CHARGE: 电击
  - ARC_ELECTRIC/FIRE/GUNPOWDER/POISON: 电弧系列
- [ ] **1.15.2 特殊修饰器**
  - MATTER_EATER: 物质吞噬者
  - FREEZE: 冻结
  - GORE: 血腥效果
  - FIZZLE: 呲啦

### 1.16 已实现但需要完善的法术系统
- [ ] **1.16.1 完善 MaterialSpell 方块放置逻辑** (计划已有，未实现)
- [ ] **1.16.2 完善 SpellModifier 修饰器效果** — 现已支持 LIGHT/HOMING/CRITICAL，需扩展到全部类型
- [ ] **1.16.3 完善 MulticastShapeCalculator** — CIRCLE/PENTAGRAM 真实实现 (目前用6方向近似)
- [ ] **1.16.4 方向优先级算法** — 已写在 multicast.md 但未编码实现

---

## 二、天赋系统 (Perk System) — 全新系统

**Noita 原作**: 105+种天赋，在神圣之山3选1
**NoitaCraft 现有**: 无

### 2.1 天赋框架
- [ ] **2.1.1 Perk.java** — Capability 附加数据，存储已获取天赋列表
- [ ] **2.1.2 PerkRegistry** — 注册所有天赋，定义效果
- [ ] **2.1.3 PerkSelectionGUI** — 神圣之山天赋选择界面(3选1)
- [ ] **2.1.4 PerkRerollSystem** — 天赋重roll机制(费用递增)
- [ ] **2.1.5 PerkAltarBlock** — 天赋祭坛方块(神圣之山中)
- [ ] **2.1.6 PerkRemovalAltar** — 天赋移除祭坛(可以移除天赋)

### 2.2 战斗天赋 (~15个)
- [ ] CRITICAL_HIT: +暴击率 (可堆叠)
- [ ] CRITS_2X_DAMAGE: 暴击伤害翻倍
- [ ] LOW_HP_DAMAGE_BOOST: 低血量时伤害加成
- [ ] DAMAGING_AURA: 伤害光环
- [ ] CONTACT_DAMAGE: 接触伤害
- [ ] DEATH_GHOST: 杀死敌人后释放幽灵
- [ ] REVENGE_BULLET: 受击时发射子弹
- [ ] REVENGE_EXPLOSION: 受击时爆炸
- [ ] REVENGE_RATS: 受伤时召唤老鼠群
- [ ] REVENGE_TENTACLE: 受击时释放触手
- [ ] BERSERK: 狂暴(双倍伤害 + 双倍受伤)
- [ ] GLASS_CANNON: 玻璃大炮(5x伤害 + 0.2x血量)
- [ ] RISKY_CRITICAL: 风险暴击
- [ ] EXTRA_KNOCKBACK: 额外击退
- [ ] KNOCKBACK_CONTROL: 击退控制

### 2.3 防御天赋 (~15个)
- [ ] SHIELD: 护盾(阻挡一次伤害后恢复)
- [ ] PROTECTION_FIRE: 防火
- [ ] PROTECTION_EXPLOSION: 防爆
- [ ] PROTECTION_ELECTRICITY: 防电
- [ ] PROTECTION_FREEZE: 防冻
- [ ] PROTECTION_RADIOACTIVITY: 防辐射
- [ ] PROTECTION_MELEE: 近战防护
- [ ] STAINLESS_ARMOUR: 不锈钢护甲(减少受伤)
- [ ] SAVING_GRACE: 致死伤害时保留1HP(冷却)
- [ ] REPELLING_CAPE: 排斥斗篷
- [ ] NO_DAMAGE_FLASH: 无伤害闪烁
- [ ] NO_MORE_KNOCKBACK: 免疫击退
- [ ] PERMANENT_FLYING: 永久飞行
- [ ] INVISIBILITY: 隐身
- [ ] RESPAWN: 重生一次

### 2.4 移动天赋 (~10个)
- [ ] MOVEMENT_FASTER: 移动加速(可堆叠)
- [ ] HOVER_BOOST: 悬浮加速
- [ ] FASTER_LEVITATION: 浮空加速
- [ ] LOW_GRAVITY: 低重力
- [ ] HIGH_GRAVITY: 高重力(可堆叠)
- [ ] SPEED_DIVER: 水中移动加速
- [ ] STRONG_KICK: 强力踢
- [ ] TELEKINESIS: 念力(远程拾取)
- [ ] THUNDER_KICK: 雷电踢
- [ ] LEGGY_FEET: 蜈蚣腿(移动留下轨迹)

### 2.5 法杖/施法天赋 (~15个)
- [ ] EXTRA_SLOTS: 额外法术槽位(+1)
- [ ] EXTRA_WAND_SLOT: 额外法杖槽位(+1)
- [ ] FASTER_WANDS: 更快的法杖(-施法延迟)
- [ ] NO_MORE_SHUFFLE: 法杖不再洗牌
- [ ] ALWAYS_CAST: 始终施放(法杖添加固定法术)
- [ ] EXTRA_CHARGES: 额外充能
- [ ] UNLIMITED_SPELLS: 无限法术
- [ ] EDIT_WANDS_EVERYWHERE: 随处编辑法杖
- [ ] NO_WAND_EDITING: 禁止编辑法杖(负面)
- [ ] WAND_EXPERIMENTER: 法杖实验者
- [ ] LOWER_SPREAD: 降低散布
- [ ] FAST_PROJECTILES: 快速投射物
- [ ] DUPLICATE_PROJECTILE: 复制投射物
- [ ] HEAVY_AMMO: 重型弹药(减速+增伤)
- [ ] DOUBLE_CAST: 双倍施法

### 2.6 金钱天赋 (~8个)
- [ ] EXTRA_MONEY: 额外金币
- [ ] EXTRA_MONEY_TRICK_KILL: 技巧击杀额外金币
- [ ] GOLD_IS_FOREVER: 金币永不消失
- [ ] TRICK_BLOOD_MONEY: 血金(暴击击杀掉血金)
- [ ] EXPLODING_GOLD: 爆炸金币(可堆叠到6层)
- [ ] GOLD_ATTRACTION: 金币吸引(更大拾取范围)
- [ ] GOLD_NO_DISAPPEAR_WHILE_SEEN: 可见金币不消失
- [ ] GOLD_STAY_FOREVER: 金币永远留存

### 2.7 生命/治疗天赋 (~10个)
- [ ] EXTRA_HP: +25%最大生命(可堆叠)
- [ ] VAMPIRISM: 吸血(击杀回复HP)
- [ ] HEARTS_MORE_EXTRA_HP: 红心恢复更多HP
- [ ] MULTIPLY_HP: 生命值翻倍
- [ ] FOOD_CLOCK: 食物时钟(随时间回血)
- [ ] IRON_STOMACH: 铁胃(吃材料回血)
- [ ] MANA_FROM_KILLS: 击杀恢复法力
- [ ] MANA_DISCOUNT: 法力折扣
- [ ] GLASS_CANNON: 牺牲生命换伤害(已在战斗天赋)
- [ ] SAVING_GRACE: 免死(已在防御天赋)

### 2.8 探索天赋 (~10个)
- [ ] MAP: 显示地图
- [ ] REVEAL_SECRETS: 揭示秘密区域
- [ ] ITEM_RADAR: 物品雷达(探测附近物品)
- [ ] WAND_RADAR: 法杖雷达
- [ ] MOON_RADAR: 月亮雷达
- [ ] VISION: 夜视
- [ ] REMOVE_FOG_OF_WAR: 消除战争迷雾
- [ ] TELEPATHIC_VISION: 心灵视野
- [ ] RADAR_ENEMY: 敌人雷达
- [ ] BREATH_UNDERWATER: 水下呼吸

### 2.9 环境/元素天赋 (~10个)
- [ ] DISSOLVE_POWDERS: 溶解粉末(自动挖掘软方块)
- [ ] MELT: 熔解(融化冰块/雪)
- [ ] MOLD: 霉菌(将材料转化为真菌)
- [ ] FASTER_SWIMMING: 快速游泳
- [ ] LIQUID_MOVEMENT: 液体中自由移动
- [ ] TELEPORTITIS: 传送病(受伤随机传送)
- [ ] TELEPORTITIS_DODGE: 闪避传送(闪避时传送)
- [ ] LEVITATION_TRAIL: 悬浮尾迹
- [ ] WORM_ATTRACTOR: 蠕虫吸引者
- [ ] WORM_BIGGER_HOLES/SMALLER_HOLES: 蠕虫洞口大小

### 2.10 投射物操纵天赋 (~6个)
- [ ] PROJECTILE_REPULSION: 投射物排斥(弹开敌人投射物)
- [ ] PROJECTILE_REPULSION_SECTOR: 扇形排斥
- [ ] PROJECTILE_HOMING: 投射物追踪(自己投射物追踪敌人)
- [ ] PROJECTILE_HOMING_SHOOTER: 追踪射击者
- [ ] PROJECTILE_SLOW_FIELD: 投射物减速场
- [ ] PROJECTILE_EATER_SECTOR: 投射物吞噬者扇形

### 2.11 召唤/跟班天赋 (~8个)
- [ ] HOMUNCULUS: 人造人(小跟班)
- [ ] PLAGUE_RATS: 瘟疫鼠群(击杀召唤老鼠)
- [ ] CORDYCEPS: 虫草(击杀召唤真菌)
- [ ] LUKKI_MINION: 蜘蛛仆从
- [ ] ANGRY_GHOST: 愤怒幽灵
- [ ] ANGRY_LEVITATION: 愤怒悬浮
- [ ] ATTACK_FOOT: 攻击脚
- [ ] HELPER_ORB: 助手球

### 2.12 其他天赋 (~15个)
- [ ] PERKS_LOTTERY: 天赋彩票
- [ ] GAMBLE: 赌博
- [ ] EXTRA_PERK: 额外天赋
- [ ] ROLL_AGAIN: 重新投掷
- [ ] MYSTERY_EGG/EGGPLANT: 神秘蛋/茄
- [ ] PEACE_WITH_GODS: 与神明和平
- [ ] PERSONAL_LASER: 个人激光
- [ ] PERSONAL_RAINCLOUD: 个人雨云
- [ ] FUNGAL_DISEASE: 真菌病
- [ ] PERSUASION: 说服(将敌人转化为盟友几率)
- [ ] GLOBAL_GORE: 全局血腥
- [ ] POTION_DROP: 药剂掉落
- [ ] EXPLODING_CORPSES: 尸体爆炸
- [ ] CURSED_POWER: 诅咒之力
- [ ] DESTRUCTION_ENHANCEMENT: 破坏强化

---

## 三、法杖系统 (Wand System) — 大幅扩展

**NoitaCraft 现有**: 基础 WandData, WandSpellInventory, 洗牌/非洗牌, 基础施法
**Noita 原作**: 多层法杖，随机属性，Always Cast，外观/稀有度

### 3.1 法杖属性扩展
- [ ] **3.1.1 完整属性体系**
  - shuffle (洗牌): 已实现
  - spellsPerCast (每次施放法术数): 已实现
  - castDelay (施法延迟): 已实现
  - rechargeTime (充能时间): 已实现
  - manaMax (最大法力): 已实现
  - manaChargeSpeed (法力充能速度): 已实现
  - capacity (容量/槽位数): 已实现
  - spread (散布角度): 已实现 (但需要完善计算)
  - **新增**: speedMultiplier (投射物速度倍率)
  - **新增**: alwaysCastSpell (始终施放法术 — 法杖自带一个不可移除的法术)
  - **新增**: wandTier (法杖等级 1-10，影响生成属性)
  - **新增**: wandRarity (稀有度: common/uncommon/rare/epic/legendary)

### 3.2 法杖生成系统
- [ ] **3.2.1 分层法杖模板** — noita-data中6层法杖模板
  - wand_level_01~06, wand_level_10 (基础/更好/并行版)
  - wand_unshuffle_01~06 (非洗牌法杖)
  - 特殊命名法杖: wand_arpaluu, wand_kiekurakeppi, wand_leukaluu, wand_petri, wand_ruusu, wand_valtikka, wand_varpuluuta, wand_vasta, wand_vihta
- [ ] **3.2.2 法杖生成属性计算**
  - 基于等级的属性随机范围
  - 属性cost系统（总点数限制，各属性和决定等级）
- [ ] **3.2.3 法杖外观系统** — 不同材质/颜色/模型 (sprites from noita-data)

### 3.3 法杖交互
- [ ] **3.3.1 法杖编辑GUI** — 在神圣之山或持有 EDIT_WANDS_EVERYWHERE 天赋时
  - 拖拽法术图标到/从法杖
  - 重新排序法术
  - 移除法术
- [ ] **3.3.2 法杖实验台 (Wand Experimenter)** — 神圣之山中的方块
- [ ] **3.3.3 法杖幽灵 (Wand Ghost)** — 携带法杖的幽灵实体

---

## 四、世界生成 (World Generation) — 核心重构

**NoitaCraft 现有**: 无自定义世界生成
**架构决策**: 采用**单维度自定义世界** (`noitacraft:noita_world`)，理由如下：
- Noita 的"不断向下挖掘"是核心体验，多维度破坏物理连续性（液体流、蠕虫掘进、投射物穿越）
- 单维度内所有层级自然贯通，无需加载中断
- 原版 Overworld 保留不变，玩家通过仪式传送门进入

### 4.1 世界结构与维度设计
- [ ] **4.1.1 自定义维度 `noitacraft:noita_world`**
  - 使用多层 ChunkGenerator 组合（地表/地下复用主世界生成器，地狱复用下界生成器，天空自定义浮岛）
  - 维度高度: `min_y=-2048, max_y=2048`（总高 4096 格，容纳天空9层 + 地表 + 主地下8层 + 地狱9层 + 过渡层）
  - **与主世界 1:1 X/Z 映射** — 玩家在主世界的 (X, Z) 坐标直接对应 Noita 世界的 (X, Z)
  - 主世界 (Overworld) 保持原版不变

- [ ] **4.1.2 进入机制 — 巨蛋仪式 (Giant Egg Ritual)**
  - 在主世界收集/合成一颗**巨蛋 (Giant Egg)** — 参考 Noita 中朋友房间的神秘蛋
  - 在特定结构（如地下的远古祭坛）中放置巨蛋并激活（红石信号/法术充能/击杀特定BOSS）
  - 激活后巨蛋破裂，生成通往 `noitacraft:noita_world` 的**传送门**
  - 传送门为双向结构，进入后可从 Noita 世界返回主世界
  - **1:1 坐标映射**: 主世界传送门 (X, Z) → Noita 世界同坐标 (X, Z) 处生成对应入口
  - 此设计赋予玩家选择权：可以永远留在主世界，也可以主动"开启冒险"

- [ ] **4.1.3 地表段 — 直接复用主世界生成**
  - 地表 (Y=64~128) 完全复用 Overworld 的地形和生物群系生成
  - 主世界群系直接沿用，不做类型转换，仅替换原版人造结构：
    | 原版结构 | 替换为 |
    |----------|--------|
    | 村庄/掠夺者哨塔 | 神圣之山入口 + 废弃小屋 |
    | 沙漠神殿 | 金字塔入口 |
    | 海底遗迹 | 湖底神殿 + 深渊入口 |
    | 雪屋 | 冰封祭坛 |
  - 地表以下 (Y<48) 进入主地下洞穴层，不再有原版深板岩/基岩层
  - 雪山巅约在 Y=128 高度，为地表最高点

- [ ] **4.1.4 垂直分层体系** — 全高 4096 格 (Y=-2048~2048)，六段式结构

  **各层生成方式**:
  - 地表段: 复用主世界地表生成器
  - 主地下段: 复用主世界洞穴生成器（各层替换对应方块调色板）
  - 地狱段: 每层复用下界生成逻辑（调整生物群系/结构）
  - 天空段: 团块状浮空云朵/岛屿（自定义生成器）

  **圣山规则**: 神圣之山位于两层之间，高约 16 格，**占用上一层空间**。

  **高度伸缩原则**（优先级从高到低）:
  1. 主地下 7 层高度为基准（总高 864），天空七层和地狱七层的每层高度与之严格对齐
  2. 天空顶层 / 地狱底层高度优先伸缩，吸收总高误差
  3. 空置区高度最后调整

  ---

  **🏔️ 地表段 (Surface) — Y=64~128**（复用主世界生成）
  - 地表群系: 森林/沙漠/雪原/湖泊，直接复用主世界地形
  - 雪山巅约 Y=128，为地表最高点

  **⛏️ 主地下 7 层 (Underground) — Y=48~-816**（复用主世界洞穴生成）

  | # | 层级 | Y 范围 | 高度 | 圣山 |
  |---|------|--------|------|------|
  | 1 | 矿场/坍塌矿坑 | Y=48~-48 | 96 | HM1 层底 16 |
  | 2 | 煤矿矿坑 | Y=-48~-144 | 96 | HM2 层底 16 |
  | 3 | 雪洞 | Y=-144~-272 | 128 | HM3 层底 16 |
  | 4 | 席西基地 | Y=-272~-368 | 96 | HM4 层底 16 |
  | 5 | 地下丛林 | Y=-368~-496 | 128 | HM5 层底 16 |
  | 6 | 避难所 | Y=-496~-624 | 128 | HM6 层底 16 |
  | 7 | 艺之神殿 | Y=-624~-816 | 192 | — |
  | — | 实验室 | Y=-832~-880 | 48 | 圣山砖隔开 Y=-816~-832 (16) |

  - 实验室是艺之神殿底层的建筑，以圣山砖水平隔板分离
  - **主地下 7 层总高: 96+96+128+96+128+128+192 = 864 格** → 天空七层/地狱七层以此为基准

  **🌋 过渡层 — Y=-880~-944**

  | 层级 | Y 范围 | 高度 | 说明 |
  |------|--------|------|------|
  | 岩浆层 | Y=-880~-912 | 32 | 岩浆海过渡 |
  | 致密岩石 | Y=-912~-944 | 32 | 类似基岩/圣山砖，极难破坏 |

  ---

  **🔥 地狱段 (Hell) — Y=-944~-2048**（总高 1104；每层复用下界生成逻辑）

  | # | 层级 | Y 范围 | 高度 | 说明 |
  |---|------|--------|------|------|
  | — | 地狱顶层 / 血肉地狱 | Y=-944~-1004 | ~60 ⚡ | 血肉主题，地狱入口 |
  | — | 空置 | Y=-1004~-1064 | ~60 | 稀有法术商店 |
  | 1 | 地狱第 1 层 | Y=-1064~-1160 | 96 | ↔ 矿场 |
  | 2 | 地狱第 2 层 | Y=-1160~-1256 | 96 | ↔ 煤矿 |
  | 3 | 地狱第 3 层 | Y=-1256~-1384 | 128 | ↔ 雪洞 |
  | 4 | 地狱第 4 层 | Y=-1384~-1480 | 96 | ↔ 席西基地 |
  | 5 | 地狱第 5 层 | Y=-1480~-1608 | 128 | ↔ 地下丛林 |
  | 6 | 地狱第 6 层 | Y=-1608~-1736 | 128 | ↔ 避难所 |
  | 7 | 地狱第 7 层 | Y=-1736~-1928 | 192 | ↔ 艺之神殿 |
  | — | 空置 | Y=-1928~-1988 | ~60 | 暗月 (Dark Moon) |
  | — | 地狱底层 | Y=-1988~-2048 | ~60 ⚡ | 特征类似地狱顶层 |

  - 地狱七层总高与主地下相同 = **864 格**
  - ⚡ = 高度可伸缩，优先调整项

  **☁️ 空置区 — Y=128~478**（~350 格，缩短自原 1024 格）
  - 需强力浮空/飞行才能穿越；其中有部分重要浮空岛（世界树顶、成就石柱等）

  **🌙 天穹段 (Celestial) — Y=478~2048**（总高 1562；生成方式: 团块浮岛/云朵）

  | # | 层级 | Y 范围 | 高度 | 说明 |
  |---|------|--------|------|------|
  | — | 天空一层 | Y=478~706 | ~228 ⚡ | 带有地狱特征，天空段入口 |
  | — | 空置 | Y=706~806 | ~100 | 层间过渡 |
  | 1 | 天空第 1 层 | Y=806~902 | 96 | ↔ 矿场 |
  | 2 | 天空第 2 层 | Y=902~998 | 96 | ↔ 煤矿 |
  | 3 | 天空第 3 层 | Y=998~1126 | 128 | ↔ 雪洞 |
  | 4 | 天空第 4 层 | Y=1126~1222 | 96 | ↔ 席西基地 |
  | 5 | 天空第 5 层 | Y=1222~1350 | 128 | ↔ 地下丛林 |
  | 6 | 天空第 6 层 | Y=1350~1478 | 128 | ↔ 避难所 |
  | 7 | 天空第 7 层 | Y=1478~1670 | 192 | ↔ 艺之神殿 |
  | — | 空置 | Y=1670~1820 | ~150 | 奶酪月 + 浮空岛商店 |
  | — | 天空顶层 | Y=1820~2048 | ~228 ⚡ | 特征类似天空一层 |

  - 天空七层总高与主地下相同 = **864 格**
  - ⚡ = 高度可伸缩，优先调整项

  ---

  **伸缩预算说明**:
  - 天空: 1562 (可用) − 864 (七层) − 350 (浮岛空置) − 100 (小空置) − 150 (奶酪月) = **98 格余量** → 天空一层 + 顶层各分 ~49，实际为 228/228
  - 地狱: 1104 (可用) − 864 (七层) = **240 格余量** → 顶层/底层/两空置区四等分各 ~60
  - 若后续加高某层，优先从天空顶层/地狱底层扣减，其次压缩空置区
- [ ] **4.1.5 层间硬边界**
  - 每层之间用不可破坏方块（自定义圣殿砖/基岩级硬度）作为水平隔板
  - 神圣之山处硬边界打开，形成自然的下行通道
  - 玩家也可用法术（黑洞、挖掘法术）突破硬边界，自由选择路径
- [ ] **4.1.6 光照系统**
  - 地表 (Y=64~128): 正常天空光照
  - 空置区 (Y=128~478): 天空光逐渐衰减
  - 天空段 (Y>478): 无自然天空光，各层浮岛自带光源（荧光云块、魔法灯等），奶酪月有独特光照
  - 矿场~席西基地 (Y=48~-368): 天空光逐渐衰减，洞穴光源为主
  - 地下丛林以下 (Y<-368): 完全人造光源（火把、法术光亮、荧光材料、Hiisi 工业照明）
  - 神圣之山内部: 永恒魔法灯
  - 地狱段 (Y<-944): 熔岩自发光为主，昏暗红色基调
  - 暗月 (Y≈-1928~-1988): 极暗，仅特殊发光方块可见
- [ ] **4.1.7 世界边界**
  - X/Z 方向: Minecraft 自然无界（与原版一致），不设尽头墙
  - Y 方向: 顶部 2048、底部 -2048（4096 格总高）
  - 不设平行世界，利用 X/Z 无限扩展放置三条水平路径及秘密

- [ ] **4.1.8 水平三路结构** — 地表四大群系各对应一条向下路径

  ```
  落雪荒原 (雪原)     森林 (原点)       沙漠         湖泊
  Snowy Wasteland     Forest (X≈0,Z≈0)  Desert       Lake
       │                  │                │            │
  冰封峡谷            主地下 8 层       沙洞/金字塔    水洞/深渊湖
  贯穿全深度           神圣之山×6       部分深度      独立水下路径
       │                  │                │            │
  冻结避难所×2         BOSS 竞技场      沙漠神殿      湖底神殿
  ```

  **主线 — 森林 (Forest)**:
  - 原点 (0,0) 必定为森林，玩家进入即踏上主线
  - 正下方 = 主地下 8 层完整序列 + 6 座神圣之山
  - 森林地表有天然下行的洞穴入口引导玩家向下

  **西线 — 落雪荒原 (Snowy Wasteland)**:
  - 每个种子随机生成于森林以西（距离由种子决定）
  - 地表: 常年暴风雪，低能见度
  - 地下: 冰封峡谷 (Frozen Canyon)，与主路径平行贯穿全深度（Y=48~-608）
  - 终点: 冻结避难所 (Frozen Vault)，2 层厚（Y=-336~-224）
  - 特点: 冰冻变体敌人、冰封宝珠、独有冰系法术

  **东线 — 沙漠 (Desert)**:
  - 每个种子随机生成于森林以东
  - 地表: 高温少雨
  - 地下: 沙洞网络 + 金字塔，部分深度（Y=48~-320）
  - 标志: 金字塔结构
  - 特点: 沙漠专属敌人、隐藏房间、沙漠法术

  **特殊 — 湖泊 (Lake)**:
  - 随机分布于地表，可能与其他群系相邻
  - 地下: 水洞、深渊湖、湖中雕像
  - 独立的水下探索路径，不完全遵循层状结构

  **三路交汇**:
  - 神圣之山有水平通道连接相邻路径（森林↔雪原、森林↔沙漠）
  - BOSS 竞技场层所有路径汇聚

### 4.2 生物群系 (~150个)
- [ ] **4.2.1 主路径群系 (Main Path)** — 森林下方，从地表直通实验室
  - forest: 森林地面（原点强制，最小 2000×2000）
  - coalmine: 煤矿(+alt变体)
  - snowcave: 雪洞(+tunnel变体)
  - vault: 避难所(+entrance变体)
  - laboratory: 实验室
  - temple_wall: 圣殿墙(+ending变体)
  - lake: 湖泊（地表中央）
- [ ] **4.2.2 神圣之山 (Holy Mountain)** — 每层交界处，同时连接三条路径
  - mountain_hall_1~6: 神圣之山大殿（对应 6 个主地下层交界）
  - mountain_left/right: 左右分叉通道（通往东西支线）
  - mountain_center: 中央区域
  - mountain_top: 顶部
  - mountain_floating_island: 浮空岛
  - mountain_tree: 世界树
- [ ] **4.2.3 西线 — 冰封支路 (Frozen Path)** — 落雪荒原下方
  - snowy_wasteland: 落雪荒原（地表，暴风雪天气）
  - frozen_canyon: 冰封峡谷（贯穿 Y=48~-608，对应主路径每层有冰冻变体）
  - frozen_vault: 冻结避难所（2层厚，Y=-336~-224，替代标准避难所）
  - snowcastle: 雪城(+cavern/hourglass_chamber)
  - winter: 冬季地面过渡区
  - winter_caves: 冬季洞穴
- [ ] **4.2.4 东线 — 沙漠支路 (Desert Path)** — 沙漠下方
  - desert: 沙漠地面
  - sandcave: 沙洞（贯穿 Y=48~-320）
  - pyramid: 金字塔(+entrance/hallway/left/right/top)
  - sandroom: 沙室
  - desert_temple: 沙漠神殿（替代部分神圣之山功能）
  - excavationsite: 挖掘现场(+cube_chamber)
- [ ] **4.2.5 共通/跨路径区域**
  - fungicave: 真菌洞穴（三路均可能出现）
  - fungiforest: 真菌森林
- [ ] **4.2.6 液体/湖泊区域**
  - **巨湖 (Great Lake)**: 映射自主世界海洋群系，地表水体 + 底部贯穿至 Y=-880（实验室深度），是垂直跨度最大的天然结构
  - lake: 普通湖泊
  - lake_deep: 深湖
  - lake_blood: 血湖（地狱段附近的血液湖泊）
  - lake_statue: 湖中雕像（深渊湖底的特殊结构）
  - lava: 岩浆区
  - lavalake/lavalake_pit/lavalake_racing: 岩浆湖
  - watercave: 水洞（地下被水淹没的洞穴）
  - liquidcave: 液体洞
- [ ] **4.2.7 特殊/隐藏区域**
  - rainforest/rainforest_dark/rainforest_open: 雨林
  - alchemist_secret: 炼金术士密室
  - ghost_secret: 幽灵密室
  - essenceroom/essenceroom_air/alc/hell: 精华室
  - robobase/roboroom: 机器基地
  - meat/meatroom: 血肉区域
  - gold: 黄金房间
  - shop_room: 商店房
  - moon_room: 月亮室
  - secret_altar: 秘密祭坛
  - secret_lab: 秘密实验室
  - dragoncave: 龙穴
  - crypt: 墓穴
  - friend_1~6: 朋友房间
  - boss_arena/boss_arena_top: BOSS竞技场
  - tower/*: 塔楼系列
  - ending_placeholder: 结局占位区
  - the_end: 终点
  - the_sky: 天空
- [ ] **4.2.8 天穹区域 (Sky/Celestial)** — Y>1408
  - cloud_temple: 云殿（天空入口）
  - sky_1~8: 天空 8 层浮空岛屿群
  - cheese_moon: 奶酪月（终局天空）
  - sky_crystal: 天晶矿脉
  - floating_island: 浮空岛群系
- [ ] **4.2.9 地狱区域 (Hell)** — Y<-720
  - hell_1~8: 地狱 8 层（渐深的熔岩地狱）
  - hell_lava_ocean: 熔岩海
  - hell_temple: 地狱神殿
  - dark_moon: 暗月（最深处的终极秘密）

### 4.3 结构生成 — 地表地标与地下结构

#### 4.3.1 森林 (Forest) — 起始区域 (X≈0, Z≈0)
- [ ] **世界树 (Giant Tree)** — 参天巨树，地标级可见度
  - 树干内部中空，有盘旋阶梯上行
  - 树内藏有**康特勒琴 (Kantele)** — Noita 原版的芬兰竖琴，可弹奏
  - 树顶有**成就石柱 (Achievement Pillar)** — 展示已解锁成就
  - 树顶**留声机 (Phonograph)** — 播放收集到的音乐
- [ ] **神圣之山入口** — 森林地面自然形成的下行洞穴
- [ ] **废弃小屋 (Abandoned Hut)** — 散落的初始补给点
- [ ] **初始法杖祭坛** — 玩家获得第一根法杖的地方

#### 4.3.2 雪山/落雪荒原 (Snowy Wasteland)
- [ ] **雪山祭坛 (Snow Mountain Altar)** — 高山顶部仪式地点
- [ ] **世界树** — 同森林的巨大世界树（可有多棵）
- [ ] **小池塘 (Small Pond)** — 底部有一台留声机
- [ ] **邪王真眼塔 (Evil Eye Tower)** — 塔状结构，顶端放置邪恶之眼（Evil Eye）
- [ ] **桥 (Bridge)** — 跨越峡谷的大型桥梁
- [ ] **冻结避难所 (Frozen Vault)** — 位于桥的正下方，西线的地下堡垒
- [ ] **冰封峡谷 (Frozen Canyon)** — 从冻结避难所向外延伸，贯穿落雪荒原地下全深度
- [ ] **精粹吞噬者 (Essence Eater)** — 落雪荒原专属，可吞噬精粹的实体结构
- [ ] **留声机 (Phonograph)** — 落雪荒原左侧（西侧）边缘

#### 4.3.3 沙漠 (Desert)
- [ ] **龙骨 (Dragon Bones)** — 巨型龙骨架遗骸，沙漠地标
- [ ] **金字塔 (Pyramid)** — 大型金字塔结构（+entrance/hallway/left/right/top）
- [ ] **砂之洞穴 (Sand Cave)** — 位于金字塔正下方，贯穿至地下深层
- [ ] **沙漠峡谷 (Desert Canyon)** — 从金字塔区域延伸至沙漠其余部分下方
- [ ] **天平 (Scale/Balance)** — 隐藏机关结构，穿过留声机位置可找到
- [ ] **精粹吞噬者 (Essence Eater)** — 沙漠专属
- [ ] **留声机 (Phonograph)** — 位于沙漠精粹吞噬者右侧

#### 4.3.4 湖泊 (Lake)
- [ ] **湖边小屋 (Lakeside Hut)** — 湖岸上的小屋，可能有 NPC 或补给
- [ ] **湖心岛 (Lake Island)** — 湖中央岛屿，内部隐藏**火之精粹 (Fire Essence)**
- [ ] **湖底神殿 (Lakebed Temple)** — 巨湖深水下的结构
- [ ] **深渊入口** — 从湖底通向深层地下（巨湖从地表贯穿至 Y=-608）

#### 4.3.5 神圣之山 (Holy Mountain) — 全路径共有，每层交界
- [ ] 天赋祭坛 (3选1)
- [ ] 法杖编辑台
- [ ] **商店方块 (Shop Block)** — 圣山内多个，每个只出售一件物品
  - **常态渲染**: 方块表面如物品展示框般渲染待售物品（法术图标或法杖模型），下方显示价格数字。无 GUI，信息直接可见。
  - **空手右键**: 直接尝试购买。检查袋子 `money >= price` → 扣钱 → 待售物以掉落物实体形式弹出。失败则提示金钱不足。
  - **Shift+右键**: 打开详情 GUI
    - 若卖法术: 显示法术图标、名称、描述、类型、法力消耗、伤害、散布等全部数值
    - 若卖法杖: 显示法杖 3D 模型（可旋转）、各参数（法力/充能/延迟/散布/槽位/洗牌）、已装载法术列表
  - 购买成功后方块变为已售状态（变暗/空），神圣之山刷新时重置
- [ ] 生命回复
- [ ] 通向下一层的自然下行通道（替代传送门，保持物理连续性）
- [ ] 圣殿砖不可破坏，但入口/出口通道始终开放
- [ ] 圣殿坍塌机制：玩家在殿内攻击会触发圣殿"坍塌"，激活守卫（参考 Noita 原版）
- [ ] 水平通道连接相邻路径（森林↔雪原、森林↔沙漠）

#### 4.3.6 其他地下结构
- [ ] **金字塔结构** — 沙漠中的大型金字塔（已在 4.3.3）
- [ ] **雪城结构 (Snow Castle)** — 雪地中的城堡 (+cavern/hourglass_chamber)
- [ ] **高科技基地 (Hiisi Base)** — 人工军事基地结构群
- [ ] **BOSS 竞技场** — 各 BOSS 的专属战斗场地
- [ ] **精华房间 (Essence Rooms)** — 火/水/土/气四元素精华房
- [ ] **蘑菇/秘密房间** — 随机生成的隐藏房间（真菌洞穴、秘密实验室等）
- [ ] **塔楼系列 (Tower)** — 多层塔楼结构

#### 4.3.7 留声机系统 (Phonograph System)
- [ ] 留声机为可交互方块，散布于世界各地（森林树顶、沙漠、雪原、小池塘底等）
- [ ] 收集留声机可解锁背景音乐曲目
- [ ] 留声机位置固定（种子决定），鼓励探索

### 4.4 世界特性
- [ ] **4.4.1 世界种子系统** — 可复现的世界生成
- [ ] **4.4.2 NG+ 系统** — New Game Plus (newgame_plus.lua)
  - 完成游戏后重开，敌人更强，世界布局变化
- [ ] **4.4.3 噩梦模式** — 更难的预设种子
- [ ] **4.4.4 每日挑战** — Daily Run 模式

### 4.5 各层方块调色板 (Layer Block Palettes) — 填充世界的自定义方块
每一层需要专属方块来营造视觉和氛围差异化。以下按层列出需注册的方块。

- [ ] **4.5.1 神圣之山 (Holy Mountain)** — 每层交界
  - 圣殿砖 (Temple Brick) — 不可破坏/极高硬度，构成圣殿主体
  - 苔藓圣殿砖 (Mossy Temple Brick) — 老旧变体
  - 圣殿符文砖 (Rune Temple Brick) — 发光符文雕刻
  - 魔法灯 (Magic Lamp) — 永恒光源方块
  - 天赋祭坛 (Perk Altar) — 交互方块
  - 法杖编辑台 (Wand Editor) — 交互方块
  - 圣殿石板 (Temple Slab) — 半砖/楼梯变体
  - 生命回复光环块 (Healing Aura Block) — 站立时回血

- [ ] **4.5.2 煤矿 (Coalmine)** — Y=-32~48
  - 煤矿石 (Coalmine Ore) — 高密度煤矿脉（比原版煤矿产出更多）
  - 矿道木板 (Mineshaft Planks) — 腐朽木质支撑梁
  - 矿道栅栏 (Mineshaft Fence) — 木质支撑柱
  - 暗色石材 (Dark Stone) — 煤矿层主体岩石
  - 碎煤堆 (Coal Rubble) — 可掉落煤炭的装饰方块
  - 矿工火把 (Miner's Torch) — 少量自然光源

- [ ] **4.5.3 雪洞 (Snowy Depths)** — Y=-128~-48
  - 冻土 (Frozen Soil) — 蓝色调冻土，雪层主体
  - 冻岩 (Frozen Stone) — 带冰纹的石头
  - 蓝冰 (Blue Ice) — 来自原版的密实冰块
  - 雪堆 (Snow Pile) — 可陷入的软雪
  - 冰锥 (Icicle) — 天花板上悬挂，触碰掉落造成伤害

- [ ] **4.5.4 高科技基地 (Hiisi Base)** — Y=-224~-144
  - 钢板 (Steel Block) — 金属墙体，构成基地主体
  - 锈蚀钢板 (Rusted Steel) — 破损变体
  - 铆接钢板 (Riveted Steel Plate) — 细节变体
  - 混凝土 (Concrete) — 灰白色工业地面
  - 金属格栅 (Metal Grate) — 半透明地板/天花板
  - 工业管道 (Industrial Pipe) — 装饰性管道
  - 工业灯 (Industrial Light) — 闪烁的荧光灯光源
  - 控制面板 (Control Panel) — 装饰交互方块
  - 钢化玻璃 (Reinforced Glass) — 高硬度玻璃

- [ ] **4.5.5 地下丛林 (Underground Jungle)** — Y=-320~-240
  - 真菌土 (Fungal Soil) — 菌丝土
  - 发荧光菌 (Glowing Fungus) — 自然光源
  - 巨型蘑菇块 (Giant Mushroom Block) — 结构方块
  - 丛林木 (Jungle Wood) — 地下变种的木材
  - 藤蔓 (Jungle Vine) — 可攀爬

- [ ] **4.5.6 避难所 (The Vault)** — Y=-416~-336
  - 古砖 (Ancient Brick) — 暗色调砖块
  - 裂古砖 (Cracked Ancient Brick)
  - 避难所铁门 (Vault Door) — 重型铁门
  - 金属加固砖 (Metal-Reinforced Brick)
  - 腐化砖 (Corroded Brick) — 被污染变体
  - 避难所火把 (Vault Torch) — 昏暗光源

- [ ] **4.5.7 冻结避难所 (Frozen Vault)** — 西线，Y=-336~-224
  - 冰封古砖 (Frozen Ancient Brick) — 避难所砖 + 冰纹
  - 冻裂砖 (Frost-Cracked Brick)
  - 冰封铁门 (Frozen Iron Door)

- [ ] **4.5.8 圣殿 (Temple of the Art)** — Y=-512~-432
  - 圣殿石 (Temple Stone) — 暖色调雕刻石
  - 符文圣殿石 (Rune Temple Stone) — 发光的符文
  - 圣殿柱 (Temple Pillar) — 装饰柱
  - 魔法结界块 (Magic Barrier Block) — 半透明不可通过

- [ ] **4.5.9 实验室 (Laboratory)** — Y=-832~-880
  - 实验室地砖 (Lab Tile) — 白色/灰色陶瓷砖
  - 实验室墙板 (Lab Panel) — 无菌金属墙板
  - 实验室玻璃 (Lab Glass) — 强化玻璃
  - 实验设备 (Lab Equipment) — 装饰功能方块
  - 传送平台 (Teleport Platform) — 实验性传送方块

- [ ] **4.5.10 岩浆与致密岩石过渡层** — Y=-880~-928
  - 岩浆块 (Magma Block) — 32 格岩浆海过渡
  - 致密岩石 (Dense Stone) — 32 格，类似基岩/圣山砖硬度

- [ ] **4.5.11 地狱 (Hell)** — Y=-944~-2048
  - 地狱岩 (Hellstone) — 地狱主体岩石
  - 硫磺块 (Brimstone Block) — 黄色硫磺沉积
  - 熔岩砖 (Lava Brick) — 耐火砖
  - 暗焰石 (Dark Flame Stone) — 永久燃烧的火焰方块（不蔓延）
  - 地狱铁栅 (Hell Bars) — 暗色铁栅

- [ ] **4.5.12 天穹 (Celestial/Sky)** — Y=478~2048
  - 云块 (Cloud Block) — 可踩踏半透明方块
  - 浮空石 (Floatstone) — 浮空岛主体
  - 天晶 (Sky Crystal) — 发光晶体
  - 奶酪月岩 (Cheese Moon Rock) — 黄色多孔方块（如海绵状）

- [ ] **4.5.13 共通方块**
  - 各层边界的**不可破坏隔板**（圣殿砖级硬度）
  - 各层专属的**矿石变体**（法术金属矿、魔晶矿等）
  - **液体源方块**（用于生成湖泊/熔岩海的静态水源/熔岩源）

---

## 五、炼金/材料系统 (Alchemy & Materials)

**Noita 原作**: 基于像素的材料模拟 (固体/液体/气体/火焰)
**NoitaCraft 现有**: 使用原版Minecraft方块系统，Material Spell基础

### 5.1 材料注册
- [ ] **5.1.1 材料分类系统**
  - [fire] 火焰类: fire, 自定义火焰行为
  - [static] 静态类: rock, coal, iron, steel, templebrick, brick, wood, ice, etc.
  - [sand] 沙/粉末类: sand, coal_powder, gunpowder, gold, soil, snow, salt, etc.
  - [liquid] 液体类: water, oil, blood, acid, lava, poison, slime, alcohol, etc.
  - [gas] 气体类: smoke, steam, toxic_gas, flammable_gas, etc.
  - [box2d] 物理实体: 木板、压力板、圣殿门等
- [ ] **5.1.2 材料标签系统**
  - [acid] 酸性: 腐蚀其他材料
  - [lava] 岩浆: 点燃可燃物
  - [slime] 黏液: 减速效果
  - [plant] 植物: 可燃
  - [corrodible] 可腐蚀: 被酸破坏
  - [meltable] 可熔: 受热变为熔融态
  - [molten] 熔融: 冷却变为固体
  - [soluble] 可溶解: 溶于水
  - [evaporable] 可蒸发: 受热变气体
  - [frozen] 冻结: 冷却变冰
  - [radioactive] 放射性: 造成辐射伤害
  - [grows_grass] 长草: 上方可生成植物
  - [NO_FUNGAL_SHIFT] 不可真菌转化

### 5.2 材料交互
- [ ] **5.2.1 液体混合系统**
  - 液体 A + 液体 B → 新材料 C (如 water + lava = stone)
  - 接触化学反应表 (基于 Noita 的 materials.xml)
- [ ] **5.2.2 温度系统**
  - 火焰传播 (可燃材料)
  - 熔融/凝固
  - 蒸发/凝结
  - 冻结/解冻
- [ ] **5.2.3 状态效果**
  - ON_FIRE: 站立于火焰上
  - WET: 被水浸湿(防火)
  - OILED: 被油浸湿(可燃+滑)
  - BLOODY: 血腥(滑)
  - SLIMY: 黏液(减速)
  - RADIOACTIVE: 辐射(持续伤害)
  - POISONED: 中毒(持续伤害)
- [ ] **5.2.4 真菌转化 (Fungal Shift)** — 将一种材料全局转化为另一种
  - 吃掉真菌触发
  - 三角转化(3种材料循环)
  - 需记录全局转换状态(persistent_flags.lua)

### 5.3 药水系统
- [ ] **5.3.1 药水物品 (Potions)**
  - 药水瓶实体: potion.lua, potion_aggressive.lua, potion_water.lua
  - 空瓶 + 液体材料 = 材料药水
  - 投掷药水: potion_glass_break.lua(破碎释放液体)
  - 药水效果: potion_effect.lua
  - 随机材料药水: potion_random_material.lua
  - 起始药水: potion_starting.lua(3种随机)
  - 秘密药水: potion_secret.lua
  - 药水拟态怪: potion_mimic.lua
- [ ] **5.3.2 药水存储**
  - EXTRA_POTION_CAPACITY 天赋: 增加单个药水容量
  - EXTRA_POTION_SLOT 天赋: 增加药水槽位

---

## 六、物品系统 (Item System)

**Noita 原作**: 多种可拾取物品
**NoitaCraft 现有**: 法术物品已有，无其他

### 6.1 法术相关物品
- [ ] **6.1.1 法术球 (Spell Ball)** — 可拾取的法术物品 (商店/地上)
- [ ] **6.1.2 法术刷新器 (Spell Refresher)** — 重置所有法术使用次数 (spell_refresh.lua)
- [ ] **6.1.3 魔盒 (Utility Box)** — 随机物品 (utility_box.lua)
- [ ] **6.1.4 随机卡片 (Random Card)** — 随机生成法术卡片 (make_random_card.lua)
- [ ] **6.1.5 骰子 (Die)** — 随机效果骰子 (die_roll.lua, die_status.lua)

### 6.2 生命/治疗物品
- [ ] **6.2.1 红心 (Heart)** — +25HP (heart.lua)
- [ ] **6.2.2 大红心 (Better Heart)** — +50HP (heart_better.lua)
- [ ] **6.2.3 邪恶之心 (Evil Heart)** — 掉血换效果 (heart_evil.lua)
- [ ] **6.2.4 全恢复之心 (Full HP Heart)** — 完全恢复 (heart_fullhp.lua)
- [ ] **6.2.5 圣殿全恢复之心** — 圣殿专属 (heart_fullhp_temple.lua)
- [ ] **6.2.6 医疗包 (Medkit)** — 持续回血 (medkit.lua)
- [ ] **6.2.7 月亮 (Moon)** — 特殊物品 (moon.lua)

### 6.3 经济系统 — 炼金术士袋 (Alchemist's Bag)

**核心设计**: 不复用 Noita 的专有金币实体，而是直接使用原版金粒/金锭/金块作为货币载体。所有经济操作通过一个专用物品——**炼金术士袋**——统一管理。

- [ ] **6.3.1 炼金术士袋 (Alchemist's Bag)** — 核心货币容器
  - 合成配方: **金粒 + 皮革** → 炼金术士袋
  - **不存储物品**: 袋子没有传统物品槽，只存储数值——当前金钱数 (money) 和已收集魔球列表 (orbs)
  - **自动吸金**: 手持袋子时，捡起的金粒/金锭/金块被自动销毁，转换为对应金钱：
    | 原版金物品 | 价值 | 备注 |
    |-----------|------|------|
    | 金粒 (Gold Nugget) | 10 | 基础货币单位 |
    | 金锭 (Gold Ingot) | 90 | = 9×10 |
    | 金块 (Gold Block) | 810 | = 81×10 = 9×90 |
  - **右键交互**: 从袋子中提取一组金块/金锭/金粒（优先级：块 > 锭 > 粒，按玩家所选）
  - **Shift+右键**: 打开魔球查看界面（已收集的魔球列表，不可取出）
  - **Tooltip 显示**: 鼠标悬停时直接显示当前金钱数和已收集魔球数（无需打开 GUI）
  - **交易**: 空手右键商店方块即完成购买——扣袋中金钱 → 物品以掉落物实体弹出。交易失败仅提示，无任何 GUI 弹出。
  - **自动采集金质方块**: 手持袋子接触金块/金雕像方块时，无需挖掘，方块自动被吸入袋子（金块→+810，金雕像→+20000），方块位置变为空气。仅在手持袋子时生效，防止误触

- [ ] **6.3.2 高价值物品 (Simplified Enemy Drops)** — 仅作掉落物，不可提取
  - **一袋金块 (Bag of Gold Blocks)**: 价值 7290（= 9×810），敌人/宝箱掉落
  - **金雕像 (Gold Statue)**: 价值 20000，稀有敌人/BOSS 掉落
  - 以上物品**只有兑换价值**——拾取时自动吸入袋子增加金钱数，无法从袋子中取出为实体物品
  - 作用: 简化高价值敌人的掉落物，避免掉落几十个金粒的实体性能问题

- [ ] **6.3.3 金球 (Gold Orb)** — Noita 原作中的特殊金币
  - gold_orb.lua, gold_orb_greed.lua
  - 金球为独立物品（非原版金质），有特殊视觉效果
  - 拾取时吸入袋子，增加大量金钱
  - 贪婪金球 (Greed Orb) 价值更高

- [ ] **6.3.4 天赋联动**
  - **EXTRA_MONEY**: 袋子吸入金钱时 ×2（金粒 10 → 20，以此类推）
  - **EXTRA_MONEY_TRICK_KILL**: 技巧击杀掉落金钱 ×2
  - **GOLD_IS_FOREVER**: 金币永不消失机制
    - 获得天赋后，系统开始追踪一个**累计损失值 (lostMoney)**，受每次金质物品因超时消失而累加
    - 当地面上的一堆金质物品（金粒/金锭/金块/金球）即将因 5 分钟超时自然消失时：
      1. 计算这堆金的总价值 `pileValue`（金粒×10 + 金锭×90 + 金块×810 + ...）
      2. `availableValue = lostMoney + pileValue`
      3. 若 `availableValue >= 金块价值(810)`：在消失位置原地生成一个**金块 (Gold Block)** 实体/方块，`lostMoney = availableValue - 810`
      4. 若 `availableValue >= 金雕像价值(20000)`：优先生成**金雕像 (Gold Statue)**，`lostMoney = availableValue - 20000`
      5. 否则：金质物品正常消失，`lostMoney += pileValue`（积累到下次够了再生成）
    - 结果: 金质物品永远不会"真正损失"——它们被自动合并为永久存在的金块/金雕像散落在世界中
    - 金块/金雕像不会再次超时消失（作为方块存在或受天赋保护），玩家随时可回来拾取
  - **TRICK_BLOOD_MONEY**: 暴击击杀额外掉落金粒
  - **EXPLODING_GOLD**: 击杀时额外召唤金币爆炸（金粒散落，可堆叠到 6 层）
  - **GOLD_ATTRACTION**: 扩大金粒自动吸入范围

### 6.4 宝珠系统 (Orb System)
- [ ] **6.4.1 宝珠 (Orbs of True Knowledge)**
  - orb_init.lua: 宝珠初始化
  - orb_pickup.lua: 宝珠拾取(+25HP, 解锁法术)
  - 11个宝珠分布在世界各处
  - 宝珠收集影响结局
  - 宝珠BOSS战: orb_boss_scream.lua

### 6.5 特殊物品
- [ ] **6.5.1 晶体/符文**
  - 水晶: crystal_physics.xml 系列
  - 血晶: bloodcrystal_physics.xml
  - 天晶: skycrystal_physics.xml
  - 符文石: runestones/ 目录
  - 水之石/熔岩之石/便便石: waterstone.lua, stonestone.lua, poopstone.lua
- [ ] **6.5.2 特殊物品**
  - 邪恶之眼: evil_eye_beam.lua, evil_eye_state.lua
  - 光束石: beamstone_kick.lua
  - 安全庇护所: safe_haven_spawn.lua, safe_haven_throw.lua
  - 保护斗篷: protection_cape.lua
- [ ] **6.5.3 蛋**
  - 蛋孵化: egg_hatch.lua
  - 朋友蛋: friend_*.xml

### 6.6 宝箱
- [ ] **6.6.1 宝箱系统**
  - 随机宝箱: chest_random.lua
  - 超级随机宝箱: chest_random_super.lua
  - 腿宝箱: chest_leggy.lua (会走路的宝箱)
  - 宝箱拟态怪: chest_mimic.xml

---

## 七、敌人系统 (Enemy System)

**Noita 原作**: 100+种敌人
**NoitaCraft 现有**: 无自定义实体

### 7.1 基础敌人

#### 7.1.1 史莱姆系
- [ ] blob (普通史莱姆)
- [ ] miniblob (小史莱姆)
- [ ] slimeshooter/slimeshooter_nontoxic/slimeshooter_weak (射击史莱姆)
- [ ] slimespirit (史莱姆之灵)

#### 7.1.2 僵尸系
- [ ] zombie/zombie_weak (僵尸)
- [ ] bigzombie/bigzombiehead/bigzombietorso (大僵尸)

#### 7.1.3 骷髅系
- [ ] skullfly (骷髅苍蝇)
- [ ] skullrat (骷髅鼠)
- [ ] fireskull/fireskull_weak (火骷髅)
- [ ] iceskull (冰骷髅)
- [ ] thunderskull (雷骷髅)

#### 7.1.4 虫系
- [ ] maggot (蛆虫)
- [ ] maggot_tiny (小蛆虫系列)
- [ ] firebug/bigfirebug (火虫)
- [ ] meatmaggot (肉蛆)

#### 7.1.5 蜘蛛系
- [ ] longleg (长腿蜘蛛)
- [ ] lukki (卢基蜘蛛系列)

#### 7.1.6 飞行系
- [ ] fly (苍蝇)
- [ ] bat/bigbat (蝙蝠)
- [ ] fish/fish_large (鱼)
- [ ] eel (鳗鱼)
- [ ] duck (鸭子)

#### 7.1.7 射击系
- [ ] shotgunner/shotgunner_hell/shotgunner_weak (霰弹枪手)
- [ ] sniper/sniper_hell (狙击手)
- [ ] lasershooter (激光射手)
- [ ] giantshooter/giantshooter_weak (巨型射手)
- [ ] missilecrab (导弹蟹)

### 7.2 法师系
- [ ] firemage/firemage_weak (火法师)
- [ ] icemage (冰法师)
- [ ] thundermage/thundermage_big (雷法师)
- [ ] wizard_dark (暗法师)
- [ ] wizard_hearty (心法师)
- [ ] wizard_homing (追踪法师)
- [ ] wizard_neutral (中立法师)
- [ ] wizard_poly (变形法师)
- [ ] wizard_returner (回返法师)
- [ ] wizard_swapper (交换法师)
- [ ] wizard_tele (传送法师)
- [ ] wizard_twitchy (抽搐法师)
- [ ] wizard_weaken (虚弱法师)
- [ ] shaman (萨满)

### 7.3 机器系 (Hiisi Base)
- [ ] drone/drone_lasership/drone_physics/drone_shield (无人机系列)
- [ ] basebot_hidden/neutralizer/sentry/soldier (基础机器系列)
- [ ] roboguard/roboguard_big (机器守卫)
- [ ] spearbot (矛机器)
- [ ] tank/tank_rocket/tank_super (坦克系列)
- [ ] turret_left/turret_right (炮塔)
- [ ] scavenger_* (拾荒者系列: clusterbomb/glue/grenade/heal/invis/leader/mine/poison/shield/smg)

### 7.4 幽灵系
- [ ] ghost (普通幽灵)
- [ ] darkghost (暗幽灵)
- [ ] phantom_a/phantom_b (幻影A/B)
- [ ] weakspirit (弱魂)
- [ ] confusespirit (混乱之魂)
- [ ] berserkspirit (狂暴之魂)
- [ ] playerghost (玩家幽灵 — 死后留下)
- [ ] wand_ghost/wand_ghost_charmed/wand_ghost_with_sampo (法杖幽灵)

### 7.5 大型敌人
- [ ] giant (巨人)
- [ ] worm/worm_big/worm_end/worm_skull/worm_tiny (蠕虫系列)
- [ ] lurker (潜伏者)
- [ ] tentacler/tentacler_small (触手)
- [ ] spitmonster (吐息怪)
- [ ] flamer (喷火者)
- [ ] ultimate_killer (终极杀手)

### 7.6 BOSS
- [ ] **boss_dragon** (龙) — 地下丛林的龙穴BOSS
- [ ] **boss_alchemist** (炼金术士) — 多个变种
- [ ] **boss_centipede** (蜈蚣) — 煤矿深处
- [ ] **boss_ghost** (幽灵之王) — 圣殿
- [ ] **boss_fish** (鱼王/利维坦) — 深湖
- [ ] **boss_robot** (机器之王) — 机器基地
- [ ] **boss_limbs** (残骸) — 机械残骸BOSS
- [ ] **boss_meat** (肉块) — 血肉区域
- [ ] **boss_pit** (深渊) — 天坑BOSS
- [ ] **boss_sky** (天空) — 天空BOSS
- [ ] **boss_spirit** (之灵) — 灵魂BOSS
- [ ] **boss_wizard** (法师之王) — 法师BOSS
- [ ] **boss_book** (书之BOSS) — 书BOSS
- [ ] **boss_gate** (门之BOSS) — 世界之门BOSS
- [ ] **Kolmisilmä** (最终BOSS) — 实验室BOSS
- [ ] 33 Orb 最终BOSS

### 7.7 朋友/NPC
- [ ] friend (基础朋友)
- [ ] deer/elk (鹿)
- [ ] sheep/sheep_bat/sheep_fly (羊)
- [ ] frog/frog_big (青蛙)
- [ ] bloom (花朵)
- [ ] enlightened_alchemist (开悟炼金术士)

### 7.8 敌人特性系统
- [ ] **7.8.1 敌人AI** — 基于原版Minecraft AI + 自定义行为
- [ ] **7.8.2 敌人天赋** — 敌人可以拥有天赋 (usable_by_enemies=true)
- [ ] **7.8.3 敌人之间关系** — genome_relations.csv (友方/敌对关系网)
- [ ] **7.8.4 受伤机制** — 元素伤害、暴击、击退等
- [ ] **7.8.5 掉落表** — 金币、法术、药水、法杖等
  - **金钱掉落公式**: 敌人掉落金钱数 = 敌人最大生命值（1 HP = 1 钱），不足 10 钱时向上取整到 10
    | 敌人 Max HP | 掉落钱数 | 等价金粒 |
    |------------|---------|---------|
    | 5 | 10 (取整) | 1 金粒 |
    | 10 | 10 | 1 金粒 |
    | 20 | 20 | 2 金粒 |
    | 50 | 50 | 5 金粒 |
    | 100 | 100 | 10 金粒 (= 金锭 + 1 金粒) |
    | 200 | 200 | 22 金粒 (= 2 金锭 + 4 金粒) |
  - 与炼金术士袋交互: 高价值敌人掉落的金钱自动合并为金锭/金块掉落，减少实体数
  - EXTRA_MONEY 天赋触发时 ×2

---

## 八、状态效果系统 (Status Effects)

**Noita 原作**: 30+状态效果
**NoitaCraft 现有**: 无自定义状态效果

### 8.1 基础状态效果
- [ ] **8.1.1 WET** (潮湿) — 防火
- [ ] **8.1.2 OILED** (油腻) — 可燃 + 滑行
- [ ] **8.1.3 BLOODY** (血腥) — 增加暴击率
- [ ] **8.1.4 SLIMY** (黏液) — 减速
- [ ] **8.1.5 RADIOACTIVE** (辐射) — 持续伤害
- [ ] **8.1.6 ALCOHOLIC** (醉酒) — 瞄准偏移 + 伤害减免
- [ ] **8.1.7 POISONED** (中毒) — 持续扣血
- [ ] **8.1.8 TELEPORTATION** (传送) — 间歇随机传送
- [ ] **8.1.9 UNSTABLE_TELEPORTATION** (不稳定传送) — 更频繁传送
- [ ] **8.1.10 HP_REGENERATION** (生命恢复) — 持续回血
- [ ] **8.1.11 POLYMORPH** (变形) — 变成羊
- [ ] **8.1.12 POLYMORPH_RANDOM** (随机变形) — 变成随机生物
- [ ] **8.1.13 POLYMORPH_UNSTABLE** (不稳定变形) — 反复变形
- [ ] **8.1.14 POLYMORPH_CESSATION** (终止变形) — 变为不可移动形态
- [ ] **8.1.15 BERSERK** (狂暴) — 双倍伤害 + 双倍受伤
- [ ] **8.1.16 CHARM** (魅惑) — 敌人不再攻击你
- [ ] **8.1.17 INVISIBILITY** (隐身)
- [ ] **8.1.18 ON_FIRE** (着火)
- [ ] **8.1.19 CONFUSION** (混乱) — 移动方向反转
- [ ] **8.1.20 MOVEMENT_FASTER_2X** (加速)
- [ ] **8.1.21 FASTER_LEVITATION** (快速浮空)
- [ ] **8.1.22 WORM_ATTRACTOR** (蠕虫吸引) — 召唤蠕虫
- [ ] **8.1.23 PROTECTION_ALL** (全防护)
- [ ] **8.1.24 MANA_REGENERATION** (法力恢复)
- [ ] **8.1.25 NIGHTVISION** (夜视)
- [ ] **8.1.26 FOOD_POISONING** (食物中毒)
- [ ] **8.1.27 INGESTION_MOVEMENT_SLOWER** (摄入减速)
- [ ] **8.1.28 INGESTION_DAMAGE** (摄入伤害)
- [ ] **8.1.29 INGESTION_EXPLODING** (摄入爆炸)
- [ ] **8.1.30 INGESTION_FREEZING** (摄入冻结)
- [ ] **8.1.31 INGESTION_ON_FIRE** (摄入火焰)
- [ ] **8.1.32 FARTS** (放屁) — 间歇产生可燃气体
- [ ] **8.1.33 RAINBOW_FARTS** (彩虹屁) — 无害版
- [ ] **8.1.34 CURSE** (诅咒) — 诅咒之云跟随(雨/雷/酸三个阶段)
- [ ] **8.1.35 PROTECTION_POLYMORPH** (变形防护)
- [ ] **8.1.36 WEAKNESS** (虚弱)
- [ ] **8.1.37 TRIP** (幻觉) — 视觉扭曲(3个等级)

### 8.2 状态效果框架
- [ ] **8.2.1 StatusEffect Capability** — 玩家/实体的状态效果数据
- [ ] **8.2.2 StatusEffect 显示** — HUD图标
- [ ] **8.2.3 液体接触触发** — 踏入液体触发对应状态
- [ ] **8.2.4 摄入系统** — 食用材料触发 INGESTION_* 状态
- [ ] **8.2.5 状态效果时间条** — 阈值/持续时间UI

---

## 九、魔法/仪式系统 (Magic & Rituals)

**Noita 原作**: 祭坛、精华、蘑菇转化等

- [ ] **9.1.1 精华系统**
  - 火之精华/水之精华/土之精华/气之精华
  - 精华房间: essenceroom/essenceroom_air/alc/hell
  - 精华破坏/召唤特殊物品
- [ ] **9.1.2 祭坛系统**
  - 月亮祭坛: moon_altar.lua / dark_moon_altar.lua
  - 秘密祭坛: secret_altar.xml
  - 祭坛石板: altar_tablet_magic.lua
  - 空房间: null_room/
- [ ] **9.1.3 真菌转化** — 已在材料系统中提及
- [ ] **9.1.4 天降光束** — beam_from_sky.lua (祭坛触发)
- [ ] **9.1.5 护身符** — amulet.lua
- [ ] **9.1.6 毁灭** — eradicate.lua
- [ ] **9.1.7 贪婪诅咒** — greed_curse/
- [ ] **9.1.8 平台禁用** — platform_disable.lua
- [ ] **9.1.9 塔楼检测** — towercheck.lua
- [ ] **9.1.10 玩家群系检测** — player_biome_check.lua
- [ ] **9.1.11 宝珠连线** — orb_line.lua, orb_map_init.lua

---

## 十、结局系统 (Endings)

**Noita 原作**: 多种结局取决于宝珠收集数和隐藏条件

- [ ] **10.1 标准结局** — 击杀Kolmisilmä (0宝珠)
- [ ] **10.2 11宝珠结局** — 收集所有宝珠后击杀
- [ ] **10.3 33宝珠结局** — NG+收集33宝珠
- [ ] **10.4 和平结局** — 与神明和平
- [ ] **10.5 毒性结局** — 世界转化
- [ ] **10.6 New Game Plus** — 完成结局 → NG+
- [ ] **10.7 结局传送门** — ending_placeholder.xml

---

## 十一、GUI系统

### 11.1 玩家HUD
- [ ] **11.1.1 HP条** — 左上角生命值显示
  - **不修改原版血量**: Minecraft 玩家基础 20HP，全套钻石甲（20护甲+8韧性）有效生命值 = 100，恰好等于 Noita 的 100 HP。无需改动原版血量系统。
- [ ] **11.1.2 法力条** — 当前法杖法力值显示
- [ ] **11.1.3 状态效果图标** — 左下角 (参考 Noita)
- [ ] **11.1.4 当前法杖显示** — 右下角法杖信息(HUD)
- [ ] **11.1.5 天赋列表** — 右侧天赋图标

### 11.2 交互GUI
- [ ] **11.2.1 法杖编辑GUI** — 在神圣之山打开
- [ ] **11.2.2 天赋选择GUI** — 3选1界面
- [ ] **11.2.3 法术书/图鉴** — 查看已解锁的法术
- [ ] **11.2.4 商店详情GUI** — Shift+右键商店方块打开（非购买操作，仅供预览）
  - 法术详情: 图标、名称、描述、类型、法力消耗、伤害、射速、散布、使用次数等数值
  - 法杖详情: 3D 可旋转模型 + 法力/充能/延迟/散布/槽位数/洗牌 + 已装载法术列表
  - 购买仍为空手右键完成（不在此 GUI 内），保持购买流程零 GUI 阻塞
- [ ] **11.2.5 物品栏扩展** — 药水槽位、法杖槽位

### 11.3 按键绑定
- [ ] **11.3.1 按键绑定** — 施法/切换法杖/踢/交互/袋子右键

### 11.4 模组配置文件 (Mod Config) — `noitacraft.toml`
使用 NeoForge 的 `ModConfigSpec` 在 `config/noitacraft.toml` 中提供以下选项。

#### 11.4.1 死亡规则 (Death Rules) — Noita 世界死亡时的物品处理
- [ ] **金钱处理 (moneyOnDeath)**: `DESTROY` / `DROP` / `KEEP`
  - `DESTROY` (默认): 死亡时袋子金钱归零（Noita 原版行为）
  - `DROP`: 死亡时等价金粒掉落在地面
  - `KEEP`: 死亡时保留全部金钱
- [ ] **NoitaCraft 物品处理 (noitacraftItemsOnDeath)**: `DESTROY` / `DROP` / `KEEP`
  - `DESTROY` (默认): 法杖、法术、袋子、药水等 NoitaCraft 专属物品全部销毁
  - `DROP`: 掉落为地面物品
  - `KEEP`: 死亡时保留在物品栏
- [ ] **其他物品处理 (otherItemsOnDeath)**: `DESTROY` / `DROP` / `KEEP`
  - `DROP` (默认): 原版 Minecraft 物品正常掉落
  - `DESTROY`: 全部销毁
  - `KEEP`: 全部保留

#### 11.4.2 难度选项
- [ ] **难度等级 (difficulty)**: `NORMAL` / `NIGHTMARE` / `CUSTOM`
- [ ] **敌人生命倍率 (enemyHealthMultiplier)**: 0.1x ~ 10.0x
- [ ] **敌人伤害倍率 (enemyDamageMultiplier)**: 0.1x ~ 10.0x
- [ ] **法力消耗倍率 (manaCostMultiplier)**: 0.5x ~ 5.0x
- [ ] **天赋重roll费用倍率 (perkRerollCostMultiplier)**: 0.5x ~ 5.0x

#### 11.4.3 世界选项
- [ ] **世界种子 (worldSeed)**: 留空则随机，填写则固定
- [ ] **神圣之山可破坏 (holyMountainBreakable)**: `true` / `false` (默认 false)
- [ ] **圣殿坍塌 (holyMountainCollapse)**: `true` (默认) / `false` — 殿内攻击触发守卫
- [ ] **NG+ 等级 (newGamePlusLevel)**: 0 (初始) ~ 无限

#### 11.4.4 性能选项
- [ ] **最大投射物数 (maxProjectiles)**: 50 ~ 10000 (默认 1000)
- [ ] **粒子效果质量 (particleQuality)**: `LOW` / `MEDIUM` / `HIGH`
- [ ] **液体模拟范围 (liquidSimulationRange)**: 1 ~ 32 chunk (默认 8)
- [ ] **法术特效简化 (simplifiedSpellEffects)**: `true` / `false` (默认 false)

---

## 十二、多人游戏适配 (Multiplayer)

**Noita 是单机游戏，需要为多人模式做适配**

- [ ] **12.1 施法同步** — SpellCasterEngine 的网络同步
- [ ] **12.2 投射物同步** — 自定义投射物实体的网络同步
- [ ] **12.3 天赋同步** — Perk Capability 的网络同步
- [ ] **12.4 世界状态同步** — 宝珠收集、真菌转化等全局状态
- [ ] **12.5 PvP 模式** — 玩家间法术攻击
- [ ] **12.6 合作模式** — 共同探索世界
- [ ] **12.7 神圣之山共享** — 天赋选择、商店的多人逻辑

---

## 十三、性能与优化

- [ ] **13.1 投射物池化** — 大量投射物时的对象池优化
- [ ] **13.2 液体模拟优化** — 限制流体计算范围
- [ ] **13.3 世界生成优化** — 异步生成/预生成
- [ ] **13.4 粒子效果优化** — 限制同屏粒子数量
- [ ] **13.5 LOD系统** — 远距离实体简化
- [ ] **13.6 配置项** — 可配置的性能选项

---

## 十四、资源/资产

### 14.1 纹理
- [ ] **14.1.1 法术图标** — 514个法术的纹理 (从 noita-data 提取重绘)
- [ ] **14.1.2 天赋图标** — 105+个天赋的纹理
- [ ] **14.1.3 物品纹理** — 药水、金币、红心等
- [ ] **14.1.4 法杖纹理** — 多层法杖外观
- [ ] **14.1.5 敌人纹理** — 100+种敌人的纹理
- [ ] **14.1.6 方块/材料纹理** — 各类材料方块
- [ ] **14.1.7 粒子效果纹理** — 火焰、魔法、爆炸等
- [ ] **14.1.8 GUI纹理** — HUD、界面等

### 14.2 音效
- [ ] **14.2.1 法术音效** — 各法术施放/命中音效
- [ ] **14.2.2 环境音效** — 不同群系背景音
- [ ] **14.2.3 BGM** — Noita 原声大碟

### 14.3 模型
- [ ] **14.3.1 敌人模型** — Blockbench 实体模型
- [ ] **14.3.2 BOSS模型** — 大型BOSS模型
- [ ] **14.3.3 投射物模型** — 各类投射物的视觉模型
- [ ] **14.3.4 建筑模型** — 神圣之山、金字塔等结构

### 14.4 语言
- [ ] **14.4.1 英文语言文件** — en_us.json
- [ ] **14.4.2 中文语言文件** — zh_cn.json
- [ ] **14.4.3 法术/天赋/物品/群系名称翻译**

---

## 十五、技术债务/架构

- [ ] **15.1 统一法术类型处理** — 消除 `processOtherSpell()` 中的 `default` 兜底
- [ ] **15.2 SpellData 字段扩展** — 14/16字段已接近极限，考虑分包策略
- [ ] **15.3 测试框架** — 法术组合单元测试
- [ ] **15.4 配置数据驱动** — 法术/天赋/物品从 JSON 加载（而非硬编码）
- [ ] **15.5 API 设计** — 为其他模组提供 Spell API 扩展点
- [ ] **15.6 文档完善** — 每个系统的 .md 文档 (如 multicast.md)
- [ ] **15.7 Debug监视器/调试器** — 可视化施法状态与投射物追踪
  - **用途**: 实时调试法杖施法流程、法术状态变化、投射物生命周期
  - **监视对象 ① — 法杖状态 (Wand)**:
    - 冷却倒计时 (castDelay = N ticks, 精确到0.05s)
    - 充能倒计时 (rechargeTime = N ticks)
    - 当前法力 / 最大法力 (currentMana / manaMax)
    - 每次施法的处理过程: 队列排列顺序 → loadedSpells → 发射 → 蓝耗结算
    - 乱序标记 (shuffle: true/false) 及每次充能后洗牌结果
    - 施法数 / 读法数 / 触发数的实时变化
  - **监视对象 ② — 每个法术 (Spell)**:
    - 法杖槽位索引 (slot index, 0-based)
    - 法术ID + SpellType
    - 当前使用次数 / 最大使用次数 (uses / maxUses)
    - 是否被读取 / 是否被施放 (read? casted?)
    - 修正法术: 修饰数剩余 (remainingApplications) 及其影响的目标
    - 触发法术: 触发类型 (HIT/TIMER/DEATH) + 载荷法术列表
    - Divide By: 当前 divideFactor 乘法叠加值
    - Material: blockId + 剩余次数
  - **监视对象 ③ — 每个投射物 (Projectile)**:
    - 生成位置 (x, y, z) 和生成时间 (world tick)
    - 初始方向 (pitch, yaw) 和速度 (velocity)
    - 每 tick: 当前位置、速度、存活 tick 数
    - 修正修饰列表 (light, homing, crit, speed_up, damage_up...)
    - 载荷法术数量 (HIT/N, TIMER/N, DEATH/N)
    - 消失时: 消失原因 (命中方块 / 命中实体 / 超时 / 死亡触发)，总存活 tick
    - Material类: 携带的方块类型 + 放置目标位置 + 是否放置成功
  - **输出方式**:
    - 方式1: 游戏内 HUD overlay — 右键法杖时在屏幕侧边显示实时状态面板（类似 Noita 的调试 HUD）
    - 方式2: 控制台/日志输出 — 可选 `[NoitaCraft-Debug]` 前缀的结构化日志输出到 `logs/debug.log`
    - 方式3 (可选未来): 外部 WebSocket 面板 — 实时连接到浏览器面板查看
  - **配置开关**:
    - `noitacraft.common.toml` → `debugMode = true/false` (默认 false)
    - `debugHudEnabled = true/false` (默认 true, debugMode=true时生效)
    - `debugLogEnabled = true/false` (默认 false, 详细日志输出)
    - `debugProjectileTrail = true/false` (默认 false, 是否渲染投射物飞行轨迹粒子)
  - **实现要点**:
    - Debug 数据收集通过 `CastContext` 和 `SpellProjectileEntity` 的钩子方法注入
    - 避免在非 debug 模式下产生任何性能开销 (if(DEBUG) 守卫)
    - HUD overlay 使用 Forge overlay 事件 + Minecraft `GuiGraphics` 渲染
    - 投射物追踪通过全局 `Map<UUID, ProjectileDebugInfo>` 维护
    - 配置通过 NeoForge `ModConfigSpec` 定义，`/noitacraft debug` 命令可运行时切换

---

## 实现优先级建议

### 第一阶段 — 核心战斗循环 (当前 ~30%)
1. 完善 SpellCasterEngine (Trigger/Timer, 条件法术, 静态投射物)
2. 扩充 Modifier 效果 (Homing, Bounce, Path, Trail, Damage)
3. Material Spells 完整实现
4. 4-5个代表性能投射物 (Spark Bolt, Magic Missile, Energy Orb, Black Hole, etc.)

### 第二阶段 — RPG基础
5. 天赋系统框架 + 前20个天赋
6. 状态效果系统
7. HP/法力HUD
8. 法杖编辑GUI基础

### 第三阶段 — 世界探索
9. 自定义维度 noitacraft:noita_world 框架 + 垂直分层生成 (3层)
10. 巨蛋仪式入口 (合成巨蛋 → 祭坛激活 → 传送门开启)
11. 神圣之山结构
12. 5个基础敌人
13. 药水/金币/红心物品

### 第四阶段 — 深度内容
14. 全部法术类型
15. 完整生物群系
16. 全部敌人+BOSS
17. 炼金系统

### 第五阶段 — 打磨
18. 结局系统
19. 多人游戏
20. 音效/音乐
21. 性能优化

---

> 最后更新: 2026-05-26
> 总计: 15个大类, 450+子任务, 覆盖514法术/105天赋/100+敌人/150+群系/天空8层/地狱8层/3条水平路径
