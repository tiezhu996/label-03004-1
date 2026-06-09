# 项目结构说明

## 1. 整体架构

```
┌─────────────────────────────────────────────────────────────────┐
│                         用户界面层                               │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │              Vue3 + Element Plus + ECharts               │   │
│  │  ┌─────────┐ ┌─────────┐ ┌─────────┐ ┌─────────┐        │   │
│  │  │ 仪表盘  │ │ 设备管理 │ │ 控制策略 │ │ 报表分析 │        │   │
│  │  └─────────┘ └─────────┘ └─────────┘ └─────────┘        │   │
│  └─────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────┘
                              │ HTTP/REST
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                         后端服务层                               │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │              Spring Boot 3 + MyBatis-Plus                │   │
│  │  ┌─────────┐ ┌─────────┐ ┌─────────┐ ┌─────────┐        │   │
│  │  │Controller│ │ Service │ │Scheduler│ │ Mapper  │        │   │
│  │  └─────────┘ └─────────┘ └─────────┘ └─────────┘        │   │
│  └─────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────┘
                              │ JDBC
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                         数据存储层                               │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │                      MySQL 8.0                           │   │
│  └─────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────┘
```

## 2. 目录结构

```
label-03004/
├── docker-compose.yml          # Docker编排配置
├── README.md                   # 项目说明
├── test-api.ps1               # API测试脚本
│
├── docs/                       # 文档目录
│   ├── project_design.md      # 设计文档
│   ├── technical_parameters.md # 技术参数说明
│   ├── user_manual.md         # 用户手册
│   ├── algorithm_specification.md # 算法说明
│   └── project_structure.md   # 项目结构（本文档）
│
├── backend/                    # 后端项目
│   ├── pom.xml                # Maven配置
│   ├── Dockerfile             # Docker构建文件
│   └── src/
│       ├── main/
│       │   ├── java/com/microgrid/
│       │   │   ├── MicrogridApplication.java  # 启动类
│       │   │   ├── annotation/    # 自定义注解
│       │   │   ├── aspect/        # AOP切面
│       │   │   ├── common/        # 公共类
│       │   │   ├── config/        # 配置类
│       │   │   ├── controller/    # 控制器
│       │   │   ├── entity/        # 实体类
│       │   │   ├── mapper/        # 数据访问
│       │   │   ├── scheduler/     # 定时任务
│       │   │   └── service/       # 业务服务
│       │   └── resources/
│       │       ├── application.yml # 应用配置
│       │       └── schema.sql     # 数据库脚本
│       └── test/                  # 测试代码
│
└── frontend-admin/             # 前端项目
    ├── package.json           # npm配置
    ├── vite.config.js         # Vite配置
    ├── Dockerfile             # Docker构建文件
    ├── nginx.conf             # Nginx配置
    └── src/
        ├── main.js            # 入口文件
        ├── App.vue            # 根组件
        ├── api/               # API接口
        ├── router/            # 路由配置
        ├── stores/            # Pinia状态管理
        └── views/             # 页面组件
```

## 3. 后端模块说明

### 3.1 包结构

```
com.microgrid/
├── MicrogridApplication.java   # Spring Boot启动类
│
├── annotation/                 # 自定义注解
│   └── RequireRole.java       # 角色权限注解
│
├── aspect/                     # AOP切面
│   ├── OpLog.java             # 操作日志注解
│   └── OpLogAspect.java       # 操作日志切面
│
├── common/                     # 公共类
│   ├── BusinessException.java # 业务异常
│   ├── GlobalExceptionHandler.java # 全局异常处理
│   └── Result.java            # 统一响应
│
├── config/                     # 配置类
│   ├── CorsConfig.java        # 跨域配置
│   ├── JwtConfig.java         # JWT配置
│   └── WebMvcConfig.java      # MVC配置
│
├── controller/                 # 控制器层
│   ├── AuthController.java    # 认证控制器
│   ├── UserController.java    # 用户管理
│   ├── PvController.java      # 光伏系统
│   ├── WindController.java    # 风电系统
│   ├── BatteryController.java # 储能系统
│   ├── LoadController.java    # 负载管理
│   ├── GridController.java    # 电网控制
│   ├── StrategyController.java # 控制策略
│   ├── AlarmController.java   # 告警管理
│   ├── DashboardController.java # 仪表盘
│   └── ReportController.java  # 报表管理
│
├── entity/                     # 实体类
│   ├── User.java              # 用户
│   ├── OperationLog.java      # 操作日志
│   ├── PvSystem.java          # 光伏系统
│   ├── PvData.java            # 光伏数据
│   ├── WindSystem.java        # 风电系统
│   ├── WindData.java          # 风电数据
│   ├── BatterySystem.java     # 储能系统
│   ├── BatteryData.java       # 储能数据
│   ├── Load.java              # 负载
│   ├── LoadData.java          # 负载数据
│   ├── GridStatus.java        # 电网状态
│   ├── ControlStrategy.java   # 控制策略
│   ├── Alarm.java             # 告警
│   └── DispatchRecord.java    # 调度记录
│
├── mapper/                     # 数据访问层
│   ├── UserMapper.java
│   ├── OperationLogMapper.java
│   ├── PvSystemMapper.java
│   ├── PvDataMapper.java
│   ├── WindSystemMapper.java
│   ├── WindDataMapper.java
│   ├── BatterySystemMapper.java
│   ├── BatteryDataMapper.java
│   ├── LoadMapper.java
│   ├── LoadDataMapper.java
│   ├── GridStatusMapper.java
│   ├── ControlStrategyMapper.java
│   ├── AlarmMapper.java
│   └── DispatchRecordMapper.java
│
├── scheduler/                  # 定时任务
│   ├── DataCollectionScheduler.java  # 数据采集
│   ├── ControlLoopScheduler.java     # 控制循环（主调度器）
│   ├── PowerBalanceController.java   # 功率平衡控制
│   ├── StabilityController.java      # 稳定性控制
│   ├── EconomicOptimizer.java        # 经济优化
│   └── DemandResponseService.java    # 需求响应
│
└── service/                    # 业务服务层
    ├── UserService.java       # 用户服务
    ├── PvService.java         # 光伏服务
    ├── WindService.java       # 风电服务
    ├── BatteryService.java    # 储能服务
    ├── LoadService.java       # 负载服务
    ├── GridService.java       # 电网服务
    ├── ControlService.java    # 控制算法服务
    ├── AlarmService.java      # 告警服务
    ├── ReportService.java     # 报表服务
    └── GridExportService.java # 电上网管理服务
```

### 3.2 核心类职责

| 类名 | 职责 | 依赖 |
|------|------|------|
| ControlLoopScheduler | 主控制循环调度 | 各控制器 |
| PowerBalanceController | 功率平衡控制 | BatteryService, LoadService |
| StabilityController | 电压/频率稳定控制 | GridService, BatteryService |
| EconomicOptimizer | 经济优化调度 | BatteryService, GridService |
| DemandResponseService | 需求响应管理 | LoadService |
| ControlService | 控制算法实现 | BatteryService |
| GridService | 电网状态管理 | PvService, WindService, BatteryService, LoadService |
| GridExportService | 电上网管理 | GridService |

## 4. 前端模块说明

### 4.1 目录结构

```
src/
├── main.js                 # 应用入口
├── App.vue                 # 根组件
│
├── api/
│   └── index.js           # API接口封装
│
├── router/
│   └── index.js           # 路由配置
│
├── stores/
│   └── user.js            # 用户状态管理
│
└── views/                  # 页面组件
    ├── Login.vue          # 登录页
    ├── Layout.vue         # 布局组件
    ├── Dashboard.vue      # 仪表盘
    ├── PvSystem.vue       # 光伏系统
    ├── WindSystem.vue     # 风电系统
    ├── BatterySystem.vue  # 储能系统
    ├── LoadManagement.vue # 负载管理
    ├── GridControl.vue    # 电网控制
    ├── Strategy.vue       # 控制策略
    ├── Alarm.vue          # 告警管理
    ├── Report.vue         # 报表管理
    ├── UserManagement.vue # 用户管理
    └── OperationLog.vue   # 操作日志
```

### 4.2 组件职责

| 组件 | 功能 | 主要API |
|------|------|---------|
| Dashboard | 系统总览、拓扑图、趋势图 | /dashboard/* |
| PvSystem | 光伏系统管理和监控 | /pv/* |
| WindSystem | 风电系统管理和监控 | /wind/* |
| BatterySystem | 储能系统管理和控制 | /battery/* |
| LoadManagement | 负载管理和开关控制 | /loads/* |
| GridControl | 电网模式切换、功率平衡 | /grid/* |
| Strategy | 控制策略配置和激活 | /strategies/* |
| Alarm | 告警查看和确认 | /alarms/* |
| Report | 报表生成和导出 | /reports/* |

## 5. 数据流向

### 5.1 实时数据流

```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│  模拟器     │ --> │  Service    │ --> │  Controller │
│ (内存状态)  │     │ (业务逻辑)  │     │  (REST API) │
└─────────────┘     └─────────────┘     └─────────────┘
                                              │
                                              ▼
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│  ECharts    │ <-- │  Pinia      │ <-- │  Axios      │
│  (可视化)   │     │  (状态管理) │     │  (HTTP请求) │
└─────────────┘     └─────────────┘     └─────────────┘
```

### 5.2 控制命令流

```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│  用户操作   │ --> │  Vue组件    │ --> │  API调用    │
└─────────────┘     └─────────────┘     └─────────────┘
                                              │
                                              ▼
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│  设备状态   │ <-- │  Service    │ <-- │  Controller │
│  更新       │     │  执行控制   │     │  接收命令   │
└─────────────┘     └─────────────┘     └─────────────┘
```

### 5.3 自动控制流

```
┌─────────────────────────────────────────────────────────┐
│                  ControlLoopScheduler                    │
│                    (每5秒执行)                           │
└─────────────────────────────────────────────────────────┘
         │              │              │              │
         ▼              ▼              ▼              ▼
┌─────────────┐ ┌─────────────┐ ┌─────────────┐ ┌─────────────┐
│PowerBalance │ │ Stability   │ │ Economic    │ │ Demand      │
│ Controller  │ │ Controller  │ │ Optimizer   │ │ Response    │
└─────────────┘ └─────────────┘ └─────────────┘ └─────────────┘
         │              │              │              │
         └──────────────┴──────────────┴──────────────┘
                              │
                              ▼
                    ┌─────────────────┐
                    │  设备控制执行    │
                    │ (Battery/Load)  │
                    └─────────────────┘
```

## 6. 部署架构

### 6.1 Docker容器

```
┌─────────────────────────────────────────────────────────┐
│                    Docker Compose                        │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐     │
│  │  frontend   │  │   backend   │  │    mysql    │     │
│  │  (Nginx)    │  │(Spring Boot)│  │  (MySQL 8)  │     │
│  │   :80       │  │   :8080     │  │   :3306     │     │
│  └─────────────┘  └─────────────┘  └─────────────┘     │
│         │                │                │             │
│         └────────────────┴────────────────┘             │
│                    docker network                        │
└─────────────────────────────────────────────────────────┘
```

### 6.2 端口映射

| 服务 | 容器端口 | 主机端口 | 说明 |
|------|---------|---------|------|
| frontend | 80 | 80 | Nginx静态服务 |
| backend | 8080 | 8080 | Spring Boot API |
| mysql | 3306 | 3306 | MySQL数据库 |

## 7. 技术栈总结

### 7.1 后端技术栈

| 技术 | 版本 | 用途 |
|------|------|------|
| Java | 17 | 编程语言 |
| Spring Boot | 3.x | 应用框架 |
| MyBatis-Plus | 3.5.x | ORM框架 |
| MySQL | 8.0 | 数据库 |
| JWT | - | 身份认证 |
| Lombok | - | 代码简化 |

### 7.2 前端技术栈

| 技术 | 版本 | 用途 |
|------|------|------|
| Vue | 3.x | 前端框架 |
| Vite | 5.x | 构建工具 |
| Element Plus | 2.x | UI组件库 |
| ECharts | 5.x | 图表库 |
| Pinia | 2.x | 状态管理 |
| Vue Router | 4.x | 路由管理 |
| Axios | 1.x | HTTP客户端 |
