# AI 辅助课堂同伴互评工具（Java 桌面版）

《软件构造》课程设计个人项目。Swing + FlatLaf + MigLayout + JDBC + MySQL + Maven + JUnit 5，AI 只提供参考意见，打分权始终在学生手中。

界面参考 Adobe Spectrum / Vercel Geist 设计体系：左侧导航、卡片化内容、统一的设计令牌（`gui/Ui.java`）和自适应 MigLayout 布局，纯 Java、Windows / Linux / macOS 一致。

## 快速开始

### 环境要求
- JDK 17+
- Maven 3.8+
- MySQL 8.x（首次启动自动建表；也可手工执行 `src/main/resources/db/schema.sql`）

### 编译、测试、打包
```bash
mvn -q test            # 运行全部 JUnit 测试（DAO/业务集成测试使用 H2 内存库，无需 MySQL）
mvn -q package -DskipTests   # 打包 -> target/peer-review.jar（胖 jar）
```
可选：在真实 MySQL 上跑集成测试（默认跳过）：
```bash
mvn -Dtest=MySqlIntegrationTest \
    -Dpr.mysql.url="jdbc:mysql://127.0.0.1:3306/peer_review_it?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai" \
    -Dpr.mysql.user=root -Dpr.mysql.password=你的口令 test
```

### 运行
```bash
java -jar target/peer-review.jar
```
首次启动会在运行目录生成 `config/app.properties`（数据库、AI 接口、评分策略等配置），并自动 `CREATE DATABASE / CREATE TABLE`、导入示例数据。若 MySQL 口令不为空，请修改 `db.password` 后重新启动。

示例账号（`db.seed=true` 时自动导入）：教师 `teacher`，学生 `s01`~`s06`，口令均为 `123456`。

演示 / 截图模式（跳过登录直接以指定账号进入，便于课堂演示）：
```bash
java -Dpr.demo=teacher -Dpr.demo.tab=stats -jar target/peer-review.jar
```

### 接入大模型
编辑 `config/app.properties`：
```properties
ai.enabled=true
ai.base-url=https://api.openai.com/v1      # 任意 OpenAI 兼容接口
ai.api-key=sk-xxxx
ai.model=gpt-4o-mini
```
不配置 Key 时程序自动使用“离线模拟意见”，不影响人工互评流程。

## 目录结构
```
src/main/java/edu/peerreview
├── App.java                 入口：配置 -> 日志 -> 数据库检查 -> 登录 -> 主窗口
├── config/AppConfig         本地配置文件（单例）
├── model/                   实体：User, Course, Assignment, RubricItem, Submission, ReviewTask, ReviewRecord
├── dao/                     JDBC 数据访问：ConnectionManager(单例), 各表 DAO, DbInitializer
├── rule/                    评分规则引擎：ScoringStrategy(策略模式) 及两种实现
├── service/                 业务层：认证、课程、作业、提交、随机分配、互评、统计、正则检索
│   └── filter/TaskFilters   表驱动多条件过滤
├── ai/                      AI 辅助：AiClient 接口、OpenAI 兼容客户端、离线模拟
├── util/                    自制工具类：FileUtil, CsvUtil, RegexUtil, ValidationUtil, AppLogger
└── gui/                     Swing + FlatLaf 界面：Ui 设计系统、Icons SVG 图标、侧边导航主窗口、教师端 8 个页面、学生端 3 个页面、三步式评审窗口
src/test/java                JUnit 5 测试（单元 + H2 集成）
docs/                        课程设计报告、用户手册、测试说明、UML
```

## 文档
- [课程设计报告](docs/课程设计报告.md)
- [用户使用手册](docs/用户手册.md)
- [测试说明](docs/测试说明.md)
- UML 源文件：`docs/uml.puml`（PlantUML）
