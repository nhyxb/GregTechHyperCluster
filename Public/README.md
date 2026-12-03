# GregTech HyperCluster 0.1 – 0.6.8 贴图与 Aseprite 源文件清单

本目录存放 **0.1（HV 首发闭环）**、**0.2（EV 数据工坊）**、**0.2.1（EV 数据工坊扩展）**、**0.3（IV 自建算力 / 智算机房 Tier I–II）**、**0.4（IV 闭源云 / API 卫星地面站与 Token 计费）**、**0.6.0（LuV 智算与训练）**、**0.6.1（机房拓扑补完与模型注册表）**、**0.6.6（四领域遥测、合并 LoRA、红队扩展与遥测单方块机）**、**0.6.7（鲸娘大屏帧动画）**、**0.6.8（闭源蒸馏、GRPO 与 KV Cache：合成数据集 2 物品 + 上下文压缩机主控）** 及**通用科技手册**的全部 **96 张基础/运行态贴图**（含 **18 组**竖排多帧动画精灵表及配套 `.png.mcmeta`：13 组多方块主控 + 4 组 0.6.6 遥测单方块机 + 1 组 0.6.8 上下文压缩机，另含 1 张 `96×96` 发光大屏帧动画 `whale_maid_screen_96.png`）、**9 张 `32×32` RGBA LDLib 2×2 CTM 衔接图集**（合计 **106 张贴图**）与对应的 **79 个主/CTM 分层 `.aseprite` 源文件**（70 个主资产 + 9 个 `32×32` CTM；另含 1 个 `96×96` 发光大屏源 `whale_maid_screen_96.aseprite`，合计 80 个 `.aseprite`）。**0.6.8 新增的 4 张贴图为既有 CC0 资产的色相重着色**（Alpha 轮廓逐像素复用源文件，无新增 `.aseprite` 源，见第 10 节），供工程拷贝进 `src/main/resources/assets/hypercluster/textures/`。

- 基础贴图全量总览（39 件物品 `4x / 2x / 1x` 槽位对比 + 0.1–0.6.6 全部机器叠加 HV 橙金 / EV 钛紫 / IV 蓝 / LuV 淡品红紫粉机壳对比 + 架空地板/机柜冷热面 + 0.4 卫星站钢架/反射面板/馈源 + 0.6.0 LuV 液冷机柜/UPS 电池柜 + 0.6.1 显存墙/光交换背板/HBM 显存条/越狱卡 + 0.6.6 冶金/装配/合并 LoRA/闭源线索/越狱碎片与 4 台遥测单方块机 + 物品栏轮廓对比）见 [contact_sheet.png](textures/previews/contact_sheet.png)。注：0.6.7 鲸娘大屏与 0.6.8 新增资产尚未合入该预览表。
- 9 个结构方块的 **LDLib 2×2 CTM 衔接图集与 3×3 / T 型 / L 型 / 多方块立面实测拼接预览**见 [ctm_preview.png](textures/previews/ctm_preview.png)。
- 13 台多方块主控 + 4 台 0.6.6 遥测单方块机（共 17 组）的 **运行态多帧动画逐帧展开与无缝循环检视表**见 [active_animations_sheet.png](textures/previews/active_animations_sheet.png)。注：0.6.8 上下文压缩机的第 18 组动画尚未合入该检视表。

---

## 交付清单

### 一、物品贴图（39 张 `16×16 RGBA`）

| 阶段 | 中文名 | 导出贴图（`16×16 RGBA`） | 分层源文件（`.aseprite`） | 目标资源路径（`modid = hypercluster`） |
| :---: | --- | --- | --- | --- |
| 0.1 | 矿处遥测日志 | `textures/item/mining_telemetry_log.png` | `textures/source/mining_telemetry_log.aseprite` | `assets/hypercluster/textures/item/mining_telemetry_log.png` |
| 0.2 | 化工遥测日志 | `textures/item/chemical_telemetry_log.png` | `textures/source/chemical_telemetry_log.aseprite` | `assets/hypercluster/textures/item/chemical_telemetry_log.png` |
| 0.2 | 清洁数据集 | `textures/item/clean_dataset.png` | `textures/source/clean_dataset.aseprite` | `assets/hypercluster/textures/item/clean_dataset.png` |
| 0.2 | 高纯矿处数据集 | `textures/item/high_purity_mining_dataset.png` | `textures/source/high_purity_mining_dataset.aseprite` | `assets/hypercluster/textures/item/high_purity_mining_dataset.png` |
| 0.2 | 高纯化工数据集 | `textures/item/high_purity_chemical_dataset.png` | `textures/source/high_purity_chemical_dataset.aseprite` | `assets/hypercluster/textures/item/high_purity_chemical_dataset.png` |
| 0.2.1 | 黄金标注样本 | `textures/item/golden_dataset.png` | `textures/source/golden_dataset.aseprite` | `assets/hypercluster/textures/item/golden_dataset.png` |
| 0.2 | 乱码噪点 | `textures/item/corrupted_noise.png` | `textures/source/corrupted_noise.aseprite` | `assets/hypercluster/textures/item/corrupted_noise.png` |
| 0.1 | 空白载体 | `textures/item/blank_carrier.png` | `textures/source/blank_carrier.aseprite` | `assets/hypercluster/textures/item/blank_carrier.png` |
| 0.1 | 矿处边缘芯片 | `textures/item/mining_edge_chip.png` | `textures/source/mining_edge_chip.aseprite` | `assets/hypercluster/textures/item/mining_edge_chip.png` |
| 0.2.1 | 已对齐矿处边缘芯片 | `textures/item/aligned_mining_edge_chip.png` | `textures/source/aligned_mining_edge_chip.aseprite` | `assets/hypercluster/textures/item/aligned_mining_edge_chip.png` |
| 0.2 | 化工边缘芯片 | `textures/item/chemical_edge_chip.png` | `textures/source/chemical_edge_chip.aseprite` | `assets/hypercluster/textures/item/chemical_edge_chip.png` |
| 0.2.1 | 已对齐化工边缘芯片 | `textures/item/aligned_chemical_edge_chip.png` | `textures/source/aligned_chemical_edge_chip.aseprite` | `assets/hypercluster/textures/item/aligned_chemical_edge_chip.png` |
| 0.2.1 | 矿处 LoRA 卡 | `textures/item/mining_lora_card.png` | `textures/source/mining_lora_card.aseprite` | `assets/hypercluster/textures/item/mining_lora_card.png` |
| 0.2.1 | 化工 LoRA 卡 | `textures/item/chemical_lora_card.png` | `textures/source/chemical_lora_card.aseprite` | `assets/hypercluster/textures/item/chemical_lora_card.png` |
| 0.3 | IV 风冷计算刀片 | `textures/item/iv_compute_blade.png` | `textures/source/iv_compute_blade.aseprite` | `assets/hypercluster/textures/item/iv_compute_blade.png` |
| 0.3 | 绿色零食包 | `textures/item/green_snack_pack.png` | `textures/source/green_snack_pack.aseprite` | `assets/hypercluster/textures/item/green_snack_pack.png` |
| 0.4 | Token 充值晶卡 | `textures/item/token_credit_card.png` | `textures/source/token_credit_card.aseprite` | `assets/hypercluster/textures/item/token_credit_card.png` |
| 0.4 | API 凭证卡 | `textures/item/api_credential_card.png` | `textures/source/api_credential_card.aseprite` | `assets/hypercluster/textures/item/api_credential_card.png` |
| 通用 | 超算集群科技手册 | `textures/item/hypercluster_manual.png` | `textures/source/hypercluster_manual.aseprite` | `assets/hypercluster/textures/item/hypercluster_manual.png` |
| 0.6.0 LuV | LuV 冷板液冷计算刀片 | `textures/item/luv_liquid_blade.png` | `textures/source/luv_liquid_blade.aseprite` | `assets/hypercluster/textures/item/luv_liquid_blade.png` |
| 0.6.0 LuV | 开源主力权重模块 | `textures/item/open_weight_module.png` | `textures/source/open_weight_module.aseprite` | `assets/hypercluster/textures/item/open_weight_module.png` |
| 0.6.1 IV | IV 4 TB HBM 显存条 | `textures/item/iv_hbm_module.png` | `textures/source/iv_hbm_module.aseprite` | `assets/hypercluster/textures/item/iv_hbm_module.png` |
| 0.6.1 LuV | LuV 16 TB 液冷 HBM 显存条 | `textures/item/luv_hbm_module.png` | `textures/source/luv_hbm_module.aseprite` | `assets/hypercluster/textures/item/luv_hbm_module.png` |
| 0.6.1 | 越狱补丁卡 | `textures/item/jailbreak_card.png` | `textures/source/jailbreak_card.aseprite` | `assets/hypercluster/textures/item/jailbreak_card.png` |
| 0.6.6 | 冶金遥测日志 | `textures/item/metallurgy_telemetry_log.png` | `textures/source/metallurgy_telemetry_log.aseprite` | `assets/hypercluster/textures/item/metallurgy_telemetry_log.png` |
| 0.6.6 | 高纯冶金数据集 | `textures/item/high_purity_metallurgy_dataset.png` | `textures/source/high_purity_metallurgy_dataset.aseprite` | `assets/hypercluster/textures/item/high_purity_metallurgy_dataset.png` |
| 0.6.6 | 冶金边缘芯片 | `textures/item/metallurgy_edge_chip.png` | `textures/source/metallurgy_edge_chip.aseprite` | `assets/hypercluster/textures/item/metallurgy_edge_chip.png` |
| 0.6.6 | 已对齐冶金边缘芯片 | `textures/item/aligned_metallurgy_edge_chip.png` | `textures/source/aligned_metallurgy_edge_chip.aseprite` | `assets/hypercluster/textures/item/aligned_metallurgy_edge_chip.png` |
| 0.6.6 | 冶金 LoRA 卡 | `textures/item/metallurgy_lora_card.png` | `textures/source/metallurgy_lora_card.aseprite` | `assets/hypercluster/textures/item/metallurgy_lora_card.png` |
| 0.6.6 | 装配遥测日志 | `textures/item/assembly_telemetry_log.png` | `textures/source/assembly_telemetry_log.aseprite` | `assets/hypercluster/textures/item/assembly_telemetry_log.png` |
| 0.6.6 | 高纯装配数据集 | `textures/item/high_purity_assembly_dataset.png` | `textures/source/high_purity_assembly_dataset.aseprite` | `assets/hypercluster/textures/item/high_purity_assembly_dataset.png` |
| 0.6.6 | 装配边缘芯片 | `textures/item/assembly_edge_chip.png` | `textures/source/assembly_edge_chip.aseprite` | `assets/hypercluster/textures/item/assembly_edge_chip.png` |
| 0.6.6 | 已对齐装配边缘芯片 | `textures/item/aligned_assembly_edge_chip.png` | `textures/source/aligned_assembly_edge_chip.aseprite` | `assets/hypercluster/textures/item/aligned_assembly_edge_chip.png` |
| 0.6.6 | 装配 LoRA 卡 | `textures/item/assembly_lora_card.png` | `textures/source/assembly_lora_card.aseprite` | `assets/hypercluster/textures/item/assembly_lora_card.png` |
| 0.6.6 | 合并 LoRA 卡 | `textures/item/merged_lora_card.png` | `textures/source/merged_lora_card.aseprite` | `assets/hypercluster/textures/item/merged_lora_card.png` |
| 0.6.6 | 闭源线索 | `textures/item/closed_source_clue.png` | `textures/source/closed_source_clue.aseprite` | `assets/hypercluster/textures/item/closed_source_clue.png` |
| 0.6.6 | 越狱碎片 | `textures/item/jailbreak_fragment.png` | `textures/source/jailbreak_fragment.aseprite` | `assets/hypercluster/textures/item/jailbreak_fragment.png` |
| 0.6.8 | 水印合成数据集 | `textures/item/watermarked_synthetic_dataset.png` | `textures/source/clean_dataset.aseprite`（色相重着色派生，无独立源） | `assets/hypercluster/textures/item/watermarked_synthetic_dataset.png` |
| 0.6.8 | 蒸馏合成数据集 | `textures/item/distilled_synthetic_dataset.png` | `textures/source/clean_dataset.aseprite`（色相重着色派生，无独立源） | `assets/hypercluster/textures/item/distilled_synthetic_dataset.png` |

### 二、结构方块贴图（11 张 `16×16 RGBA` 全不透明：0.3 机房 4 张 + 0.4 卫星站 3 张 + 0.6.0 LuV 2 张 + 0.6.1 LuV 2 张）

| 阶段 | 中文名与用途 | 导出贴图（`16×16 RGBA`） | 分层源文件（`.aseprite`） | 目标资源路径（`modid = hypercluster`） |
| :---: | --- | --- | --- | --- |
| 0.3 IV | 防静电架空地板顶面 | `textures/block/datacenter/raised_floor_top.png` | `textures/source/raised_floor_top.aseprite` | `assets/hypercluster/textures/block/datacenter/raised_floor_top.png` |
| 0.3 IV | 防静电架空地板侧面 | `textures/block/datacenter/raised_floor_side.png` | `textures/source/raised_floor_side.aseprite` | `assets/hypercluster/textures/block/datacenter/raised_floor_side.png` |
| 0.3 IV | 42U 算力机柜进风面（冷面） | `textures/block/datacenter/rack_casing_front_intake.png` | `textures/source/rack_casing_front_intake.aseprite` | `assets/hypercluster/textures/block/datacenter/rack_casing_front_intake.png` |
| 0.3 IV | 42U 算力机柜出风面（热面） | `textures/block/datacenter/rack_casing_back_exhaust.png` | `textures/source/rack_casing_back_exhaust.aseprite` | `assets/hypercluster/textures/block/datacenter/rack_casing_back_exhaust.png` |
| 0.4 IV | 卫星站钢架方块（四边无缝） | `textures/block/cloud/satellite_dish_frame.png` | `textures/source/satellite_dish_frame.aseprite` | `assets/hypercluster/textures/block/cloud/satellite_dish_frame.png` |
| 0.4 IV | 抛物面天线反射面板 | `textures/block/cloud/satellite_dish_panel.png` | `textures/source/satellite_dish_panel.aseprite` | `assets/hypercluster/textures/block/cloud/satellite_dish_panel.png` |
| 0.4 IV | 高频馈源接收头 | `textures/block/cloud/satellite_feed_horn.png` | `textures/source/satellite_feed_horn.aseprite` | `assets/hypercluster/textures/block/cloud/satellite_feed_horn.png` |
| 0.6.0 LuV | LuV 冷板液冷机柜外壳 | `textures/block/datacenter/liquid_rack_casing.png` | `textures/source/liquid_rack_casing.aseprite` | `assets/hypercluster/textures/block/datacenter/liquid_rack_casing.png` |
| 0.6.0 LuV | UPS 工业蓄电池柜外壳 | `textures/block/datacenter/ups_battery_casing.png` | `textures/source/ups_battery_casing.aseprite` | `assets/hypercluster/textures/block/datacenter/ups_battery_casing.png` |
| 0.6.1 LuV | 42U 显存/权重机柜外壳 | `textures/block/datacenter/vram_rack_casing.png` | `textures/source/vram_rack_casing.aseprite` | `assets/hypercluster/textures/block/datacenter/vram_rack_casing.png` |
| 0.6.1 LuV | 高速光交换机外壳 | `textures/block/datacenter/optical_switch_casing.png` | `textures/source/optical_switch_casing.aseprite` | `assets/hypercluster/textures/block/datacenter/optical_switch_casing.png` |

### 三、机器与仓室正面透明贴图（46 张 RGBA，外围 2px 全透明；其中 13 台多方块主控 + 4 台 0.6.6 遥测单方块机 + 1 台 0.6.8 上下文压缩机运行态为竖排多帧动画 + `.png.mcmeta`）

| 阶段 | 机器 / 仓室与状态 | 导出贴图（含动画帧规） | 分层源文件（`.aseprite`） | 目标资源路径（`modid = hypercluster`） |
| :---: | --- | --- | --- | --- |
| 0.1 HV | 微型烧录台（待机） | `textures/block/machines/micro_burner/overlay_front.png` | `textures/source/micro_burner_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/micro_burner/overlay_front.png` |
| 0.1 HV | 微型烧录台（运行） | `textures/block/machines/micro_burner/overlay_front_active.png` | `textures/source/micro_burner_front.aseprite`（`active`） | `assets/hypercluster/textures/block/machines/micro_burner/overlay_front_active.png` |
| 0.1 HV | HV 示范洗矿机（待机） | `textures/block/machines/telemetry_ore_washer/overlay_front.png` | `textures/source/telemetry_ore_washer_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/telemetry_ore_washer/overlay_front.png` |
| 0.1 HV | HV 示范洗矿机（运行） | `textures/block/machines/telemetry_ore_washer/overlay_front_active.png` | `textures/source/telemetry_ore_washer_front.aseprite`（`active`） | `assets/hypercluster/textures/block/machines/telemetry_ore_washer/overlay_front_active.png` |
| 0.2 EV | 遥测化学反应釜（待机） | `textures/block/machines/telemetry_chemical_reactor/overlay_front.png` | `textures/source/telemetry_chemical_reactor_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/telemetry_chemical_reactor/overlay_front.png` |
| 0.2 EV | 遥测化学反应釜（运行） | `textures/block/machines/telemetry_chemical_reactor/overlay_front_active.png` | `textures/source/telemetry_chemical_reactor_front.aseprite`（`active`） | `assets/hypercluster/textures/block/machines/telemetry_chemical_reactor/overlay_front_active.png` |
| 0.2 EV | 数据清洗塔主控（待机） | `textures/block/machines/data_scrubbing_tower/overlay_front.png` | `textures/source/data_scrubbing_tower_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/data_scrubbing_tower/overlay_front.png` |
| 0.2 EV | 数据清洗塔主控（运行动画） | `textures/block/machines/data_scrubbing_tower/overlay_front_active.png`（`16×96` 6 帧 + `.mcmeta`） | `textures/source/data_scrubbing_tower_front.aseprite`（`active` `2..7`） | `assets/hypercluster/textures/block/machines/data_scrubbing_tower/overlay_front_active.png`（+ `.mcmeta`） |
| 0.2.1 EV | 神经微调刻录舱主控（待机） | `textures/block/machines/lora_engraving_chamber/overlay_front.png` | `textures/source/lora_engraving_chamber_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/lora_engraving_chamber/overlay_front.png` |
| 0.2.1 EV | 神经微调刻录舱主控（运行动画） | `textures/block/machines/lora_engraving_chamber/overlay_front_active.png`（`16×96` 6 帧 + `.mcmeta`） | `textures/source/lora_engraving_chamber_front.aseprite`（`active` `2..7`） | `assets/hypercluster/textures/block/machines/lora_engraving_chamber/overlay_front_active.png`（+ `.mcmeta`） |
| 0.2.1 EV | 沙盒红队测试舱主控（待机） | `textures/block/machines/red_team_sandbox/overlay_front.png` | `textures/source/red_team_sandbox_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/red_team_sandbox/overlay_front.png` |
| 0.2.1 EV | 沙盒红队测试舱主控（运行动画） | `textures/block/machines/red_team_sandbox/overlay_front_active.png`（`16×96` 6 帧 + `.mcmeta`） | `textures/source/red_team_sandbox_front.aseprite`（`active` `2..7`） | `assets/hypercluster/textures/block/machines/red_team_sandbox/overlay_front_active.png`（+ `.mcmeta`） |
| 0.3 IV | 风冷算力机柜主控（待机） | `textures/block/machines/air_cooled_compute_rack/overlay_front.png` | `textures/source/air_cooled_compute_rack_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/air_cooled_compute_rack/overlay_front.png` |
| 0.3 IV | 风冷算力机柜主控（运行动画） | `textures/block/machines/air_cooled_compute_rack/overlay_front_active.png`（`16×64` 4 帧 + `.mcmeta`） | `textures/source/air_cooled_compute_rack_front.aseprite`（`active` `2..5`） | `assets/hypercluster/textures/block/machines/air_cooled_compute_rack/overlay_front_active.png`（+ `.mcmeta`） |
| 0.3 IV | 推理协处理器仓（待机） | `textures/block/machines/inference_hatch/overlay_front.png` | `textures/source/inference_hatch_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/inference_hatch/overlay_front.png` |
| 0.3 IV | 推理协处理器仓（运行） | `textures/block/machines/inference_hatch/overlay_front_active.png` | `textures/source/inference_hatch_front.aseprite`（`active`） | `assets/hypercluster/textures/block/machines/inference_hatch/overlay_front_active.png` |
| 0.3 IV | 机房精密空调主控（待机） | `textures/block/machines/precision_crac/overlay_front.png` | `textures/source/precision_crac_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/precision_crac/overlay_front.png` |
| 0.3 IV | 机房精密空调主控（运行动画） | `textures/block/machines/precision_crac/overlay_front_active.png`（`16×64` 4 帧 + `.mcmeta`） | `textures/source/precision_crac_front.aseprite`（`active` `2..5`） | `assets/hypercluster/textures/block/machines/precision_crac/overlay_front_active.png`（+ `.mcmeta`） |
| 0.4 IV | API 卫星地面站主控（待机） | `textures/block/machines/api_satellite_station/overlay_front.png` | `textures/source/api_satellite_station_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/api_satellite_station/overlay_front.png` |
| 0.4 IV | API 卫星地面站主控（运行动画） | `textures/block/machines/api_satellite_station/overlay_front_active.png`（`16×96` 6 帧 + `.mcmeta`） | `textures/source/api_satellite_station_front.aseprite`（`active` `2..7`） | `assets/hypercluster/textures/block/machines/api_satellite_station/overlay_front_active.png`（+ `.mcmeta`） |
| 0.4 IV | 本地 Fallback 兜底网关（待机） | `textures/block/machines/local_fallback_gateway/overlay_front.png` | `textures/source/local_fallback_gateway_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/local_fallback_gateway/overlay_front.png` |
| 0.4 IV | 本地 Fallback 兜底网关（运行） | `textures/block/machines/local_fallback_gateway/overlay_front_active.png` | `textures/source/local_fallback_gateway_front.aseprite`（`active`） | `assets/hypercluster/textures/block/machines/local_fallback_gateway/overlay_front_active.png` |
| 0.6.0 LuV | 液冷算力机柜主控（待机） | `textures/block/machines/liquid_cooled_compute_rack/overlay_front.png` | `textures/source/liquid_cooled_compute_rack_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/liquid_cooled_compute_rack/overlay_front.png` |
| 0.6.0 LuV | 液冷算力机柜主控（运行动画） | `textures/block/machines/liquid_cooled_compute_rack/overlay_front_active.png`（`16×64` 4 帧 + `.mcmeta`） | `textures/source/liquid_cooled_compute_rack_front.aseprite`（`active` `2..5`） | `assets/hypercluster/textures/block/machines/liquid_cooled_compute_rack/overlay_front_active.png`（+ `.mcmeta`） |
| 0.6.0 LuV | UPS 配电阵列主控（待机） | `textures/block/machines/ups_power_array/overlay_front.png` | `textures/source/ups_power_array_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/ups_power_array/overlay_front.png` |
| 0.6.0 LuV | UPS 配电阵列主控（运行动画） | `textures/block/machines/ups_power_array/overlay_front_active.png`（`16×64` 4 帧 + `.mcmeta`） | `textures/source/ups_power_array_front.aseprite`（`active` `2..5`） | `assets/hypercluster/textures/block/machines/ups_power_array/overlay_front_active.png`（+ `.mcmeta`） |
| 0.6.0 LuV | 张量预训练集群主控（待机） | `textures/block/machines/tensor_pretraining_cluster/overlay_front.png` | `textures/source/tensor_pretraining_cluster_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/tensor_pretraining_cluster/overlay_front.png` |
| 0.6.0 LuV | 张量预训练集群主控（运行动画） | `textures/block/machines/tensor_pretraining_cluster/overlay_front_active.png`（`16×96` 6 帧 + `.mcmeta`） | `textures/source/tensor_pretraining_cluster_front.aseprite`（`active` `2..7`） | `assets/hypercluster/textures/block/machines/tensor_pretraining_cluster/overlay_front_active.png`（+ `.mcmeta`） |
| 0.6.0 LuV | 云端卸载节点主控（待机） | `textures/block/machines/cloud_offload_node/overlay_front.png` | `textures/source/cloud_offload_node_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/cloud_offload_node/overlay_front.png` |
| 0.6.0 LuV | 云端卸载节点主控（运行动画） | `textures/block/machines/cloud_offload_node/overlay_front_active.png`（`16×64` 4 帧 + `.mcmeta`） | `textures/source/cloud_offload_node_front.aseprite`（`active` `2..5`） | `assets/hypercluster/textures/block/machines/cloud_offload_node/overlay_front_active.png`（+ `.mcmeta`） |
| 0.6.1 LuV | 显存存储机柜主控（待机） | `textures/block/machines/vram_storage_rack/overlay_front.png` | `textures/source/vram_storage_rack_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/vram_storage_rack/overlay_front.png` |
| 0.6.1 LuV | 显存存储机柜主控（运行动画） | `textures/block/machines/vram_storage_rack/overlay_front_active.png`（`16×64` 4 帧 + `.mcmeta`） | `textures/source/vram_storage_rack_front.aseprite`（`active` `2..5`） | `assets/hypercluster/textures/block/machines/vram_storage_rack/overlay_front_active.png`（+ `.mcmeta`） |
| 0.6.1 LuV | 高速光交换矩阵主控（待机） | `textures/block/machines/optical_fabric_switch/overlay_front.png` | `textures/source/optical_fabric_switch_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/optical_fabric_switch/overlay_front.png` |
| 0.6.1 LuV | 高速光交换矩阵主控（运行动画） | `textures/block/machines/optical_fabric_switch/overlay_front_active.png`（`16×64` 4 帧 + `.mcmeta`） | `textures/source/optical_fabric_switch_front.aseprite`（`active` `2..5`） | `assets/hypercluster/textures/block/machines/optical_fabric_switch/overlay_front_active.png`（+ `.mcmeta`） |
| 0.6.1 LuV | MoE 路由控制柜主控（待机） | `textures/block/machines/moe_router_rack/overlay_front.png` | `textures/source/moe_router_rack_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/moe_router_rack/overlay_front.png` |
| 0.6.1 LuV | MoE 路由控制柜主控（运行动画） | `textures/block/machines/moe_router_rack/overlay_front_active.png`（`16×96` 6 帧 + `.mcmeta`） | `textures/source/moe_router_rack_front.aseprite`（`active` `2..7`） | `assets/hypercluster/textures/block/machines/moe_router_rack/overlay_front_active.png`（+ `.mcmeta`） |
| 0.6.6 EV | EV 遥测电弧炉（待机） | `textures/block/machines/ev_telemetry_arc_furnace/overlay_front.png` | `textures/source/ev_telemetry_arc_furnace_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/ev_telemetry_arc_furnace/overlay_front.png` |
| 0.6.6 EV | EV 遥测电弧炉（运行动画） | `textures/block/machines/ev_telemetry_arc_furnace/overlay_front_active.png`（`16×64` 4 帧 + `.mcmeta`） | `textures/source/ev_telemetry_arc_furnace_front.aseprite`（`active` `2..5`） | `assets/hypercluster/textures/block/machines/ev_telemetry_arc_furnace/overlay_front_active.png`（+ `.mcmeta`） |
| 0.6.6 EV | EV 遥测组装机（待机） | `textures/block/machines/ev_telemetry_assembler/overlay_front.png` | `textures/source/ev_telemetry_assembler_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/ev_telemetry_assembler/overlay_front.png` |
| 0.6.6 EV | EV 遥测组装机（运行动画） | `textures/block/machines/ev_telemetry_assembler/overlay_front_active.png`（`16×64` 4 帧 + `.mcmeta`） | `textures/source/ev_telemetry_assembler_front.aseprite`（`active` `2..5`） | `assets/hypercluster/textures/block/machines/ev_telemetry_assembler/overlay_front_active.png`（+ `.mcmeta`） |
| 0.6.6 IV | IV 遥测电路组装机（待机） | `textures/block/machines/iv_telemetry_circuit_assembler/overlay_front.png` | `textures/source/iv_telemetry_circuit_assembler_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/iv_telemetry_circuit_assembler/overlay_front.png` |
| 0.6.6 IV | IV 遥测电路组装机（运行动画） | `textures/block/machines/iv_telemetry_circuit_assembler/overlay_front_active.png`（`16×64` 4 帧 + `.mcmeta`） | `textures/source/iv_telemetry_circuit_assembler_front.aseprite`（`active` `2..5`） | `assets/hypercluster/textures/block/machines/iv_telemetry_circuit_assembler/overlay_front_active.png`（+ `.mcmeta`） |
| 0.6.6 IV | IV 遥测激光蚀刻机（待机） | `textures/block/machines/iv_telemetry_laser_engraver/overlay_front.png` | `textures/source/iv_telemetry_laser_engraver_front.aseprite`（`idle`） | `assets/hypercluster/textures/block/machines/iv_telemetry_laser_engraver/overlay_front.png` |
| 0.6.6 IV | IV 遥测激光蚀刻机（运行动画） | `textures/block/machines/iv_telemetry_laser_engraver/overlay_front_active.png`（`16×64` 4 帧 + `.mcmeta`） | `textures/source/iv_telemetry_laser_engraver_front.aseprite`（`active` `2..5`） | `assets/hypercluster/textures/block/machines/iv_telemetry_laser_engraver/overlay_front_active.png`（+ `.mcmeta`） |
| 0.6.8 LuV | 上下文压缩机主控（待机） | `textures/block/machines/context_compressor/overlay_front.png` | `textures/source/tensor_pretraining_cluster_front.aseprite`（`idle` 色相重着色派生，无独立源） | `assets/hypercluster/textures/block/machines/context_compressor/overlay_front.png` |
| 0.6.8 LuV | 上下文压缩机主控（运行动画） | `textures/block/machines/context_compressor/overlay_front_active.png`（`16×96` 6 帧 + `.mcmeta`） | `textures/source/tensor_pretraining_cluster_front.aseprite`（`active` `2..7` 色相重着色派生，无独立源） | `assets/hypercluster/textures/block/machines/context_compressor/overlay_front_active.png`（+ `.mcmeta`） |

### 四、LDLib 2×2 CTM 衔接图集（9 张 `32×32 RGBA` 全不透明）

| 阶段 | 中文名与拼接效果 | 导出图集（`32×32 RGBA`） | 分层源文件（`.aseprite`） | 目标资源路径（`modid = hypercluster`） |
| :---: | --- | --- | --- | --- |
| 0.3 IV | 防静电架空地板顶面 CTM | `textures/block/datacenter/raised_floor_top_ctm.png` | `textures/source/raised_floor_top_ctm.aseprite` | `assets/hypercluster/textures/block/datacenter/raised_floor_top_ctm.png` |
| 0.3 IV | 42U 算力机柜进风面（冷面）CTM | `textures/block/datacenter/rack_casing_front_intake_ctm.png` | `textures/source/rack_casing_front_intake_ctm.aseprite` | `assets/hypercluster/textures/block/datacenter/rack_casing_front_intake_ctm.png` |
| 0.3 IV | 42U 算力机柜出风面（热面）CTM | `textures/block/datacenter/rack_casing_back_exhaust_ctm.png` | `textures/source/rack_casing_back_exhaust_ctm.aseprite` | `assets/hypercluster/textures/block/datacenter/rack_casing_back_exhaust_ctm.png` |
| 0.4 IV | 卫星站钢架方块 CTM | `textures/block/cloud/satellite_dish_frame_ctm.png` | `textures/source/satellite_dish_frame_ctm.aseprite` | `assets/hypercluster/textures/block/cloud/satellite_dish_frame_ctm.png` |
| 0.4 IV | 抛物面天线反射面板 CTM | `textures/block/cloud/satellite_dish_panel_ctm.png` | `textures/source/satellite_dish_panel_ctm.aseprite` | `assets/hypercluster/textures/block/cloud/satellite_dish_panel_ctm.png` |
| 0.6.0 LuV | LuV 冷板液冷机柜外壳 CTM | `textures/block/datacenter/liquid_rack_casing_ctm.png` | `textures/source/liquid_rack_casing_ctm.aseprite` | `assets/hypercluster/textures/block/datacenter/liquid_rack_casing_ctm.png` |
| 0.6.0 LuV | UPS 工业蓄电池柜外壳 CTM | `textures/block/datacenter/ups_battery_casing_ctm.png` | `textures/source/ups_battery_casing_ctm.aseprite` | `assets/hypercluster/textures/block/datacenter/ups_battery_casing_ctm.png` |
| 0.6.1 LuV | 42U 显存/权重机柜外壳 CTM | `textures/block/datacenter/vram_rack_casing_ctm.png` | `textures/source/vram_rack_casing_ctm.aseprite` | `assets/hypercluster/textures/block/datacenter/vram_rack_casing_ctm.png` |
| 0.6.1 LuV | 高速光交换机外壳 CTM | `textures/block/datacenter/optical_switch_casing_ctm.png` | `textures/source/optical_switch_casing_ctm.aseprite` | `assets/hypercluster/textures/block/datacenter/optical_switch_casing_ctm.png` |

---

## 视觉规范、轮廓区分与复用说明

### 1. 0.1–0.2.1 物品家族（日志 / 数据集 / 噪点 / 芯片 / LoRA 卡）
- **原始遥测日志（`*_telemetry_log`）**：`12×14` 竖版切角数据卡 + 底部 3 组金手指（`card_outline` / `card_body` / `label_bay` 三层复用；矿处为琥珀铜金+矿脉，化工为青绿+锥形烧瓶）。
- **数据集模块（`clean_dataset` / `high_purity_*_dataset` / `golden_dataset`）**：`12×12` 对称正方光盘盒廓形，Alpha 外轮廓逐像素一致；`clean_dataset` 为浅灰蓝方盒+蓝银光盘，高纯版换装亮金边框+橙金矿点/青绿烧瓶；**0.2.1 `golden_dataset`** 升级为通体流金金属外壳 + 中央亮白十字星标高光（3 图层：`module_outline` / `golden_casing` / `star_emblem`），与普通/高纯版一眼拉开稀有度层级。
- **乱码噪点（`corrupted_noise`）**：不规则横向扫描线撕裂锯齿碎片 + 暗紫/品红故障马赛克与青白静电撕裂线。
- **载体、边缘芯片与已对齐芯片（`blank_carrier` / `*_edge_chip` / `aligned_*_edge_chip`）**：`14×12` 横版陶瓷基板；空载体浅色中空芯片槽，未对齐芯片压装深炭黑硅片+金触点+琥珀/青绿领域斜纹；**0.2.1 `aligned_*_edge_chip`** 复用同款芯片底图并叠加独立 `alignment_shield_seal` 图层（6 图层：`carrier_outline` / `carrier_substrate` / `metal_contacts` / `dark_ic_chip` / `mining_mark` 或 `chemical_mark` / `alignment_shield_seal`），在左上角增加青绿认证封条高光、右下角压印带亮白勾选符（`✓`）的青绿校验盾标，整图色数严格控制在 ≤16 色，物品栏 `1×` 缩放下亦可瞬间区分对齐前后。
- **0.2.1 LoRA 扩展插卡（`mining_lora_card` / `chemical_lora_card`）**：独立 `10×14` 窄长竖向扩展卡廓形（左上角斜切定位角 + 右侧外探 4 针金手指排针），彻底区别于底部金手指的数据卡、正方数据集和横版陶瓷芯片；两张卡 Alpha 外轮廓逐像素一致，仅切换 `domain_emblem` 为矿处橙金 / 化工青绿（4 图层：`card_outline` / `card_pcb` / `side_pins` / `domain_emblem`）。

### 2. 0.3 / 0.4 IV 核心物品与通用手册
- **IV 风冷计算刀片（`iv_compute_blade`）**：修长横版 `14×10` T 型热插拔服务器刀片廓形（左侧带锁扣拉手与幽蓝状态灯，上部 4 道银灰铝合金散热鳍片，下部深灰 PCB + 幽蓝电路纹，右侧 3 组后端背板金手指），与竖卡、方盒、芯片板及 LoRA 竖卡轮廓完全区分（5 图层：`blade_outline` / `blade_chassis` / `heatsink_fins` / `blue_circuitry` / `gold_fingers`）。
- **绿色零食包（`green_snack_pack`）**：`12×14` 鼓胀枕式鲜绿色铝箔包装袋 + 上下清晰白色锯齿压纹封口 + 正面暖黄复古笑脸小徽标，致敬机房镇宅玄学彩蛋（4 图层：`pouch_outline` / `green_foil_body` / `white_crimped_seals` / `front_label`）。
- **0.4 Token 充值晶卡（`token_credit_card`）**：`14×10` 横版斜切角科技晶卡廓形（右上/左下 2px 科技晶卡切角），采用高饱和暖色系琥珀金—深古铜色相偏移色板（9 色），与全部冷钢/冷蓝数据卡一眼区分；中央深古铜嵌入式芯片槽内点亮纯白高光亮金 `T` 字 Token 芯片徽标，左右辅以金色微电路走线（4 图层：`card_outline` / `amber_crystal_body` / `circuit_accent_lines` / `token_chip_emblem`）。
- **0.4 API 凭证卡（`api_credential_card`）**：`14×10` 横版圆角安全密钥卡廓形，深靛蓝暗夜卡体配上下黑金金属饰条与右侧 2×2 金色安全芯片触点，左侧纯白镂空钥匙图标、底部居中对称白色分段加密条纹（12 色），供后续多凭证池与 403 熔断体系使用（4 图层：`card_outline` / `indigo_card_body` / `gold_security_trim` / `key_and_crypto_stripes`）。
- **超算集群科技手册（`hypercluster_manual`）**：`14×14` 斜放硬壳精装科技手册廓形（保留四周 1px 透明安全边，与全系列水平/竖直轴对齐数据卡、数据集、边缘芯片、LoRA 卡、晶卡及刀片彻底区分），采用深蓝灰硬壳色相偏移色板与左上主光照（左侧弧形书脊带 3 道立体装订棱与暗槽折痕，封面居中压印带冰青核心与四向青色算力总线的琥珀金芯片纹章，右侧与底部露出一截浅暖象牙色书页叠层并于右下垂落 2px 青色书签带；15 色，5 图层：`book_outline` / `hardcover_body` / `exposed_pages` / `cyan_bookmark` / `compute_chip_emblem`），在 `1×` 物品栏中即可一眼识别。

### 3. 0.3 / 0.4 IV 结构方块（`block/datacenter/` 与 `block/cloud/`）
- **0.3 防静电架空地板（`raised_floor_top` / `raised_floor_side`）**：
  - 顶面为四象限冷灰金属镂空防滑格栅，沿 `x=7`、`y=7` 铺设贯通边缘的细微青色 ESD 接地总线，2×2 / 3×3 无缝平铺可自然连接成连续机房防静电接地网格。
  - 侧面顶部 4px 为带青色接地边条的薄金属踏板，下方为深暗色镂空走线腔、双钢制可调支架腿、横向无缝连杆与隐约可见的底层光纤/电缆托架。
- **0.3 42U 算力机柜冷/热面（`rack_casing_front_intake` / `rack_casing_back_exhaust`）**：
  - 共享统一 42U 深灰黑外框，但内部肌理与通道标识完全对立：进风冷面采用细密穿孔网门 + 右侧竖拉手 + 顶部**冰蓝色**冷通道标识条；出风热面采用双列粗犷水平散热百叶格栅（内槽带微弱暗红热腔阴影）+ 顶部**橙红色**热通道标识条，防止玩家摆反冷热通道。
- **0.4 卫星站钢架方块（`satellite_dish_frame`）**：
  - 全不透明 `16×16` 浅灰+深钨钢交叉斜撑（X 型）重型桁架（9 色），外围 2px 工字钢梁带四角铆钉与 `x=7 / y=7` 中段接缝刻度，中心配对称螺栓节点板；2×2 与 3×3 四边无缝平铺可连续拼成卫星基座塔架（3 图层：`recess_cavity` / `cross_bracing` / `outer_girder_frame`）。
- **0.4 抛物面天线反射面板（`satellite_dish_panel`）**：
  - 全不透明 `16×16` 极简冷白航天金属板（10 色），叠加居中对称细微同心抛物面弧线与贯通 `x=7 / y=7` 的柔和浅青精密格线，与下方钢架竖缝逐像素对齐，3×3 / 5×5 拼接呈现干净的冷白抛物面天线盘面（3 图层：`metal_plate` / `cyan_grid_lines` / `concentric_arcs`）。
- **0.4 高频馈源接收头（`satellite_feed_horn`）**：
  - 全不透明 `16×16` 卫星锅中心朝天焦点方块（11 色）：底部为带对称螺栓与散热槽的深灰重金属底座，中段为阶梯波导领环，顶部为高对比发光青色同轴射频收发环与中心高频发射头，在冷白反射面板中心构成醒目视觉锚点（3 图层：`dark_metal_base` / `waveguide_collar` / `cyan_rf_ring`）。

### 4. 机器与仓室正面透明覆盖贴图（均保留外围 2px 100% 透明）
全部遵循 GTCEu Modern `workableTieredHullRenderer` 规范与统一冷钢色阶、左上主光照方向：
- **0.1 HV**：`micro_burner`（平顶方框压头烧录槽）、`telemetry_ore_washer`（收口漏斗+螺旋滚轮水窗+右侧青/橙遥测条）。
- **0.2 EV**：`telemetry_chemical_reactor`（实心搅拌穹顶+竖轴搅拌桨+翠绿翻涌液面+右侧青/青绿遥测条）、`data_scrubbing_tower`（直角装甲主控+四层对称格栅+中央蓝青垂直数据流灯柱）。
- **0.2.1 EV（适配 GTCEu EV 紫色机壳）**：
  - **`lora_engraving_chamber`**：八角倒角光学刻录舱，顶部聚光透镜组件 + 底部晶圆载台；运行态透镜泛青白强光并向下射出收敛青金激光刻录束，晶圆中心焦斑高亮爆发，顶部点亮青/橙金双侧指示灯（2 图层：`chamber_bezel` / `optics_and_stage`）。
  - **`red_team_sandbox`**：重型直角防爆外框 + 中部防爆观察窗 + 底部斜向黄黑工业警示条 + 顶部校验状态条；运行态窗内亮起连续锯齿状紫红对抗波形，顶部亮起鲜明翠绿校验通过灯（3 图层：`blast_bulkhead` / `hazard_stripe` / `window_and_pass_lamp`）。
- **0.3 IV（适配 GTCEu IV 蓝色机壳）**：
  - **`air_cooled_compute_rack`**：4 层独立刀片插槽与左侧拉手，运行态点亮幽蓝刀片 LED/进风微光与底部整条青色 `CWU/t` 算力指示条（2 图层：`rack_bezel` / `blade_slots_and_leds`）。
  - **`inference_hatch`**：经典八角倒角多方块仓室轮廓，左区芯片插槽 + 右区圆形光纤接口，待机暗灰，运行态点亮左侧橙金运算灯/芯片核心与右侧青色光纤核心（2 图层：`hatch_frame` / `chip_and_optical_ports`）。
  - **`precision_crac`**：顶部温控数字小屏 + 右上状态灯，下方大口径圆形工业出风风机，运行态切换风机旋转相位并点亮冰蓝冷风高光与状态屏（3 图层：`crac_bezel` / `temp_screen` / `blower_fan`）。
- **0.4 IV（适配 GTCEu IV 蓝色机壳）**：
  - **`api_satellite_station`**：顶部 1px 切角控制面板 + 宽底刷卡底座；上方宽屏左区为倾斜小型抛物面天线与双层上行波纹，右区为 3 格递增独立垂直信号条，底部为水平横向 Token 读卡插槽。待机暗态可读轮廓（8 色），运行态右侧信号格亮起鲜明青绿色，天线波纹与底部读卡口亮起高亮琥珀金（14 色；3 图层：`station_bezel` / `antenna_and_signal` / `token_card_slot`）。
  - **`local_fallback_gateway`**：重型 `12×12` 全直角网络网关面板，顶部左右分置主路（云端）/ 备路（本地）双状态指示灯，下方暗色路由矩阵内绘制 Y 型双向上行分流箭头直指两侧通道。待机暗态清晰可辨（8 色），运行态同步点亮左侧青蓝云端主路灯/左分支与右侧琥珀金本地备路灯/右分支（13 色；3 图层：`gateway_bezel` / `dual_status_leds` / `routing_arrows`）。

### 5. LDLib 2×2 CTM 衔接图集规范与校验（`32×32 RGBA` 全不透明）
9 张 CTM 图集均严格复用了各自基础 `16×16` `.aseprite` 的色板（零新增杂色）、左上光照与分层结构，并已直接对照本工程锁定的 **LDLib `1.0.40.b`（`Connections.java` / `Submap.java`）** 与 **GTCEu `7.4.0` 官方 `*_ctm.png`** 字节码与 UV 索引完成校验：
- **标准 LDLib 2×2 象限映射（4 个 `16×16` 瓦片）**：
  - 左上 `(0, 0)`：`V && H && D`（`submap 0, 1, 4, 5`）—— 四周全连通的**内部无缝块**（无外边框）。
  - 右上 `(16, 0)`：`V && !H`（`submap 2, 3, 6, 7`）—— 仅**上下垂直连通**、左右有外边框（用于竖柱及大面左右边缘）。
  - 左下 `(0, 16)`：`!V && H`（`submap 8, 9, 12, 13`）—— 仅**左右水平连通**、上下有外边框（用于横梁及大面上下边缘；42U 机柜的冰蓝/橙红通道标识条仅位于此象限与基础贴图的顶边）。
  - 右下 `(16, 16)`：`V && H && !D`（`submap 10, 11, 14, 15`）—— 四边均连通但**内角缺失（四角点）**，用于拼出 T 型 / L 型凹角与内转角封口。
  - 孤立单块与连续大面的四个外拐角（`!V && !H`，`submap 16..19`）由 LDLib 自动采样对应 `16×16` 基础贴图的四个 `8×8` 象限，因此各 CTM 图集均在 `x=7|8`、`y=7|8` 接缝处与基础贴图逐像素咬合。
- **各方块 CTM 特征**：
  - `raised_floor_top_ctm`（3 图层，9 色）：内部无缝贯通防滑穿孔格栅与连续青色 ESD 接地总线，仅外围保留亮/暗金属收边框。
  - `rack_casing_front_intake_ctm`（3 图层，7 色 ⊆ 基础 9 色）：内部连成一整面同相位深灰黑穿孔网门，外框为重型 42U 边框，右侧延伸连续拉手竖条，冰蓝色冷通道标识条仅出现在顶边（并在 L 型凹角处带暗槽封口）。
  - `rack_casing_back_exhaust_ctm`（3 图层，7 色 ⊆ 基础 10 色）：内部连成整面同相位水平散热百叶与微暗红热腔，仅外缘保留重型背板边框，橙红色热通道标识条仅出现在顶边（L 型凹角带暗槽封口）。
  - `satellite_dish_frame_ctm`（3 图层，9 色）：外缘保留完整 2px 钨钢主梁边框，内部去除重复粗边，45° 交叉斜撑自然延伸并在四块交汇处组成与中心完全同构的 4×4 螺栓节点板，拼出连续航天钻石桁架。
  - `satellite_dish_panel_ctm`（3 图层，9 色 ⊆ 基础 10 色）：内部连成极简纯净冷白反射面板、无断层淡青细格线与对齐的微弱同心校准弧，外缘统一收出 2px 冷钢金属框线。
  - `vram_rack_casing_ctm`（4 图层，15 色）：基于 4px 偏移网格构建的深靛蓝底板 + 4×4 银灰 HBM 堆栈阵 + 对称紫/青微内存通道轨（`x=5` 青 / `x=9` 紫），内部跨块无缝拼接成高密度连续显存墙，外缘保留 2px 深靛蓝高亮/暗部收边框。
  - `optical_switch_casing_ctm`（3 图层，13 色）：哑光深黑金属背板 + 4 行双孔光模块端口阵，交错点亮高密度青/琥珀光纤跳线光口，内部跨块无缝连接成连续光交换矩阵背板，外缘保留 2px 哑光黑金属框与标准凹角封口。
- 接入工程时只需为对应的基础 `16×16` 贴图配置标准 `.png.mcmeta`（`{"ldlib": {"connection": "hypercluster:block/<dir>/<name>_ctm"}}`）即可与 LDLib 渲染管线原生联动；完整 3×3 / T 型 / L 型 / 条带 / 多方块立面效果见 [ctm_preview.png](textures/previews/ctm_preview.png)。

### 6. 机器与主控运行态竖排多帧动画规范（18 组 `.png` + `.png.mcmeta`）
13 台多方块主控及 4 台 0.6.6 遥测单方块机的运行态正面贴图均采用标准 Minecraft 竖排多帧动画精灵表（`16 × (16×N)` RGBA），所有帧均严格复用原机色板（≤16 色）、保持外围 2px 100% 透明且 Alpha 外轮廓与对应 `overlay_front.png` 逐像素一致；配套 `.aseprite` 源文件均包含 `idle`（第 1 帧，与 `overlay_front.png` 完全一致）与 `active`（第 `2..N+1` 帧，帧时长与 `frametime × 50ms` 同步）双标签，可通过 `aseprite -b --frame-tag active <src>.aseprite --sheet-type vertical --sheet <out>.png` 复现导出：
- **`data_scrubbing_tower`（6 帧，`16×96`，`frametime = 2`，600ms 循环）**：中央 2px 宽青蓝数据流以 6 行周期逐帧向上无缝滚动冲洗，两侧 4 排格栅内沿同步反射数据波峰微光。
- **`lora_engraving_chamber`（6 帧，`16×96`，`frametime = 2`，600ms 循环）**：青/金色聚焦激光束在晶圆载台上方按「中 → 右 → 右灼烧峰值 → 中高能脉冲 → 左 → 左灼烧峰值」往返扫描，透镜高光、焦斑火花与顶部双灯呼应闪烁。
- **`red_team_sandbox`（6 帧，`16×96`，`frametime = 2`，600ms 循环）**：防爆观察窗内锐利紫红锯齿对抗波形以 6 列周期逐帧向左实时滚动，顶部翠绿校验灯平滑呼吸明暗。
- **`air_cooled_compute_rack`（4 帧，`16×64`，`frametime = 3`，600ms 循环）**：4 层风冷计算刀片 LED 与进风槽按「峰值高亮 → 蓝光余韵 → 暗态待机 → 瞬熄」依次向下跑马灯交替轮转，底部青色 `CWU/t` 算力条呈现双波峰微幅右移波动。
- **`precision_crac`（4 帧，`16×64`，`frametime = 2`，400ms 循环）**：大口径圆形 4 叶工业风机按 `0° → 22.5° → 45° → 67.5°` 顺时针均亮旋转，顶部数字温控屏冰蓝冷风高光与状态灯同步脉动。
- **`api_satellite_station`（6 帧，`16×96`，`frametime = 3`，900ms 循环）**：琥珀金射频脉冲自碟形天线焦点点火，由内弧向外弧清晰脱离扩散并渐隐循环；右侧青绿信号格第 3 格在 5px/4px 间微幅跳动，底部 Token 读卡口琥珀金微光呼吸呼应。
- **`liquid_cooled_compute_rack`（4 帧，`16×64`，`frametime = 3`，600ms 循环）**：4 层液冷刀片槽 LED 按跑马灯顺序向下逐层轮转，左右双竖向冷却液视窗呈现冰青液流逐帧向下循环，底部压力条同步微动（14 色；3 图层：`rack_bezel` / `blade_bays_and_leds` / `side_coolant_pipes`）。
- **`ups_power_array`（4 帧，`16×64`，`frametime = 3`，600ms 循环）**：中央 5 格竖排电量柱（底部琥珀备电段 + 上方 4 格翠绿主电量段）呈现自下而上的呼吸脉冲，左右市电（翠绿）/ 备电（琥珀）双路切换灯交替微闪（14 色；3 图层：`array_bezel` / `dual_source_lamps` / `battery_column`）。
- **`tensor_pretraining_cluster`（6 帧，`16×96`，`frametime = 2`，600ms 循环）**：巨型 8×6 张量矩阵监控窗内青色算力波峰与紧随其后的 LuV 品红梯度光点沿对角扫描整个网格，底部 Checkpoint 进度条逐格推进并在第 6 帧亮起金色提交闪烁（15 色；3 图层：`cluster_bezel` / `tensor_matrix_window` / `checkpoint_progress_bar`）。
- **`cloud_offload_node`（4 帧，`16×64`，`frametime = 3`，600ms 循环）**：左侧青色算力脉冲沿着向右上方倾斜的传输箭头逐帧推进至右上出口，右侧 Token 琥珀金产出主灯与副灯随算力抵达依次点亮并渐隐循环（15 色；3 图层：`node_bezel` / `upload_wave_screen` / `token_output_led`）。
- **`vram_storage_rack`（4 帧，`16×64`，`frametime = 3`，600ms 循环）**：左侧 4 层双列高密度 HBM 槽位按紫青读写波交错呼吸，右侧 2px 显存占用柱以 `5px → 7px → 8px → 6px` 紫青渐变平滑呼吸起伏（13 色；3 图层：`rack_bezel` / `hbm_slot_array` / `vram_usage_column`）。
- **`optical_fabric_switch`（4 帧，`16×64`，`frametime = 3`，600ms 循环）**：下方 4×3 密集光口矩阵中 12 个青色光口按交错相位轮流亮暗闪烁，顶部 8 格带宽负载条呈 `5 → 7 → 8 → 6` 格动态波动并在峰值点亮琥珀高负载尖端（13 色；3 图层：`switch_bezel` / `bandwidth_load_bar` / `optical_port_matrix`）。
- **`moe_router_rack`（6 帧，`16×96`，`frametime = 2`，600ms 循环）**：顶部路由拓扑小屏由主干节点分叉出 4 条独立专家路由支路，逐帧动态切换激活不同的青/品红/金分流路径并同步点亮下方对应的 4 枚模型槽状态灯（13 色；3 图层：`router_bezel` / `topology_screen` / `model_slot_lamps`）。
- **`ev_telemetry_arc_furnace`（4 帧，`16×64`，`frametime = 2`，400ms 循环）**：双石墨电极间电弧白青/金橙跳跃放电，下方熔池与右侧遥测条同步脉动（16 色；5 图层：`bezel_frame` / `furnace_chamber` / `graphite_electrodes` / `arc_plasma` / `telemetry_strip`）。
- **`ev_telemetry_assembler`（4 帧，`16×64`，`frametime = 3`，600ms 循环）**：龙门机械臂左右位移并下压点亮电蓝/青绿焊接火花，右侧遥测条同步脉动（16 色；4 图层：`bezel_frame` / `assembly_bay` / `gantry_and_work` / `telemetry_strip`）。
- **`iv_telemetry_circuit_assembler`（4 帧，`16×64`，`frametime = 2`，400ms 循环）**：双对向微贴装机械臂交替下探并在中心会师焊出青白光斑，下方 PCB 焊盘与顶灯同步亮起（16 色；4 图层：`bezel_frame` / `clean_bay` / `arms_and_pcb` / `telemetry_strip`）。
- **`iv_telemetry_laser_engraver`（4 帧，`16×64`，`frametime = 2`，400ms 循环）**：准直器射出竖直电蓝/青白激光束自左至中爆裂再到右扫过硅晶圆载台并留下一道刻蚀光迹，右侧遥测条同步脉动（16 色；4 图层：`bezel_frame` / `optical_chamber` / `optics_and_wafer` / `telemetry_strip`）。
- **`context_compressor`（6 帧，`16×96`，`frametime = 2`，600ms 循环，0.6.8）**：整张精灵表（含 Alpha 外轮廓）复用 `tensor_pretraining_cluster` 的 6 帧运行态并整体色相重着色为靛青/紫蓝压缩循环调（PIL 派生，无独立 `.aseprite`），预览底板同族沿用 GTCEu LuV 机壳。
- 全部 17 组动画的逐帧展开与首尾衔接检视见 [active_animations_sheet.png](textures/previews/active_animations_sheet.png)（0.6.8 第 18 组 `context_compressor` 尚未合入该检视表）。

### 7. 0.6.0 LuV 智算与训练资产说明（新增 2 物品 + 2 CTM 方块 + 4 主控）
- **LuV 冷板液冷计算刀片（`luv_liquid_blade`）**：沿用 `iv_compute_blade.aseprite` 的 `14×10` T 型热插拔刀片外轮廓，左侧手柄灯升级为冰青液冷状态灯，上部替换为一整块高光亮银 CNC 冷板，下部与右前缘盘绕暖铜管箍与高对比冰青冷却液 L 形回路（14 色，5 图层：`blade_outline` / `blade_chassis` / `silver_cold_plate` / `cyan_copper_pipes` / `gold_fingers`）。
- **开源主力权重模块（`open_weight_module`）**：独立八角形重型存储金库轮廓（顶部凸耳卡口 + 左右宽肩锁耳 + 重型底座），深蓝黑金属内腔外包左上受光亮金厚边装甲，中央压印青/品红交叉双螺旋张量核徽记与纯白高光焦点，在 `1×` 物品栏中与普通数据集、边缘芯片及 LoRA 插卡一眼区分（15 色，4 图层：`module_outline` / `gold_vault_armor` / `navy_weight_bay` / `tensor_helix_core`）。
- **LuV 冷板液冷机柜外壳（`liquid_rack_casing` / `liquid_rack_casing_ctm`）**：深灰黑冷板金属背板 + 双列垂直银灰冷却液歧管与冰青液流视窗，配合 8px 垂直抱箍节奏与 4×4 网格无缝对接，在 `3×3` / `T` / `L` 及大型立面中连成整面不间断的液冷歧管墙（13 色 ⊆ 16，3 图层：`metal_backplate` / `coolant_manifolds` / `cabinet_frame`）。
- **UPS 工业蓄电池柜外壳（`ups_battery_casing` / `ups_battery_casing_ctm`）**：暗炭灰双列重型电池仓门与铜栓总线柱 + 仅位于底边的 4px 周期琥珀/翠绿分段电量指示条，CTM 拼接时内部连成垂直电池仓矩阵，底边融合为连续不停断的配电电量灯带（12 色 ⊆ 16，3 图层：`battery_bays` / `charge_indicator_bar` / `cabinet_frame`）。
- **0.6.0 LuV 多方块主控预览底板**：全部 4 台 LuV 主控均保留外围 2px 100% 透明与一致冷钢左上光照，预览合成为基于 GTCEu `luv_machine_casing` 淡品红/紫粉金属调色的真实 LuV 机壳（见 [contact_sheet.png](textures/previews/contact_sheet.png) 与 [active_animations_sheet.png](textures/previews/active_animations_sheet.png)）。

### 8. 0.6.1 机房拓扑补完与模型注册表资产说明（新增 3 物品 + 2 CTM 方块 + 3 主控）
- **IV 4 TB HBM 显存条（`iv_hbm_module`）**：独立 `8×14` 竖长金属马甲内存条轮廓（顶部双散热护耳缺口 + 中央垂直冰蓝导热条 + 底部带防呆缺口的 2+3 组金手指），在轮廓与朝向上与横版 `14×10` 计算刀片及侧插针 LoRA 卡彻底区分（13 色，4 图层：`module_outline` / `metal_heatspreader` / `ice_blue_thermal_bar` / `gold_fingers`）。
- **LuV 16 TB 液冷 HBM 显存条（`luv_hbm_module`）**：与 `iv_hbm_module.aseprite` 保持 Alpha 外轮廓逐像素一致，马甲升级为深紫青阳极散热装甲，中脊嵌入高亮青色蛇形液冷微管回路，底部升级为高对比亮金金手指（14 色，4 图层：`module_outline` / `violet_teal_armor` / `cyan_microtubes` / `bright_gold_fingers`）。
- **越狱补丁卡（`jailbreak_card`）**：`12×14` 左上斜切角 + 右侧键槽缺口 + 底部双宽金手指的黑金/暖红破译数据卡廓形，顶部饰有高对比暖红警示条，中央压印已弹开锁梁并贯穿亮红/白金锯齿裂纹的解锁徽标（12 色，4 图层：`card_outline` / `obsidian_crimson_body` / `gold_security_trim` / `cracked_unlock_emblem`）。
- **42U 显存/权重机柜外壳（`vram_rack_casing` / `vram_rack_casing_ctm`）**：深靛蓝金属背板内排布高密度银灰 HBM 芯片阵列（4×4 偏移网格）并穿插细微紫/青双色内存通道轨，CTM 拼接时连成一整面连续高密度显存墙，与银白竖管为主的冷板液冷机柜在色调与结构肌理上明显区分（15 色，4 图层：`indigo_backplate` / `hbm_array_modules` / `purple_cyan_channels` / `cabinet_frame`）。
- **高速光交换机外壳（`optical_switch_casing` / `optical_switch_casing_ctm`）**：哑光深黑金属背板配合 4 行错位高密度青/琥珀双孔光纤跳线端口阵，CTM 拼接为整面无缝光交换背板（13 色，3 图层：`matte_backplate` / `optical_port_matrix` / `cabinet_frame`）。
- **0.6.1 LuV 多方块主控（`vram_storage_rack` / `optical_fabric_switch` / `moe_router_rack`）**：全部 3 台主控均保持外围 2px 100% 透明与一致冷钢左上光照，预览合成于基于 GTCEu `luv_machine_casing` 淡品红/紫粉金属调色的 LuV 机壳（见 [contact_sheet.png](textures/previews/contact_sheet.png)、[ctm_preview.png](textures/previews/ctm_preview.png) 与 [active_animations_sheet.png](textures/previews/active_animations_sheet.png)）。

### 9. 0.6.6 四领域遥测、合并 LoRA 与红队扩展资产说明（新增 13 物品 + 4 遥测单方块机）
- **冶金遥测五件套（`metallurgy_telemetry_log` / `high_purity_metallurgy_dataset` / `metallurgy_edge_chip` / `aligned_metallurgy_edge_chip` / `metallurgy_lora_card`）**：严格复用矿处/化工系列的同构轮廓（`12×14` 切角日志卡、`12×12` 金框光盘盒、`14×12` 陶瓷基板芯片、`10×14` 侧排针 LoRA 卡）与分层结构，主题色板切换为高热**熔橙 / 琥珀金**（`#FFF5B8` / `#FF9E22` / `#EB4E0E` / `#AD2207`）；日志、高纯数据集与 LoRA 卡以**开放式铸铁熔炼坩埚与白热熔融金属**作为领域徽标，边缘芯片采用与矿处 `/` 相反的 `\` 热熔斜纹，已对齐版复用 `alignment_shield_seal` 青绿校验盾标（≤16 色），与矿处黄赭矿石在 `1×` 物品栏下一眼区分。
- **装配遥测五件套（`assembly_telemetry_log` / `high_purity_assembly_dataset` / `assembly_edge_chip` / `aligned_assembly_edge_chip` / `assembly_lora_card`）**：严格复用同构轮廓与分层结构，主题色板切换为冷峻**电蓝 / 青绿**（`#D4FFFF` / `#45D2FF` / `#1E82F0` / `#16C9A6` / `#0F4C9E`）；日志、高纯数据集与 LoRA 卡以**龙门精密机械爪挟持发光电路核心**作为领域徽标，边缘芯片采用直角弯折的电蓝 PCB 走线纹路，与化工翠绿烧瓶形成明确色相与几何区分（≤16 色）。
- **合并 LoRA 卡（`merged_lora_card`）**：保留 LoRA 卡右侧 4 针金手指与竖版扩展卡识别语言，加宽双层深紫黑 PCB 槽体（`12×14`）以体现「两卡合一」，内部压印**金紫双色交融双翼核心**与纯白融合焦斑（13 色，4 图层：`card_outline` / `dual_pcb_body` / `gold_trim_and_pins` / `fusion_dual_core`）。
- **闭源线索（`closed_source_clue`）**：`13×12` 右上斜切翻角黑盒机密档案板轮廓（黑曜石深紫暗体 + 高对比霓虹金/洋红警示切角与底条 + 发光霓虹青钥匙孔与脱敏密文短线），营造「从黑盒闭源模型中撬出的机密线索」高对比霓虹警示感（11 色，4 图层：`clue_outline` / `blackbox_dossier` / `neon_warning_trim` / `decrypted_eye_clue`）。
- **越狱碎片（`jailbreak_fragment`）**：独立斜向锋锐断裂棱晶碎片廓形（主棱晶配合双微粒飞溅碎屑），深紫黑曜石晶面中贯穿白青/霓虹洋红/警示金闪电裂纹，与 `jailbreak_card` 及 `corrupted_noise` 在轮廓与材质上一眼区分（9 色，4 图层：`shard_outline` / `obsidian_crystal_body` / `neon_warning_fracture` / `floating_splinter`）。
- **4 台遥测单方块正面覆盖（`ev_telemetry_arc_furnace` / `ev_telemetry_assembler` / `iv_telemetry_circuit_assembler` / `iv_telemetry_laser_engraver`）**：均保留外围 2px 100% 透明与一致冷钢左上光照，延续 `telemetry_ore_washer` 与 `telemetry_chemical_reactor` 建立的「左侧主机仓（`x=2..10`）+ 右侧双段遥测副条（`x=11..13`，上青色链路灯 + 下领域指示灯）」家族构图语言；每台配备 4 帧（`16×64`）运行态动画精灵表及 `.png.mcmeta`，预览分别叠加在 GTCEu EV 钛紫与 IV 钨钢蓝真实机壳上（见 [contact_sheet.png](textures/previews/contact_sheet.png) 与 [active_animations_sheet.png](textures/previews/active_animations_sheet.png)）。

### 10. 0.6.8 闭源蒸馏、GRPO 与 KV Cache 资产说明（新增 2 物品 + 1 主控动画，均为既有资产色相重着色）

- **水印合成数据集（`watermarked_synthetic_dataset`）与蒸馏合成数据集（`distilled_synthetic_dataset`）**：两者均严格复用 `clean_dataset.aseprite` 的 `12×12` 金框光盘盒 Alpha 轮廓（逐像素一致），仅做整体色相重着色——水印版偏**品红/紫罗兰水印织纹**（hue +70 并叠加深色斜纹水印条），蒸馏版为**亮青/天蓝高纯提纯调**（hue +150 并整体提亮），在 `1×` 物品栏与原版清洁数据集及高纯数据集一眼区分。派生过程为脚本化 PIL 色相变换，未新增独立 `.aseprite` 源文件。
- **上下文压缩机主控（`context_compressor`）**：待机 `overlay_front.png` 与 6 帧运行态 `overlay_front_active.png`（`16×96`，`frametime = 2`，600ms 循环，含 `.png.mcmeta`）整张复用 `tensor_pretraining_cluster` 系列贴图的 Alpha 轮廓并重着色为靛青/紫蓝调（PIL 派生，无独立 `.aseprite`），预览底板沿用 GTCEu LuV 淡品红/紫粉机壳。
- **0.6.8 资产均未合入既有预览表**：`contact_sheet.png`、`active_animations_sheet.png` 为手工合成预览，0.6.7 鲸娘大屏与 0.6.8 的 4 张新贴图暂未合入，后续如需可直接以本节路径重合成。
