-- 设置字符集
SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

-- 用户表
CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(100) NOT NULL,
    nickname VARCHAR(50),
    role VARCHAR(20) NOT NULL DEFAULT 'OPERATOR',
    status TINYINT DEFAULT 1,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 操作日志表
CREATE TABLE IF NOT EXISTS sys_operation_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT,
    username VARCHAR(50),
    operation VARCHAR(100),
    module VARCHAR(50),
    detail TEXT,
    ip VARCHAR(50),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 光伏系统表
CREATE TABLE IF NOT EXISTS pv_system (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    capacity DECIMAL(10,2) NOT NULL COMMENT '装机容量kW',
    efficiency DECIMAL(5,2) DEFAULT 0.18 COMMENT '转换效率',
    panel_count INT DEFAULT 1 COMMENT '面板数量',
    tilt_angle DECIMAL(5,2) DEFAULT 30 COMMENT '倾斜角度',
    status VARCHAR(20) DEFAULT 'RUNNING',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 光伏数据表
CREATE TABLE IF NOT EXISTS pv_data (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    pv_id BIGINT NOT NULL,
    power DECIMAL(10,2) COMMENT '当前功率kW',
    irradiance DECIMAL(10,2) COMMENT '光照强度W/m2',
    temperature DECIMAL(5,2) COMMENT '温度℃',
    voltage DECIMAL(10,2) COMMENT '电压V',
    current_val DECIMAL(10,2) COMMENT '电流A',
    record_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_pv_time (pv_id, record_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 风电系统表
CREATE TABLE IF NOT EXISTS wind_system (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    capacity DECIMAL(10,2) NOT NULL COMMENT '装机容量kW',
    cut_in_speed DECIMAL(5,2) DEFAULT 3.0 COMMENT '切入风速m/s',
    rated_speed DECIMAL(5,2) DEFAULT 12.0 COMMENT '额定风速m/s',
    cut_out_speed DECIMAL(5,2) DEFAULT 25.0 COMMENT '切出风速m/s',
    hub_height DECIMAL(5,2) DEFAULT 80 COMMENT '轮毂高度m',
    rotor_diameter DECIMAL(5,2) DEFAULT 50 COMMENT '叶轮直径m',
    status VARCHAR(20) DEFAULT 'RUNNING',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 风电数据表
CREATE TABLE IF NOT EXISTS wind_data (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    wind_id BIGINT NOT NULL,
    power DECIMAL(10,2) COMMENT '当前功率kW',
    wind_speed DECIMAL(5,2) COMMENT '风速m/s',
    wind_direction DECIMAL(5,2) COMMENT '风向°',
    rpm DECIMAL(10,2) COMMENT '转速rpm',
    voltage DECIMAL(10,2) COMMENT '电压V',
    current_val DECIMAL(10,2) COMMENT '电流A',
    record_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_wind_time (wind_id, record_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 储能系统表
CREATE TABLE IF NOT EXISTS battery_system (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    capacity DECIMAL(10,2) NOT NULL COMMENT '容量kWh',
    max_charge_rate DECIMAL(10,2) DEFAULT 100 COMMENT '最大充电功率kW',
    max_discharge_rate DECIMAL(10,2) DEFAULT 100 COMMENT '最大放电功率kW',
    charge_efficiency DECIMAL(5,2) DEFAULT 0.95 COMMENT '充电效率',
    discharge_efficiency DECIMAL(5,2) DEFAULT 0.95 COMMENT '放电效率',
    soc_min DECIMAL(5,2) DEFAULT 0.1 COMMENT '最小SOC',
    soc_max DECIMAL(5,2) DEFAULT 0.9 COMMENT '最大SOC',
    status VARCHAR(20) DEFAULT 'STANDBY',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 储能数据表
CREATE TABLE IF NOT EXISTS battery_data (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    battery_id BIGINT NOT NULL,
    soc DECIMAL(5,2) COMMENT 'SOC状态',
    power DECIMAL(10,2) COMMENT '当前功率kW(正充负放)',
    voltage DECIMAL(10,2) COMMENT '电压V',
    current_val DECIMAL(10,2) COMMENT '电流A',
    temperature DECIMAL(5,2) COMMENT '温度℃',
    mode VARCHAR(20) COMMENT '模式:CHARGE/DISCHARGE/STANDBY',
    record_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_battery_time (battery_id, record_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 负载表
CREATE TABLE IF NOT EXISTS sys_load (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(50) NOT NULL COMMENT 'OFFICE/PRODUCTION/LIGHTING/CHARGING',
    rated_power DECIMAL(10,2) NOT NULL COMMENT '额定功率kW',
    priority INT DEFAULT 5 COMMENT '优先级1-10',
    is_sheddable TINYINT DEFAULT 1 COMMENT '是否可切除',
    is_impact TINYINT DEFAULT 0 COMMENT '是否冲击性负载',
    impact_peak_power DECIMAL(10,2) COMMENT '冲击峰值功率kW',
    impact_duration INT COMMENT '冲击持续时间秒',
    status VARCHAR(20) DEFAULT 'ON',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 负载数据表
CREATE TABLE IF NOT EXISTS load_data (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    load_id BIGINT NOT NULL,
    power DECIMAL(10,2) COMMENT '当前功率kW',
    voltage DECIMAL(10,2) COMMENT '电压V',
    current_val DECIMAL(10,2) COMMENT '电流A',
    power_factor DECIMAL(5,2) COMMENT '功率因数',
    record_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_load_time (load_id, record_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 电网状态表
CREATE TABLE IF NOT EXISTS grid_status (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    mode VARCHAR(20) DEFAULT 'GRID_CONNECTED' COMMENT 'GRID_CONNECTED/ISLANDED',
    voltage DECIMAL(10,2) COMMENT '电压V',
    frequency DECIMAL(5,2) COMMENT '频率Hz',
    phase_angle DECIMAL(5,2) COMMENT '相角°',
    grid_power DECIMAL(10,2) COMMENT '与电网交换功率kW(正购负售)',
    pcc_voltage DECIMAL(10,2) COMMENT 'PCC点电压V',
    pcc_current DECIMAL(10,2) COMMENT 'PCC点电流A',
    record_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_grid_time (record_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 控制策略表
CREATE TABLE IF NOT EXISTS control_strategy (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(50) NOT NULL COMMENT 'PID/MPC/RULE_BASED/ECONOMIC',
    description TEXT,
    parameters JSON COMMENT '策略参数',
    is_active TINYINT DEFAULT 0,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 告警表
CREATE TABLE IF NOT EXISTS sys_alarm (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    level VARCHAR(20) NOT NULL COMMENT 'INFO/WARNING/ERROR/CRITICAL',
    source VARCHAR(50) NOT NULL COMMENT '告警来源',
    source_id BIGINT COMMENT '来源ID',
    message VARCHAR(500) NOT NULL,
    status VARCHAR(20) DEFAULT 'ACTIVE' COMMENT 'ACTIVE/ACKNOWLEDGED/RESOLVED',
    ack_user VARCHAR(50),
    ack_time DATETIME,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_alarm_status (status, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 调度记录表
CREATE TABLE IF NOT EXISTS dispatch_record (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    action VARCHAR(50) NOT NULL,
    target_type VARCHAR(50),
    target_id BIGINT,
    before_value DECIMAL(10,2),
    after_value DECIMAL(10,2),
    reason VARCHAR(200),
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
