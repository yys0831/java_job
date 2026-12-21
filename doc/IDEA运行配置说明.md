# 在 IntelliJ IDEA 里运行本项目（配置说明）

> 适用环境：Windows + IntelliJ IDEA 2023.3.2（中文汉化版）+ JDK 8 + Maven 3.9.9 + MySQL 8
> 记录时间：2026-09-20　　本文所有命令与结果均为本机实测。

---

## 一、问题现象与根因

### 现象

用 IDEA 打开 `E:\毕业项目设计\java_job` 后：

- `server/src/main/java` 下几乎所有 `import org.springframework...`、`import com.baomidou...` **全部标红**；
- 项目树里**看不到「外部库」**（没有 Maven 依赖）；
- 点运行报「找不到主类」或「类路径为空」；
- 但**同样的代码用命令行 `mvn` 构建、启动、调接口全部正常**。

### 根因（已定位）

**IDEA 把这个仓库当成了「普通 Java 项目」导入，从来没有识别过 Maven。**

证据（修复前的 `.idea` 文件内容）：

| 文件 | 内容 | 说明 |
|---|---|---|
| `.idea/java_job.iml` | `type="JAVA_MODULE"`，只有一个内容根 + 继承的项目 JDK | **零依赖库**，所以满屏找不到符号 |
| `.idea/modules.xml` | 只注册了上面这一个纯 Java 模块 | — |
| `.idea/workspace.xml` | **没有 `MavenProjectsManager` 组件** | 等于"从没导入过 Maven" |
| `.idea/compiler.xml` / `encodings.xml` | **不存在** | 编译目标、编码都是默认值 |

**为什么会这样**：真正的 `pom.xml` 在 `server/` 子目录里，而 **IDEA 打开文件夹时只在「根目录」找 `pom.xml`**。
根目录没有，它就退化成普通 Java 项目，子目录里的 `server/pom.xml` 完全被忽略。

> 从 `workspace.xml` 还能看到当时的痕迹：`last_opened_file_path = E:/毕业项目设计/java_job`
> （打开的是**根目录**），且 `settings.editor.selected.configurable = MavenSettings`
> （说明当时已经在翻 Maven 设置页想救，但方向不对——问题不在 Maven 路径，而在工程没被识别）。

### 关键结论

**代码、依赖、数据库全都没问题，纯粹是 IDEA 的「工程识别」问题。**
修复前用命令行验证过：`mvn clean compile` = BUILD SUCCESS，接口冒烟 35/35 通过。

---

## 二、已经做的修复

### 1. 新增根目录聚合 `pom.xml`（← 根因修复，最关键）

在仓库根目录 `E:\毕业项目设计\java_job\pom.xml` 新增一个**聚合工程**（`packaging=pom`），
把 `server` 声明为它的子模块：

```xml
<groupId>com.gk</groupId>
<artifactId>java-job-aggregator</artifactId>
<packaging>pom</packaging>
<modules>
    <module>server</module>
</modules>
```

这样 IDEA 打开根目录时能**立刻识别为 Maven 聚合工程**，自动导入 `server` 模块并拉齐依赖。

**它不改变任何构建行为**：

- `server/pom.xml` 仍然是独立的、可直接构建的工程；
- `start-backend.bat` 用 `mvn -f server\pom.xml` 显式指定，不受影响；
- 附带好处：在根目录执行 `mvn clean package` 也能构建后端。

> 这个文件**会进版本库**（`pom.xml` 没被 gitignore），所以换电脑、重新 clone、交给老师评审时，
> 靠的就是它 —— IDEA 一打开就自动认出是 Maven 工程。这才是长期有效的修复。

### 2. 修正 `.idea` 配置

| 文件 | 改动 |
|---|---|
| `.idea/modules.xml` | 清空那个错误的「纯 Java 模块」注册，交给 Maven 导入自动生成正确模块 |
| `.idea/java_job.iml` | 移走（备份为 `.workbuddy/backup/idea-before-fix/java_job.iml.removed`） |
| `.idea/workspace.xml` | 注册 Maven 工程（根 `pom.xml`）；指定 Maven 主路径 `D:\apache-maven-3.9.9`、用户设置文件、导入用 JDK = `1.8` |
| `.idea/compiler.xml` | **新增**：编译目标 1.8 + **启用注解处理**（Lombok 需要，否则 `@Data` 生成的 getter/setter 全报错） |
| `.idea/encodings.xml` | **新增**：全项目 UTF-8（不设的话中文 Windows 上可能按 GBK 读，中文注释与数据乱码） |
| `.idea/misc.xml` | 未改：项目 SDK 已是 `1.8`，语言级别 `JDK_1_8`，本来就对 |

### 3. 备份与回退

原 `.idea` 已**完整备份**：

```
E:\毕业项目设计\java_job\.workbuddy\backup\idea-before-fix\.idea\
```

要回退，把该目录内容覆盖回 `.idea\` 即可。
（`.idea` 本身被根目录 `.gitignore` 忽略，不进版本库，所以这些改动只影响本机。）

---

## 三、怎么跑起来

### 第 1 步：完全退出 IDEA 再重新打开

> ⚠️ **必须先退出 IDEA**。改之前 IDEA 是开着的，它内存里还留着"普通 Java 项目"的旧状态，
> 关闭时会把我改的 `.idea` 文件覆盖回去。**完全退出（不是关标签页）**，再重新打开，
> 新配置才会生效。

- 菜单：**文件 → 退出**（或直接关掉 IDEA 主窗口）
- 然后重新打开：**文件 → 打开 → 选择 `E:\毕业项目设计\java_job` → 确定**

### 第 2 步：等 Maven 自动导入

重新打开后，IDEA 右下角会出现进度条，自动导入 Maven 依赖。
本机依赖已全部缓存在 `D:\apache-maven-3.9.9\repository`，**基本是离线的，很快（约半分钟）**。

导入成功的标志：

- 项目树里能展开 `server → src/main/java`，**不再满屏红字**；
- 左侧项目树底部出现 **「外部库」/ External Libraries**，里面是 `Maven: org.springframework...` 之类的依赖；
- 左侧边栏出现 **Maven** 工具窗口，里面有 `java-job`（聚合）和 `server` 两个节点。

### 第 3 步：运行后端（端口 9200）

**方式 A —— 用项目里已经预置好的运行配置（推荐）**

右上角运行配置下拉框里已有 **「后端 SpringBoot（9200）」**，选中后点绿色 ▶ 即可。

**方式 B —— 第一次自己创建**

1. 打开 `server/src/main/java/com/gk/study/MySpringApplication.java`
2. 在 `public static void main(String[] args)` 这一行的**行号左边**，点**绿色三角形 ▶**
3. 选 **「运行 'MySpringApplication'」**

控制台出现下面这行就是启动成功：

```
Started MySpringApplication in x.xxx seconds
```

后端地址：<http://127.0.0.1:9200/api>　　接口文档：<http://127.0.0.1:9200/api/doc.html>

### 第 4 步：运行前端（端口 3000）

> ⚠️ 本项目是**前后端分离**，前端是**另一个独立进程**，必须单独启动。
> 只起后端的话，网页打不开；即使打开也是空列表（前端 `BASE_URL` 直连 9200，没配代理）。

**方式 A —— 用项目里已经预置好的运行配置（推荐）**

运行配置下拉框里选 **「前端 Vite dev（3000）」** → 点绿色 ▶。
它执行的就是 `web/package.json` 里的 `npm run dev`。

> 下拉框里还有一个 **「一键启动（后端+前端）」**（复合配置，Compound），
> 选它点一次 ▶ 会**同时**把后端和前端拉起来，适合日常开发。

**方式 B —— 命令行**

```bash
cd E:\毕业项目设计\java_job\web
npm run dev          # 依赖已装好，实测约 1.2 秒就绪
```

**方式 C —— 双击脚本**

根目录 **`一键启动.bat`**：先探测端口（已在跑的服务自动跳过），
两个服务都就绪后才打开浏览器，最多等 180 秒。

前端地址：<http://127.0.0.1:3000/index>　　后台入口：<http://127.0.0.1:3000/adminLogin>

> ⚠️ **A / B / C 三种方式不要同时用**，3000 和 9200 端口会互相抢占。
> 同一时刻只选一种。

### 运行配置一览（共 3 个）

三个都放在 `.idea/runConfigurations/`，属于 IDEA 的**共享配置**（跟项目走，不是本机私有）：

| 配置名 | 类型 | 做什么 |
|---|---|---|
| **后端 SpringBoot（9200）** | Spring Boot | 启动 `com.gk.study.MySpringApplication`，模块 `study`，已带 `-Dfile.encoding=UTF-8` |
| **前端 Vite dev（3000）** | npm | 在 `web/` 目录下执行 `npm run dev` |
| **一键启动（后端+前端）** | Compound 复合 | 点一次 ▶ 同时拉起上面两个 |

> 「一键启动」只是把前两个**组合**起来，本身不启动任何服务，
> 所以**不要把它当成"第三个服务"** —— 实际只有两个进程。

### 怎么删掉多余的运行配置

第一次用行号左边的 ▶ 跑主类时，IDEA 会**自动生成**一个名为 `MySpringApplication` 的配置
（属性 `nameIsGenerated="true"`），它和「后端 SpringBoot（9200）」指向同一个主类，属于重复项。
项目里已经清掉，正常情况下不会再出现在下拉框里。

如果它又冒出来、或者你想删别的配置：

1. 运行配置下拉框 → **「编辑配置...」**
2. 左侧**选中**要删的那个配置
3. 点左上角 **「−」** → 再点 **确定**

> ⚠️ 记一个坑：`MySpringApplication` 这类**自动生成的配置**记在 `.idea/workspace.xml` 里，
> 而 **`workspace.xml` 由 IDEA 独占**。IDEA 开着的时候从外部改它，退出时很可能被覆盖回去
> ⇒ **删配置走界面点「−」最可靠**。
> 相反，`.idea/runConfigurations/*.xml` 是共享配置，外部改动能被 IDEA 正确加载。

---

## 四、如果第 2 步没有自动导入（保底方案）

只要做**一次右键**即可，之后永久生效：

1. 在左侧项目树里找到 **`server/pom.xml`**
2. **右键 → 「添加为 Maven 项目」**（英文是 Add as Maven Project）

   > 如果右键菜单里没有这一项：点左侧边栏的 **Maven** 工具窗口
   > （没有的话：**视图 → 工具窗口 → Maven**），点 **「+」** → 选中 `server/pom.xml`。
3. 等右侧进度条跑完，再按第 3 步运行。

**如果依赖报错 / 下载失败**，手动触发一次重新导入：

- Maven 工具窗口左上角点 **「重新加载所有 Maven 项目」**（循环箭头图标）；
- 或：**设置 → 构建、执行、部署 → 构建工具 → Maven**，确认：
  - **Maven 主路径**：`D:\apache-maven-3.9.9`
  - **用户设置文件**：`D:\apache-maven-3.9.9\conf\settings.xml`
  - 勾选 **「离线工作」** 也可以（本地仓库依赖齐全，离线更快）

---

## 五、常见问题对照表

| 现象 | 原因 | 怎么修（中文菜单） |
|---|---|---|
| 满屏 `找不到符号 org.springframework` | 工程没被识别成 Maven | 见第四节「添加为 Maven 项目」 |
| 找不到 `getXxx()` / `setXxx()`（Lombok 报错） | 没启用注解处理 | **设置 → 构建、执行、部署 → 编译器 → 注解处理器 → 勾选「启用注解处理」**（本项目已预置，若仍报错再手动确认一次） |
| 编译报 `不支持发行版本 17` / `类文件版本 61.0` | 模块 SDK 被设成了 17 | **文件 → 项目结构 → 项目 → SDK 选 `1.8`**；再点 **模块 → server → 语言级别选 `8`** |
| 编译报 `LombokProcessor cannot access class com.sun.tools.javac...` | 用 JDK 17 跑 Lombok | 同上，SDK 必须回到 **1.8**（`E:\jdk\jdk8u502-b07`） |
| 中文注释 / 中文数据乱码 | 编码不是 UTF-8 | **设置 → 编辑器 → 文件编码 → 三处都选 `UTF-8`**（本项目已预置 `encodings.xml`） |
| 启动报 `Communications link failure` / 连不上数据库 | MySQL 没启动 | 启动 MySQL 服务（本机服务名 `mysql9`，端口 3306） |
| 启动报 `Port 9200 was already in use` | 端口被占（多半是上一次的后端没关干净） | 任务管理器结束残留 `java.exe`；或改 `application.yml` 里的 `server.port` |
| 启动报 `bind` 失败 / `WinError 10013` | 端口落在 Windows 保留区间 | 换端口前先 `netsh int ipv4 show excludedportrange protocol=tcp` 确认 |
| 接口 404 | 忘了上下文根 | 所有后端接口都带前缀 **`/api`**，如 `/api/thing/list` |

---

## 六、本机环境清单（实测）

| 项 | 值 |
|---|---|
| IDEA | IntelliJ IDEA 2023.3.2（`D:\Program Files\JetBrains\IntelliJ IDEA 2023.3.2`），已装中文语言包 |
| 项目 SDK | `1.8` → `E:\jdk\jdk8u502-b07`（Eclipse Temurin 1.8.0_502） |
| Maven | `D:\apache-maven-3.9.9`；设置文件 `D:\apache-maven-3.9.9\conf\settings.xml` |
| Maven 本地仓库 | `D:\apache-maven-3.9.9\repository`（**不是**默认的 `~/.m2`） |
| 后端 | Spring Boot 2.5.5 + MyBatis-Plus 3.5.2，端口 **9200**，上下文根 **`/api`** |
| 前端 | Vite + Vue3，端口 **3000** |
| 数据库 | MySQL `127.0.0.1:3306`，库名 `java_job`，账号 `root` / `123456` |
| 上传目录 | `E:\毕业项目设计\java_job\server\upload` |
| 日志目录 | `E:\毕业项目设计\java_job\server\logs` |

**构建与运行实测记录（2026-09-20）：**

```
# 根目录聚合构建（新增的 pom.xml 生效）
mvn -o -B -DskipTests clean package
  → Reactor Summary: springdemo SUCCESS [26.8s] / java-job SUCCESS [0.3s]
  → BUILD SUCCESS，总耗时 27.3s
  → 产物 server/target/study-0.0.1-SNAPSHOT.jar（47 MB）

# 启动后端
  → Started MySpringApplication in ~4s
  → 接口冒烟：共 35 项检查，失败 0 项，全部通过 ✓
```

> 说明：IDEA 里"点绿三角运行"用的是 `target/classes` + Maven 依赖类路径，
> 与上面这次实测用的类路径**完全等价**，所以 IDEA 里能跑出同样的结果。
