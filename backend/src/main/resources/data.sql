-- 设置字符集
SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

-- 初始化用户数据
-- 密码使用BCrypt加密: admin/admin123, operator/oper123
INSERT INTO sys_user (username, password, nickname, role) VALUES
('admin', '$2a$10$5FDzOPkdqn756EW0qNBD0Onkc8dCVt2hxC4bExUoyNIUwWwXO1h/W', '系统管理员', 'ADMIN'),
('operator', '$2a$10$sNTYeGhWrII6yK3SFnlfhufYEnuJucO0D546Cn.pPZxcW/GciPmmq', '运维操作员', 'OPERATOR')
ON DUPLICATE KEY UPDATE username=username;

-- 初始化光伏系统
INSERT INTO pv_system (name, capacity, efficiency, panel_count, tilt_angle, status) VALUES
('光伏阵列A区', 500.00, 0.20, 1250, 30, 'RUNNING'),
('光伏阵列B区', 300.00, 0.18, 800, 25, 'RUNNING'),
('屋顶光伏系统', 200.00, 0.19, 500, 15, 'RUNNING');

-- 初始化风电系统
INSERT INTO wind_system (name, capacity, cut_in_speed, rated_speed, cut_out_speed, hub_height, rotor_diameter, status) VALUES
('1号风力发电机', 800.00, 3.0, 12.0, 25.0, 80, 52, 'RUNNING'),
('2号风力发电机', 600.00, 3.5, 11.0, 23.0, 70, 45, 'RUNNING');

-- 初始化储能系统
INSERT INTO battery_system (name, capacity, max_charge_rate, max_discharge_rate, charge_efficiency, discharge_efficiency, soc_min, soc_max, status) VALUES
('储能电站A', 2000.00, 500, 500, 0.95, 0.95, 0.10, 0.90, 'STANDBY'),
('储能电站B', 1000.00, 250, 250, 0.93, 0.93, 0.15, 0.85, 'STANDBY');

-- 初始化负载
INSERT INTO sys_load (name, type, rated_power, priority, is_sheddable, is_impact, impact_peak_power, impact_duration, status) VALUES
('办公楼A', 'OFFICE', 150.00, 8, 1, 0, NULL, NULL, 'ON'),
('办公楼B', 'OFFICE', 120.00, 7, 1, 0, NULL, NULL, 'ON'),
('生产车间1', 'PRODUCTION', 500.00, 10, 0, 0, NULL, NULL, 'ON'),
('生产车间2', 'PRODUCTION', 400.00, 9, 0, 0, NULL, NULL, 'ON'),
('园区照明', 'LIGHTING', 80.00, 3, 1, 0, NULL, NULL, 'ON'),
('仓库照明', 'LIGHTING', 50.00, 2, 1, 0, NULL, NULL, 'ON'),
('快充桩1号', 'CHARGING', 60.00, 4, 1, 1, 350.00, 30, 'ON'),
('快充桩2号', 'CHARGING', 60.00, 4, 1, 1, 350.00, 30, 'ON'),
('普通充电桩', 'CHARGING', 120.00, 5, 1, 0, NULL, NULL, 'ON'),
('空调系统', 'OFFICE', 200.00, 6, 1, 0, NULL, NULL, 'ON');

-- 初始化控制策略
INSERT INTO control_strategy (name, type, description, parameters, is_active) VALUES
('PID功率平衡控制', 'PID', 'PID控制器实现功率平衡调节', '{"kp": 0.5, "ki": 0.1, "kd": 0.05, "setpoint": 0}', 1),
('模型预测控制', 'MPC', '基于模型预测的优化控制策略', '{"horizon": 24, "interval": 15, "weights": {"cost": 0.4, "stability": 0.6}}', 0),
('规则控制策略', 'RULE_BASED', '基于规则的简单控制策略', '{"soc_low": 0.2, "soc_high": 0.8, "price_threshold": 0.5}', 0),
('经济优化策略', 'ECONOMIC', '以经济效益最大化为目标', '{"buy_price": 0.8, "sell_price": 0.4, "peak_hours": [9,10,11,14,15,16,17,18]}', 0);

-- 初始化电网状态
INSERT INTO grid_status (mode, voltage, frequency, phase_angle, grid_power, pcc_voltage, pcc_current) VALUES
('GRID_CONNECTED', 380.0, 50.0, 0.0, 0.0, 380.0, 0.0);
