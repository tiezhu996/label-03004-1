# 工业园区微网控制系统 - 设计文档

## 1. 系统架构

```mermaid
flowchart TD
    subgraph Frontend["前端层"]
        A[Vue3 管理后台]
    end
    
    subgraph Backend["后端层"]
        B[Spring Boot API]
        C[控制算法引擎]
        D[数据采集服务]
    end
    
    subgraph Database["数据层"]
        E[(MySQL 8.0)]
    end
    
    subgraph Simulation["模拟层"]
        F[光伏模拟器]
        G[风电模拟器]
        H[储能模拟器]
        I[负载模拟器]
    end
    
    A --> B
    B --> C
    B --> D
    B --> E
    C --> F
    C --> G
    C --> H
    C --> I
    D --> E
```

## 2. ER 图

```mermaid
erDiagram
    USER ||--o{ OPERATION_LOG : creates
    USER {
        bigint id PK
        varchar username
        varchar password
        varchar role
        datetime create_time
    }
    
    OPERATION_LOG {
        bigint id PK
        bigint user_id FK
        varchar operation
        varchar module
        text detail
        datetime create_time
    }
    
    PV_SYSTEM ||--o{ PV_DATA : generates
    PV_SYSTEM {
        bigint id PK
        varchar name
        decimal capacity
        decimal efficiency
        varchar status
    }
    
    PV_DATA {
        bigint id PK
        bigint pv_id FK
        decimal power
        decimal irradiance
        decimal temperature
        datetime record_time
    }
    
    WIND_SYSTEM ||--o{ WIND_DATA : generates
    WIND_SYSTEM {
        bigint id PK
        varchar name
        decimal capacity
        decimal cut_in_speed
        decimal rated_speed
        varchar status
    }
    
    WIND_DATA {
        bigint id PK
        bigint wind_id FK
        decimal power
        decimal wind_speed
        decimal wind_direction
        datetime record_time
    }
    
    BATTERY_SYSTEM ||--o{ BATTERY_DATA : generates
    BATTERY_SYSTEM {
        bigint id PK
        varchar name
        decimal capacity
        decimal max_charge_rate
        decimal max_discharge_rate
        varchar status
    }
    
    BATTERY_DATA {
        bigint id PK
        bigint battery_id FK
        decimal soc
        decimal power
        varchar mode
        datetime record_time
    }
    
    LOAD ||--o{ LOAD_DATA : generates
    LOAD {
        bigint id PK
        varchar name
        varchar type
        decimal rated_power
        int priority
        varchar status
    }
    
    LOAD_DATA {
        bigint id PK
        bigint load_id FK
        decimal power
        datetime record_time
    }
    
    ALARM {
        bigint id PK
        varchar level
        varchar source
        varchar message
        varchar status
        datetime create_time
    }
    
    CONTROL_STRATEGY {
        bigint id PK
        varchar name
        varchar type
        text parameters
        tinyint is_active
        datetime create_time
    }
    
    GRID_STATUS {
        bigint id PK
        varchar mode
        decimal voltage
        decimal frequency
        decimal phase_angle
        decimal grid_power
        datetime record_time
    }
```

## 3. 接口清单

### 3.1 用户管理 (UserController)
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /api/auth/login | 用户登录 |
| POST | /api/auth/logout | 用户登出 |
| GET | /api/users | 获取用户列表 |
| POST | /api/users | 创建用户 |
| PUT | /api/users/{id} | 更新用户 |
| DELETE | /api/users/{id} | 删除用户 |

### 3.2 光伏系统 (PvController)
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/pv/systems | 获取光伏系统列表 |
| GET | /api/pv/systems/{id} | 获取光伏系统详情 |
| POST | /api/pv/systems | 创建光伏系统 |
| PUT | /api/pv/systems/{id} | 更新光伏系统 |
| GET | /api/pv/data/realtime | 获取实时数据 |
| GET | /api/pv/data/history | 获取历史数据 |

### 3.3 风电系统 (WindController)
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/wind/systems | 获取风电系统列表 |
| GET | /api/wind/systems/{id} | 获取风电系统详情 |
| POST | /api/wind/systems | 创建风电系统 |
| PUT | /api/wind/systems/{id} | 更新风电系统 |
| GET | /api/wind/data/realtime | 获取实时数据 |
| GET | /api/wind/data/history | 获取历史数据 |

### 3.4 储能系统 (BatteryController)
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/battery/systems | 获取储能系统列表 |
| GET | /api/battery/systems/{id} | 获取储能系统详情 |
| POST | /api/battery/systems | 创建储能系统 |
| PUT | /api/battery/systems/{id} | 更新储能系统 |
| POST | /api/battery/systems/{id}/charge | 充电控制 |
| POST | /api/battery/systems/{id}/discharge | 放电控制 |
| GET | /api/battery/data/realtime | 获取实时数据 |

### 3.5 负载管理 (LoadController)
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/loads | 获取负载列表 |
| GET | /api/loads/{id} | 获取负载详情 |
| POST | /api/loads | 创建负载 |
| PUT | /api/loads/{id} | 更新负载 |
| POST | /api/loads/{id}/switch | 负载开关控制 |
| GET | /api/loads/data/realtime | 获取实时数据 |

### 3.6 电网控制 (GridController)
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/grid/status | 获取电网状态 |
| POST | /api/grid/mode | 切换并网/离网模式 |
| GET | /api/grid/balance | 获取功率平衡数据 |
| POST | /api/grid/export | 余电上网控制 |

### 3.7 控制策略 (StrategyController)
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/strategies | 获取策略列表 |
| POST | /api/strategies | 创建策略 |
| PUT | /api/strategies/{id} | 更新策略 |
| POST | /api/strategies/{id}/activate | 激活策略 |

### 3.8 告警管理 (AlarmController)
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/alarms | 获取告警列表 |
| PUT | /api/alarms/{id}/ack | 确认告警 |
| GET | /api/alarms/statistics | 告警统计 |

### 3.9 仪表盘 (DashboardController)
| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/dashboard/overview | 获取总览数据 |
| GET | /api/dashboard/topology | 获取拓扑数据 |
| GET | /api/dashboard/trends | 获取趋势数据 |

## 4. UI/UX 规范

### 4.1 色彩系统
| 用途 | 色值 | 说明 |
|------|------|------|
| 主色 | #409EFF | Element Plus 默认蓝 |
| 成功 | #67C23A | 正常运行状态 |
| 警告 | #E6A23C | 警告状态 |
| 危险 | #F56C6C | 故障/告警状态 |
| 信息 | #909399 | 辅助信息 |
| 背景 | #F5F7FA | 页面背景 |
| 卡片 | #FFFFFF | 卡片背景 |

### 4.2 字体规范
- 标题: 18px, font-weight: 600
- 正文: 14px, font-weight: 400
- 辅助: 12px, font-weight: 400
- 数据: 24px, font-weight: 700 (仪表盘数值)

### 4.3 间距规范
- 页面边距: 24px
- 卡片间距: 16px
- 元素间距: 8px
- 卡片内边距: 20px

### 4.4 圆角规范
- 卡片: 8px
- 按钮: 4px
- 输入框: 4px
- 标签: 4px

### 4.5 阴影规范
- 卡片阴影: 0 2px 12px 0 rgba(0, 0, 0, 0.1)
- 悬浮阴影: 0 4px 16px 0 rgba(0, 0, 0, 0.15)

## 5. 并网标准与保护策略

### 5.1 遵循的国家标准

本系统的并网控制与保护机制遵循以下国家标准：

| 标准编号 | 标准名称 | 适用范围 |
|---------|---------|---------|
| GB/T 19964-2012 | 光伏发电站接入电力系统技术规定 | 光伏系统并网 |
| GB/T 19963-2011 | 风电场接入电力系统技术规定 | 风电系统并网 |
| GB/T 33593-2017 | 分布式电源并网技术要求 | 分布式能源并网 |
| GB/T 34120-2017 | 电化学储能系统接入电网技术规定 | 储能系统并网 |

### 5.2 电压保护

系统实现了多级电压保护机制，保护阈值基于380V基准电压：

| 保护类型 | 阈值 | 动作延时 | 动作 |
|---------|------|---------|------|
| 严重过电压 | ≥115% | 瞬时 | 跳闸离网 |
| 过电压跳闸 | ≥110% | 0.5s | 跳闸离网 |
| 过电压告警 | ≥105% | - | 告警 |
| 正常范围 | 95%~105% | - | 正常运行 |
| 欠电压告警 | ≤95% | - | 告警 |
| 欠电压跳闸 | ≤85% | 2s | 跳闸离网 |
| 严重欠电压 | ≤50% | 瞬时 | 跳闸离网 |

### 5.3 频率保护

系统实现了多级频率保护机制，基准频率50Hz：

| 保护类型 | 阈值 | 动作延时 | 动作 |
|---------|------|---------|------|
| 严重过频 | ≥51Hz | 瞬时 | 跳闸离网 |
| 过频跳闸 | ≥50.5Hz | 0.5s | 跳闸离网 |
| 过频告警 | ≥50.2Hz | - | 告警 |
| 正常范围 | 49.8Hz~50.2Hz | - | 正常运行 |
| 欠频告警 | ≤49.8Hz | - | 告警 |
| 欠频跳闸 | ≤49.5Hz | 2s | 跳闸离网 |
| 严重欠频 | ≤48Hz | 瞬时 | 跳闸离网 |

### 5.4 同步并网检测

并网前需满足以下同步条件：

| 参数 | 限值 | 说明 |
|------|------|------|
| 电压差 | ≤10% | 微网侧与电网侧电压差 |
| 频率差 | ≤0.5Hz | 微网侧与电网侧频率差 |
| 相角差 | ≤10° | 微网侧与电网侧相角差 |

### 5.5 反孤岛保护

系统采用被动式反孤岛检测方法：

- **频率偏移法**: 检测频率偏移超过0.5Hz
- **电压偏移法**: 检测电压偏移超过5%
- **综合判断**: 同时检测到频率和电压异常偏移时触发告警
- **检测时间**: 2秒内持续异常则确认孤岛状态

### 5.6 低电压穿越 (LVRT)

系统支持低电压穿越能力，在电网电压跌落时：

| 电压跌落程度 | 持续时间要求 | 系统响应 |
|-------------|-------------|---------|
| 90%~100% | 持续运行 | 正常运行 |
| 50%~90% | ≥2s | 维持并网，提供无功支撑 |
| 20%~50% | ≥0.5s | 维持并网，最大无功支撑 |
| <20% | 瞬时脱网 | 保护跳闸 |

### 5.7 功率控制与调度

- **有功功率控制**: 支持电网调度指令，可在0~100%范围内调节
- **无功功率控制**: 功率因数可调范围0.95(超前)~0.95(滞后)
- **功率变化率限制**: 有功功率变化率≤10%额定功率/分钟

### 5.8 计量与结算

- **双向计量**: 支持购电和售电双向电能计量
- **分时电价**: 支持峰谷平分时电价配置
- **交易记录**: 完整记录每笔电力交易数据
- **收益统计**: 自动计算售电收益和购电成本

### 5.9 保护实现类

| 服务类 | 职责 |
|-------|------|
| GridProtectionService | 并网保护、同步检测、反孤岛保护 |
| StabilityController | 电压/频率稳定性控制、下垂控制、二次调频 |
| GridService | 并网/离网模式切换 |
| GridExportService | 余电上网管理、电价配置、交易记录 |

## 6. 安全配置

### 6.1 敏感信息管理

系统采用环境变量方式管理敏感信息，避免硬编码：

| 配置项 | 环境变量 | 说明 |
|-------|---------|------|
| 数据库URL | DB_URL | 数据库连接地址 |
| 数据库用户名 | DB_USERNAME | 数据库用户 |
| 数据库密码 | DB_PASSWORD | 数据库密码 |
| JWT密钥 | JWT_SECRET | JWT签名密钥 |
| JWT过期时间 | JWT_EXPIRATION | Token有效期(ms) |

### 6.2 密码策略

- 密码长度: 6-32位
- 密码复杂度: 必须包含字母和数字
- 密码存储: BCrypt加密
- 首次登录: 强制修改初始密码

### 6.3 API安全

- **认证**: JWT Token认证
- **授权**: 基于角色的访问控制(RBAC)
- **限流**: 基于IP的请求限流
- **审计**: 完整的操作日志记录

## 7. 核心控制算法

### 7.1 模型预测控制 (MPC)

系统实现了基于滚动时域优化的模型预测控制算法，用于微网经济优化调度。

#### 7.1.1 算法原理

MPC通过预测未来系统状态并求解优化问题来确定最优控制序列：

1. **状态空间模型**: `x(k+1) = A·x(k) + B·u(k)`
   - 状态向量 `x = [SOC, P_grid, P_load]`
   - 控制输入 `u = [P_battery]` (储能充放电功率)

2. **目标函数**: 
   ```
   J = Σ(w_cost·C_elec + w_soc·(SOC-SOC_target)² + w_grid·P_grid² + w_ctrl·ΔP_bat²)
   ```
   - `w_cost=0.4`: 电费成本权重
   - `w_soc=0.3`: SOC偏差权重
   - `w_grid=0.2`: 电网交换权重
   - `w_ctrl=0.1`: 控制量变化权重

3. **约束条件**:
   - SOC约束: 10% ≤ SOC ≤ 90%
   - 功率约束: |P_battery| ≤ 0.25C (C/4倍率)
   - 功率平衡: P_pv + P_wind + P_battery + P_grid = P_load

#### 7.1.2 参数配置

| 参数 | 值 | 说明 |
|-----|-----|------|
| 预测时域 | 24小时 | 预测未来24小时状态 |
| 控制时域 | 12小时 | 优化前12小时控制量 |
| 采样时间 | 1小时 | 控制周期 |
| SOC目标 | 50% | 期望的电池SOC |

#### 7.1.3 优化求解

采用梯度下降法求解二次规划问题：
- 学习率: 0.01
- 最大迭代: 100次
- 收敛阈值: 1e-6

#### 7.1.4 实现类

| 类名 | 职责 |
|-----|------|
| `MPCController` | MPC主控制器，执行滚动优化 |
| `MPCState` | 系统状态向量封装 |
| `MPCControl` | 控制输入封装 |
| `MPCResult` | 优化结果封装 |

### 7.2 光伏发电模拟模型

系统实现了基于单二极管等效电路的精细化光伏发电模拟。

#### 7.2.1 单二极管模型

光伏电池的I-V特性方程：
```
I = I_ph - I_0·[exp((V + I·R_s)/(n·V_t)) - 1] - (V + I·R_s)/R_sh
```

其中：
- `I_ph`: 光生电流，与辐照度成正比
- `I_0`: 反向饱和电流
- `R_s`: 串联电阻 (0.001Ω)
- `R_sh`: 并联电阻 (1000Ω)
- `n`: 理想因子 (1.3)
- `V_t`: 热电压 = kT/q

#### 7.2.2 环境因素影响

**辐照度计算**:
- 基于太阳位置（太阳高度角、方位角）
- 考虑面板倾角和朝向
- 日变化曲线模拟

**温度影响**:
- NOCT模型计算电池温度: `T_cell = T_amb + (NOCT-20)·G/800`
- 温度系数: -0.4%/°C (功率)
- NOCT = 45°C (标称工作温度)

#### 7.2.3 最大功率点追踪 (MPPT)

采用数值方法搜索最大功率点：
- 电压扫描范围: 0 ~ V_oc
- 扫描步长: V_oc/100
- 输出: 最大功率点的电压、电流、功率

#### 7.2.4 输出参数

| 参数 | 说明 |
|-----|------|
| power | 输出功率 (W) |
| voltage | 最大功率点电压 (V) |
| current | 最大功率点电流 (A) |
| irradiance | 有效辐照度 (W/m²) |
| cellTemperature | 电池温度 (°C) |
| efficiency | 实际转换效率 |
| fillFactor | 填充因子 |
| performanceRatio | 性能比 |

#### 7.2.5 实现类

| 类名 | 职责 |
|-----|------|
| `PvSimulationModel` | 光伏模拟主模型 |
| `PvSimulationResult` | 模拟结果封装 |
| `PvService` | 光伏服务，集成模拟模型 |

### 7.3 功率平衡控制

#### 7.3.1 控制策略

系统采用分层控制策略：

1. **一次调节**: 下垂控制，响应时间<100ms
2. **二次调节**: 恢复频率/电压偏差，响应时间1-10s
3. **三次调节**: 经济优化调度，响应时间>10min

#### 7.3.2 下垂控制

- **有功-频率下垂**: `ΔP = -K_p·Δf`，下垂系数5%
- **无功-电压下垂**: `ΔQ = -K_q·ΔV`，下垂系数5%

#### 7.3.3 实现类

| 类名 | 职责 |
|-----|------|
| `PowerBalanceController` | 功率平衡主控制器 |
| `StabilityController` | 电压/频率稳定性控制 |
| `EconomicOptimizer` | 经济优化调度 |
| `ImpactLoadDetector` | 冲击负载检测与响应 |

### 7.4 拓扑可视化

#### 7.4.1 SVG动态拓扑

前端实现了基于SVG的动态拓扑图，支持：

- **动态连接线**: 根据设备状态显示实线/虚线
- **功率流向**: 箭头指示功率流动方向
- **开关状态**: 可视化显示合闸/分闸状态
- **实时数据**: 显示功率、SOC等实时参数
- **颜色编码**: 不同设备类型使用不同颜色

#### 7.4.2 组件

| 组件 | 职责 |
|-----|------|
| `TopologySvg.vue` | SVG拓扑图组件 |
| `Topology.vue` | 拓扑页面，支持视图切换 |
