# MachineNet

Minecraft 1.21.1 的 NeoForge 模组，模组 ID 为 `machinenet`。开发使用 JDK 21、NeoForge 21.1.264、ModDevGradle 2.0.148 和 Gradle Wrapper 9.2.1。

## 快速开始

在项目根目录打开 PowerShell，确认 `java -version` 和 `javac -version` 都是 21，然后启动开发客户端。

```powershell
.\gradlew.bat runClient
```

| 命令 | 用途 |
| --- | --- |
| `.\gradlew.bat build` | 编译并打包到 `build/libs/` |
| `.\gradlew.bat runClient` | 启动开发客户端，在模组列表里查看 MachineNet |
| `.\gradlew.bat runServer` | 启动无界面开发服务器，首次运行需阅读并自行决定是否接受 Minecraft EULA |
| `.\gradlew.bat runData` | 运行数据生成器，输出到 `src/generated/resources/` |

## 网络 ID

同一维度内，六个方向相邻的网线共享网络 ID。接通两张网络或拆线导致网络分裂时，较大的一侧保留原 ID。服务端只统计已加载区块，区块重新加载或重启世界后 ID 可能变化。

机器继承 [NetworkDeviceBlock](src/main/java/neuvillette/machinenet/block/NetworkDeviceBlock.java)，通过 `canConnectCable` 指定可接线面。机器会合并这些面上网线所属的网络，与所有接入的网线共用一个网络 ID。相邻机器需要通过网线连接。拆除机器或断开接线面后，失去连通的网线会重新分成独立网络。

在服务端调用 `NetworkNode.getNetworkId(level, pos)` 可获得当前网络 ID，未连接时返回 `0`。同一维度中，网络 ID 相同且非零的机器属于同一张网络。

服务端和客户端安装 Jade 后，准星指向网线或机器即可查看网络 ID。没有接线的机器会显示“未连接”。不安装 Jade 也能使用网络功能。

## 机器自动申请局域网 IP

普通网络机器放置时，如果没有局域网 IP，会立即向当前网络登记的交换机申请地址。未接线、找不到交换机或地址池已满时，服务端每隔 10 tick 重试一次，拿到地址后停止。交换机沿用下方的默认地址规则。

新增普通机器时，继承 `NetworkDeviceBlock`，并将方块加入 `MachineNet.NETWORK_DEVICE` 的有效方块列表。机器通过 `getLanIpAddress()` 读取当前地址，区块重新加载后可按坐标从交换机取回原地址。

## 交换机

每个网络只登记一台交换机。首台接入的交换机自动获得局域网 IP `192.168.1.1`。先放交换机再接线时，接线后才分配地址。接入第二台时，原交换机保留登记，第二台不分配默认地址，Jade 会用红字显示“错误：当前网络已有交换机”。拆除或断开已登记的交换机后，仍在该网络中的下一台自动接替并获得该地址。

网络合并时优先保留沿用原 ID 的网络所登记的交换机，拆分后各网络分别登记。登记表随区块加载重建，区块卸载时移除相关登记。重启后如果仍有多台交换机，登记顺序取决于加载和接线顺序。

在服务端主线程中，同一存档的所有维度共享 `SwitchRegistry`。不同维度可能有相同的网络 ID，查询时传入目标维度。

```java
SwitchRegistry registry = SwitchRegistry.get(server);
GlobalPos position = registry.getSwitchPosition(dimension, networkId);
NetworkDeviceBlockEntity device = SwitchRegistry.getSwitchEntity(server, dimension, networkId);
long registeredId = registry.getNetworkId(GlobalPos.of(dimension, blockPos));
```

位置和实体查询未命中时返回 `null`，实体查询不会加载区块。按位置反查时，未登记的交换机返回 `0`。要查看冲突交换机实际接入的网络，仍可调用 `NetworkNode.getNetworkId(level, pos)`。

每台交换机有独立的局域网地址表。在服务端调用 `device.allocateLanIpAddress(pos)`，传入同维度机器的方块坐标。已有记录时直接返回原 IP，否则从 `192.168.1.2` 到 `192.168.1.254` 依次查找并记录第一个空闲地址。设备不是交换机或没有可分配的地址时返回 `null`。

调用 `device.getLanAddressTable().record(ip, pos)` 可手动记录局域网 IP 和坐标。IP 或坐标重复时以最新记录为准。地址表保存在交换机方块实体的 `LanAddressTable` NBT 标签中，重新加载区块或重启世界后会自动恢复。

## Gradle 目录

在本机 Windows 上，项目的 `gradlew.bat` 和 Git Bash 的 `./gradlew` 使用 `E:\code\MachineNet\gradle` 作为 `GRADLE_USER_HOME`，存放 Gradle 发行版、依赖和 Minecraft 开发资源。该设置仅对本次 Wrapper 调用生效。其他机器没有 `E:\code\MachineNet` 时沿用原有 Gradle 设置。

仓库中的 `gradle/wrapper/` 保存启动器及其版本配置，项目构建缓存位于 `.gradle/`。

### IntelliJ IDEA

打开项目根目录，使用 Gradle 导入。在 **Settings → Build, Execution, Deployment → Build Tools → Gradle** 中选择 Gradle Wrapper，Gradle JVM 选择 JDK 21。IDEA 同步时会直接调用 Gradle，如需共用命令行缓存，将 **Gradle user home** 设为 `E:\code\MachineNet\gradle`。同步完成后可从 Gradle 工具窗口运行 `runClient`。

## 从哪里开始

- [MachineNet.java](src/main/java/neuvillette/machinenet/MachineNet.java) 是模组入口。启动成功时日志中会出现 `MachineNet loaded`。
- [gradle.properties](gradle.properties) 定义版本号、模组 ID、名称、包组和许可证。修改模组 ID 时同步更新 `MachineNet.MOD_ID`。
- [neoforge.mods.toml](src/main/templates/META-INF/neoforge.mods.toml) 是模组元数据模板，由构建和 IDE 同步任务填充。
