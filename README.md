# 工业园区微网控制系统

## How to Run

### Docker 一键启动（推荐）

```bash
# 确保已安装 Docker 和 Docker Compose
docker --version
docker-compose --version

# 在根目录执行，启动 MySQL + Backend + Frontend
docker-compose up --build -d

# 等待服务启动完成（约2-3分钟）
docker-compose ps

# 查看后端日志
docker-compose logs -f backend
```

### 访问系统

- 前端地址: http://localhost
- 后端API: http://localhost:8080

## Services

| 服务名称 | 端口 | 运行方式 | 说明 |
|---------|------|---------|------|
| frontend | 80 | Docker | Vue3 管理后台 (Nginx) |
| backend | 8080 | Docker | Spring Boot 后端API服务 |
| mysql | 3306 | Docker | MySQL 8.0 数据库 |

## 测试账号

| 角色 | 用户名 | 密码 |
|------|--------|------|
| 管理员 | admin | admin123 |
| 操作员 | operator | oper123 |

**安全要求：**
- 密码长度至少6位，必须包含字母和数字
- 生产环境部署后请立即修改初始密码
- 定期更换密码，建议每90天更换一次

## 文档目录

| 文档 | 说明 |
|------|------|
| [技术参数说明](docs/technical_parameters.md) | 设备参数、控制参数、电价参数等详细说明 |
| [系统使用手册](docs/user_manual.md) | 系统操作指南、功能说明、常见问题 |
| [算法说明文档](docs/algorithm_specification.md) | PID、MPC、下垂控制等算法原理和实现 |
| [项目结构说明](docs/project_structure.md) | 代码目录结构、模块职责、数据流向 |
| [系统设计文档](docs/project_design.md) | 系统架构图、ER图、接口清单 |

## 题目内容

请设计一个功能完整、界面友好的模拟微网控制系统，用于对工业园区电力系统进行全面监控与管理。

### 核心功能模块

1. **能源生产模块**：光伏系统、风力发电系统模拟
2. **储能系统模块**：电池储能系统模拟与调度策略
3. **负载系统模块**：多类型负载模拟与优先级管理
4. **核心控制功能**：能源管理、负载管理、电网调度、实时监测
5. **UI界面**：拓扑图、仪表盘、趋势图表、告警系统

---

## 项目介绍

本系统是一个完整的工业园区微网控制模拟平台，采用前后端分离架构，实现了对微电网系统的全面监控与管理。

### 技术架构

- **后端**: Java 17 + Spring Boot 3 + MyBatis-Plus + MySQL 8.0
- **前端**: Vue 3 + Vite + Element Plus + ECharts + Pinia

### 功能特性

- 🌞 光伏发电系统模拟（含环境参数影响）
- 🌬️ 风力发电系统模拟（含风速风向影响）
- 🔋 储能系统管理（SOC监控、充放电控制）
- ⚡ 多类型负载管理（含冲击性负载模拟）
- 📊 实时数据监测与可视化
- 🎛️ 多种控制策略（PID、MPC多目标优化等）
- 🔌 并网/离网模式切换（含下垂控制、二次调频）
- � 电上网管理（电价配置、收益统计、交易记录）
- �📈 历史数据分析与报表
- 🚨 告警与事件管理
- 👥 用户权限与操作日志

### 控制系统架构

系统采用模块化控制架构，主要控制器包括：

| 控制器 | 职责 |
|--------|------|
| ControlLoopScheduler | 主控制循环调度，协调各控制器 |
| PowerBalanceController | 功率平衡控制（储能充放电、负载切除/恢复） |
| StabilityController | 电压/频率稳定性控制（下垂控制、二次调频、无功补偿） |
| EconomicOptimizer | 经济优化控制（峰谷套利、自发自用优化） |
| DemandResponseService | 需求响应管理（基于电价的负载调度） |
| ImpactLoadDetector | 冲击负载检测与响应 |
