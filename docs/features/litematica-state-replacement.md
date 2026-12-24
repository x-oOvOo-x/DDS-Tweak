# Litematica 方块状态保留替换 / State-preserving replacement

## 使用 / Usage

在 DDS Tweak 的「联动」页签 Litematica 分组启用 `litematicaReplacePreserveState`（默认关闭），再使用 Litematica 的 Replace Block 工具。该功能按源方块种类匹配，并在属性集合及取值兼容时保留原有状态，例如楼梯的朝向、形状和含水状态。操作修改真实世界，不修改投影文件。涉及空气的任一方向替换直接使用 Litematica 原生逻辑；其余涉及方块实体或不兼容属性的增强替换不受支持。

Enable `litematicaReplacePreserveState` under Integrations → Litematica (off by default), then use Litematica's Replace Block tool. It replaces the source block type while retaining compatible state properties, such as stair orientation, shape and waterlogging. It changes the real world, not the schematic file. Replacement involving air in either direction uses native Litematica behavior; enhanced replacement involving block entities or incompatible property sets otherwise remains unsupported.

## 兼容范围 / Compatibility

| Minecraft | Litematica |
| --- | --- |
| 1.21.11 | 0.26.10–0.26.17 |
| 26.1.2 | 0.27.8–0.27.15 |
| 26.2 | 0.28.2–0.28.9 |
| 26.3 | 0.29.0–0.29.2 |
| 26.4 | 0.30.0 |

需要安装对应的 Litematica 和其要求的 MaLiLib 版本。未支持的组合不会显示此选项。多人服务器仍需满足原生替换命令的权限和限制；多状态替换使用 Litematica 的命令任务，支持原生 WorldEdit 路径，但不会通过 Servux 获得额外权限。标准多人填充使用客户端已加载区块的观察结果缩减命令；网络同步延迟或其他玩家修改可能导致漏替换。必要时复查选区并再次执行。非 strict 模式或相邻方块更新可能改变最终状态。

Install the corresponding Litematica and its required MaLiLib. Unsupported combinations hide the option. Multiplayer replacement respects existing server command permissions and limits. Multi-state replacement uses Litematica's command task, including its WorldEdit route, without granting additional Servux permissions. Client-side observations reduce standard fill commands; network delay or concurrent changes may leave some blocks unchanged. Inspect the selection and repeat if needed. Non-strict execution or neighbor updates may change the resulting state.
