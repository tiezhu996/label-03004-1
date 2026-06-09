# 控制算法说明文档

## 1. 概述

本系统实现了多种控制算法，用于微网系统的功率平衡、稳定性控制和经济优化。

## 2. PID控制算法

### 2.1 算法原理

PID（比例-积分-微分）控制是经典的反馈控制算法，通过计算误差的比例、积分和微分来生成控制输出。

**控制方程：**
```
u(t) = Kp × e(t) + Ki × ∫e(τ)dτ + Kd × de(t)/dt

其中：
- u(t): 控制输出
- e(t): 误差 = 设定值 - 测量值
- Kp: 比例系数
- Ki: 积分系数
- Kd: 微分系数
```

### 2.2 离散化实现

```
u[k] = Kp × e[k] + Ki × Σe[i] + Kd × (e[k] - e[k-1])

其中：
- k: 当前时刻
- Σe[i]: 误差累积（积分项）
- e[k] - e[k-1]: 误差变化率（微分项）
```

### 2.3 抗积分饱和

为防止积分项过大导致系统振荡，实现了积分限幅：
```
integral = max(-1000, min(1000, integral + error))
```

### 2.4 参数整定建议

| 参数 | 增大效果 | 减小效果 |
|------|---------|---------|
| Kp | 响应加快，可能振荡 | 响应变慢，稳态误差增大 |
| Ki | 消除稳态误差，可能振荡 | 稳态误差可能存在 |
| Kd | 抑制超调，抗干扰 | 响应变慢 |

### 2.5 应用场景
- 功率平衡快速响应
- 电压/频率稳定控制
- 储能充放电功率调节

---

## 3. 模型预测控制（MPC）算法

### 3.1 算法原理

MPC是一种基于模型的优化控制算法，通过预测未来系统状态，在滚动时域内优化控制序列。

**核心思想：**
1. 基于系统模型预测未来N步状态
2. 求解优化问题，得到最优控制序列
3. 仅执行第一个控制量
4. 下一时刻重复上述过程（滚动优化）

### 3.2 优化目标函数

```
min J = Σ[w_cost × |P_grid(t)| + w_stab × (P_imbalance(t))²]
        t=0 to N-1

subject to:
  SOC_min ≤ SOC(t) ≤ SOC_max
  -P_max ≤ P_battery(t) ≤ P_max
  SOC(t+1) = SOC(t) + P_battery(t) × η × Δt / C
```

**目标函数分解：**
- **经济性目标**: 最小化电网交换功率，减少购电成本
- **稳定性目标**: 最小化功率不平衡，保持系统稳定

### 3.3 状态空间模型

**储能系统状态方程：**
```
SOC(k+1) = SOC(k) + (P_charge × η_c - P_discharge / η_d) × Δt / C

其中：
- SOC: 荷电状态
- P_charge: 充电功率
- P_discharge: 放电功率
- η_c: 充电效率
- η_d: 放电效率
- C: 电池容量
- Δt: 采样周期
```

### 3.4 约束处理

**硬约束：**
- SOC范围约束：防止过充过放
- 功率约束：不超过设备额定功率

**软约束：**
- SOC中值偏好：避免极端SOC状态
```
SOC_bias = -K × (SOC - SOC_mid) × C × w_stab
```

### 3.5 滚动优化实现

```python
for t in range(horizon):
    # 1. 获取当前功率不平衡预测
    power_imbalance = forecast[t]
    
    # 2. 计算最优储能功率
    optimal_power = calculate_optimal_battery_power(
        power_imbalance, current_soc,
        soc_min, soc_max, max_power, capacity,
        cost_weight, stability_weight
    )
    
    # 3. 更新预测SOC
    delta_soc = optimal_power * efficiency * dt / capacity
    predicted_soc[t+1] = clamp(predicted_soc[t] + delta_soc, soc_min, soc_max)
    
    # 4. 计算成本
    grid_exchange = power_imbalance - optimal_power
    cost[t] = |grid_exchange| * w_cost + (power_imbalance - optimal_power)² * w_stab

# 返回第一个控制量
return optimal_control[0]
```

### 3.6 预测模型

**负载预测：**
基于历史数据的时间序列预测
```
P_load(t+k) = P_load(t) × (1 + trend_factor × k) + seasonal_component
```

**可再生能源预测：**
基于气象数据和历史出力
```
P_pv(t+k) = f(irradiance_forecast, temperature_forecast)
P_wind(t+k) = f(wind_speed_forecast)
```

### 3.7 参数配置

| 参数 | 说明 | 推荐值 |
|------|------|--------|
| horizon | 预测时域 | 24（小时） |
| weights.cost | 经济性权重 | 0.4 |
| weights.stability | 稳定性权重 | 0.6 |

---

## 4. 下垂控制算法

### 4.1 频率-有功下垂控制

**原理：** 当系统频率偏离标称值时，自动调节有功功率以恢复频率。

**控制方程：**
```
ΔP = -Kf × Δf

其中：
- ΔP: 有功功率调节量 (kW)
- Kf: 频率下垂系数 (kW/Hz)
- Δf: 频率偏差 = f - f0 (Hz)
```

**示例：**
- 频率下降0.1Hz，Kf=500kW/Hz
- 需要增加功率：ΔP = -500 × (-0.1) = 50kW

### 4.2 电压-无功下垂控制

**原理：** 当系统电压偏离标称值时，自动调节无功功率以恢复电压。

**控制方程：**
```
ΔQ = -Kv × ΔV%

其中：
- ΔQ: 无功功率调节量 (kVar)
- Kv: 电压下垂系数 (kVar/%)
- ΔV%: 电压偏差百分比
```

### 4.3 相角稳定控制

**原理：** 监测相角偏差，当相角过大时执行紧急功率调节。

**控制逻辑：**
```
if |δ| > 20°:
    emergency_power = -sign(δ) × 200kW
    execute_emergency_control(emergency_power)
```

---

## 5. 需求响应算法

### 5.1 基于电价的负载调度

**峰时电价响应：**
```
if is_peak_hour and grid_import > threshold:
    # 计算需要切除的负载功率
    target_reduction = min(grid_import × 0.5, 200kW)
    
    # 按优先级从低到高切除负载
    for load in sorted_loads_by_priority_asc:
        if load.is_sheddable and load.priority <= 3:
            shed_load(load)
            reduced_power += load.power
            if reduced_power >= target_reduction:
                break
```

**谷时电价响应：**
```
if is_valley_hour:
    # 恢复被切除的负载
    for load in sorted_loads_by_priority_desc:
        if load.is_sheddable and load.status == OFF:
            restore_load(load)
```

### 5.2 冲击负载响应

**检测算法：**
```
load_change_rate = |current_load - last_load| / delta_time

if load_change_rate > 200 kW/s:
    # 检测到冲击负载
    impact_power = current_load - last_load
    
    if impact_power > 0:
        # 负载突增，电池快速放电支撑
        battery_discharge(min(impact_power, 500kW))
```

---

## 6. 经济优化算法

### 6.1 峰谷套利策略

**策略逻辑：**
```
谷时（电价低）：
  if SOC < 80%:
    charge_power = min(300kW, (80% - SOC) × 20)
    battery_charge(charge_power)

峰时（电价高）：
  if power_deficit > 50kW and SOC > 30%:
    discharge_power = min(power_deficit, (SOC - 30%) × 20)
    battery_discharge(discharge_power)
```

### 6.2 成本计算

**购电成本：**
```
cost_import = Σ(P_import × price × Δt)
```

**售电收益：**
```
revenue_export = Σ(P_export × feed_in_tariff × Δt)
```

**净成本：**
```
net_cost = cost_import - revenue_export
```

---

## 7. 功率平衡控制

### 7.1 功率平衡方程

```
P_pv + P_wind + P_battery + P_grid = P_load

其中：
- P_pv: 光伏发电功率
- P_wind: 风电发电功率
- P_battery: 储能功率（正为放电，负为充电）
- P_grid: 电网交换功率（正为购电，负为售电）
- P_load: 负载功率
```

### 7.2 控制优先级

1. **可再生能源优先**: 最大化光伏和风电利用
2. **储能调节**: 通过储能吸收或释放功率
3. **负载调节**: 切除低优先级负载
4. **电网交换**: 最后通过电网平衡

### 7.3 控制动作决策

```
if power_imbalance > 50kW:
    action = "CHARGE_BATTERY"  # 功率过剩，充电
elif power_imbalance < -50kW:
    action = "DISCHARGE_BATTERY"  # 功率不足，放电
elif power_imbalance > 10kW:
    action = "REDUCE_LOAD"  # 轻微过剩，减少负载
elif power_imbalance < -10kW:
    action = "INCREASE_LOAD"  # 轻微不足，增加负载
else:
    action = "MAINTAIN"  # 平衡，保持
```

---

## 8. 算法性能指标

### 8.1 控制性能指标

| 指标 | 计算方法 | 目标值 |
|------|---------|--------|
| 频率偏差 | max(|f - 50|) | < 0.2 Hz |
| 电压偏差 | max(|V - 380|/380) | < 5% |
| 功率平衡误差 | avg(|P_imbalance|) | < 10 kW |
| 响应时间 | 从检测到执行 | < 5 s |

### 8.2 经济性指标

| 指标 | 计算方法 | 说明 |
|------|---------|------|
| 自发自用率 | (P_gen - P_export) / P_gen | 越高越好 |
| 购电成本 | Σ(P_import × price) | 越低越好 |
| 峰谷套利收益 | 峰时放电收益 - 谷时充电成本 | 越高越好 |

---

## 9. 算法调优指南

### 9.1 PID参数调优

1. 先设Ki=0, Kd=0，调整Kp使系统响应
2. 增加Ki消除稳态误差
3. 增加Kd抑制振荡
4. 微调各参数达到最佳效果

### 9.2 MPC参数调优

1. 根据系统动态选择预测时域
2. 根据优化目标调整权重
3. 验证约束是否合理
4. 测试不同工况下的性能

### 9.3 下垂系数调优

1. 根据系统容量确定基准值
2. 仿真测试频率/电压响应
3. 调整系数平衡响应速度和稳定性
