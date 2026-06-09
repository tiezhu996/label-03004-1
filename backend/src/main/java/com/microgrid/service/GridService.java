package com.microgrid.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.microgrid.common.BusinessException;
import com.microgrid.entity.GridStatus;
import com.microgrid.mapper.GridStatusMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class GridService {

    private final GridStatusMapper gridStatusMapper;
    private final PvService pvService;
    private final WindService windService;
    private final BatteryService batteryService;
    private final LoadService loadService;
    
    private String currentMode = "GRID_CONNECTED";
    private boolean exportEnabled = true;
    
    // 相角控制状态
    private double lastPhaseAngle = 0;
    private double phaseAngleIntegral = 0;

    public Map<String, Object> getStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("mode", currentMode);
        status.put("exportEnabled", exportEnabled);
        
        // 计算功率平衡
        BigDecimal pvPower = pvService.getTotalPower();
        BigDecimal windPower = windService.getTotalPower();
        BigDecimal batteryPower = batteryService.getTotalPower();
        BigDecimal loadPower = loadService.getTotalPower();
        
        BigDecimal generation = pvPower.add(windPower);
        BigDecimal netPower = generation.add(batteryPower).subtract(loadPower);
        
        // 电网交换功率（正为购电，负为售电）
        BigDecimal gridPower = netPower.negate();
        if ("ISLANDED".equals(currentMode)) {
            gridPower = BigDecimal.ZERO;
        }
        
        // 模拟电压和频率
        double voltage = 380;
        double frequency = 50.0;
        double phaseAngle = 0;
        
        // 根据功率不平衡调整频率（简化模拟）
        if ("ISLANDED".equals(currentMode)) {
            double imbalance = netPower.doubleValue();
            frequency = 50.0 + imbalance * 0.001; // 功率不平衡影响频率
            frequency = Math.max(49.8, Math.min(50.2, frequency));
            voltage = 380 + imbalance * 0.01;
            voltage = Math.max(361, Math.min(399, voltage)); // ±5%
            
            // 相角稳定控制 - 基于下垂控制原理
            // 相角与有功功率相关：δ = δ0 + Kp * (P - P0)
            // 相角变化率与频率偏差相关：dδ/dt = 2π * Δf
            double frequencyDeviation = frequency - 50.0;
            phaseAngleIntegral += frequencyDeviation * 0.1; // 积分频率偏差
            phaseAngle = lastPhaseAngle + frequencyDeviation * 360 * 0.005; // 相角变化
            
            // 相角限幅 (-180° ~ 180°)
            while (phaseAngle > 180) phaseAngle -= 360;
            while (phaseAngle < -180) phaseAngle += 360;
            
            // 相角稳定性检查：相角变化过快表示系统不稳定
            double phaseAngleRate = Math.abs(phaseAngle - lastPhaseAngle);
            if (phaseAngleRate > 10) { // 相角变化率超过10°/周期
                log.warn("相角变化过快: {}°/周期，系统可能失稳", phaseAngleRate);
            }
            
            lastPhaseAngle = phaseAngle;
        } else {
            // 并网模式：相角由电网决定，微网跟随
            phaseAngle = 0; // 与电网同步
            lastPhaseAngle = 0;
            phaseAngleIntegral = 0;
        }
        
        status.put("voltage", BigDecimal.valueOf(voltage).setScale(2, RoundingMode.HALF_UP));
        status.put("frequency", BigDecimal.valueOf(frequency).setScale(2, RoundingMode.HALF_UP));
        status.put("phaseAngle", BigDecimal.valueOf(phaseAngle).setScale(2, RoundingMode.HALF_UP));
        status.put("gridPower", gridPower.setScale(2, RoundingMode.HALF_UP));
        status.put("pccVoltage", BigDecimal.valueOf(voltage).setScale(2, RoundingMode.HALF_UP));
        status.put("pccCurrent", gridPower.abs().multiply(BigDecimal.valueOf(1000)).divide(BigDecimal.valueOf(380 * 1.732), 2, RoundingMode.HALF_UP));
        
        // 稳定性指标
        boolean voltageStable = voltage >= 361 && voltage <= 399;
        boolean frequencyStable = frequency >= 49.8 && frequency <= 50.2;
        boolean phaseAngleStable = Math.abs(phaseAngle) < 30; // 相角偏差小于30°
        status.put("voltageStable", voltageStable);
        status.put("frequencyStable", frequencyStable);
        status.put("phaseAngleStable", phaseAngleStable);
        status.put("systemStable", voltageStable && frequencyStable && phaseAngleStable);
        
        return status;
    }

    public void switchMode(String mode) {
        if (!"GRID_CONNECTED".equals(mode) && !"ISLANDED".equals(mode)) {
            throw new BusinessException("无效的运行模式");
        }
        this.currentMode = mode;
        log.info("电网模式切换为: {}", mode);
    }

    public void setExportEnabled(boolean enabled) {
        this.exportEnabled = enabled;
        log.info("余电上网功能: {}", enabled ? "启用" : "禁用");
    }

    public Map<String, Object> getBalance() {
        Map<String, Object> balance = new HashMap<>();
        
        BigDecimal pvPower = pvService.getTotalPower();
        BigDecimal windPower = windService.getTotalPower();
        BigDecimal batteryPower = batteryService.getTotalPower();
        BigDecimal loadPower = loadService.getTotalPower();
        
        balance.put("pvPower", pvPower);
        balance.put("windPower", windPower);
        balance.put("totalGeneration", pvPower.add(windPower));
        balance.put("batteryPower", batteryPower);
        balance.put("loadPower", loadPower);
        
        BigDecimal netPower = pvPower.add(windPower).add(batteryPower).subtract(loadPower);
        balance.put("netPower", netPower);
        
        if ("GRID_CONNECTED".equals(currentMode)) {
            if (netPower.compareTo(BigDecimal.ZERO) > 0 && exportEnabled) {
                balance.put("gridExport", netPower);
                balance.put("gridImport", BigDecimal.ZERO);
            } else if (netPower.compareTo(BigDecimal.ZERO) < 0) {
                balance.put("gridExport", BigDecimal.ZERO);
                balance.put("gridImport", netPower.abs());
            } else {
                balance.put("gridExport", BigDecimal.ZERO);
                balance.put("gridImport", BigDecimal.ZERO);
            }
        } else {
            balance.put("gridExport", BigDecimal.ZERO);
            balance.put("gridImport", BigDecimal.ZERO);
        }
        
        // 负载分类功率
        balance.put("loadByType", loadService.getPowerByType());
        
        return balance;
    }

    public void saveStatus() {
        Map<String, Object> status = getStatus();
        GridStatus entity = new GridStatus();
        entity.setMode(currentMode);
        entity.setVoltage((BigDecimal) status.get("voltage"));
        entity.setFrequency((BigDecimal) status.get("frequency"));
        entity.setPhaseAngle((BigDecimal) status.get("phaseAngle"));
        entity.setGridPower((BigDecimal) status.get("gridPower"));
        entity.setPccVoltage((BigDecimal) status.get("pccVoltage"));
        entity.setPccCurrent((BigDecimal) status.get("pccCurrent"));
        entity.setRecordTime(LocalDateTime.now());
        gridStatusMapper.insert(entity);
    }

    /**
     * 获取当前运行模式
     */
    public String getCurrentMode() {
        return currentMode;
    }

    /**
     * 计算功率不平衡量
     * @return 正值表示发电过剩，负值表示发电不足
     */
    public BigDecimal getPowerImbalance() {
        BigDecimal pvPower = pvService.getTotalPower();
        BigDecimal windPower = windService.getTotalPower();
        BigDecimal batteryPower = batteryService.getTotalPower();
        BigDecimal loadPower = loadService.getTotalPower();
        
        return pvPower.add(windPower).add(batteryPower).subtract(loadPower);
    }

    /**
     * 检查系统是否稳定
     */
    public boolean isSystemStable() {
        Map<String, Object> status = getStatus();
        Boolean stable = (Boolean) status.get("systemStable");
        return stable != null && stable;
    }

    /**
     * 获取电压偏差百分比
     */
    public double getVoltageDeviation() {
        Map<String, Object> status = getStatus();
        BigDecimal voltage = (BigDecimal) status.get("voltage");
        return (voltage.doubleValue() - 380.0) / 380.0;
    }

    /**
     * 获取频率偏差
     */
    public double getFrequencyDeviation() {
        Map<String, Object> status = getStatus();
        BigDecimal frequency = (BigDecimal) status.get("frequency");
        return frequency.doubleValue() - 50.0;
    }

    /**
     * 获取相角偏差
     */
    public double getPhaseAngleDeviation() {
        Map<String, Object> status = getStatus();
        BigDecimal phaseAngle = (BigDecimal) status.get("phaseAngle");
        return phaseAngle.doubleValue();
    }

    /**
     * 检查相角是否稳定
     */
    public boolean isPhaseAngleStable() {
        return Math.abs(lastPhaseAngle) < 30;
    }

    /**
     * 下垂控制 - 根据频率偏差调节有功功率
     * P = P0 - Kp * (f - f0)
     * @param frequencyDeviation 频率偏差 (Hz)
     * @param droopCoefficient 下垂系数 (kW/Hz)
     * @return 需要调节的功率 (kW)
     */
    public double droopControl(double frequencyDeviation, double droopCoefficient) {
        return -droopCoefficient * frequencyDeviation;
    }

    /**
     * 电压-无功下垂控制
     * Q = Q0 - Kq * (V - V0)
     * @param voltageDeviation 电压偏差百分比
     * @param droopCoefficient 下垂系数 (kVar/%)
     * @return 需要调节的无功功率 (kVar)
     */
    public double voltageQDroopControl(double voltageDeviation, double droopCoefficient) {
        return -droopCoefficient * voltageDeviation * 100;
    }
}
