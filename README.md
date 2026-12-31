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

机器继承 [NetworkDeviceBlock](src/main/java/neuvillette/machinenet/block/NetworkDeviceBlock.java)，通过 `canConnectCable` 指定可接线面。机器可接入多个网络，不会把它们连通。在服务端调用 `NetworkNode.getNetworkIds(level, pos, state)` 可获得去重后的 ID 数组。两台机器在同一维度且至少共享一个 ID 时，就接入了同一张网络。

服务端和客户端安装 Jade 后，准星指向网线或机器即可查看网络 ID。没有接线的机器会显示“未连接”。不安装 Jade 也能使用网络功能。

## Gradle 目录

在本机 Windows 上，项目的 `gradlew.bat` 和 Git Bash 的 `./gradlew` 使用 `E:\code\MachineNet\gradle` 作为 `GRADLE_USER_HOME`，存放 Gradle 发行版、依赖和 Minecraft 开发资源。该设置仅对本次 Wrapper 调用生效。其他机器没有 `E:\code\MachineNet` 时沿用原有 Gradle 设置。

仓库中的 `gradle/wrapper/` 保存启动器及其版本配置，项目构建缓存位于 `.gradle/`。

### IntelliJ IDEA

打开项目根目录，使用 Gradle 导入。在 **Settings → Build, Execution, Deployment → Build Tools → Gradle** 中选择 Gradle Wrapper，Gradle JVM 选择 JDK 21。IDEA 同步时会直接调用 Gradle，如需共用命令行缓存，将 **Gradle user home** 设为 `E:\code\MachineNet\gradle`。同步完成后可从 Gradle 工具窗口运行 `runClient`。

## 从哪里开始

- [MachineNet.java](src/main/java/neuvillette/machinenet/MachineNet.java) 是模组入口。启动成功时日志中会出现 `MachineNet loaded`。
- [gradle.properties](gradle.properties) 定义版本号、模组 ID、名称、包组和许可证。修改模组 ID 时同步更新 `MachineNet.MOD_ID`。
- [neoforge.mods.toml](src/main/templates/META-INF/neoforge.mods.toml) 是模组元数据模板，由构建和 IDE 同步任务填充。
