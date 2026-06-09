package com.microgrid.scheduler;

import com.microgrid.entity.ControlStrategy;
import com.microgrid.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 闭环控制调度器（重构版）
 * 
 * 职责已拆分到以下控制器：
 * - PowerBalanceController: 功率平衡控制（储能充放电、负载切除/恢复）
 * - StabilityController: 电压/频率稳定性控制（下垂控制、二次调频、无功补偿）
 * - EconomicOptimizer: 经济优化控制（峰谷套利、自发自用优化）
 * - DemandResponseService: 需求响应管理（基于电价的负载调度）
 * - ImpactLoadDetector: 冲击负载检测与响应
 * 
 * 本类仅负责：
 * 1. 主控制循环调度
 * 2. 系统状态采集
 * 3. 控制策略执行协调
 * 4. 告警检查触发
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ControlLoopScheduler {

    // 核心服务
    private final ControlService controlService;
    private final GridService gridService;
    private final PvService pvService;
    private final WindService windService;
    private final BatteryService batteryService;
    private final LoadService loadService;
    private final AlarmService alarmService;

    // 拆分出的控制器
    private final PowerBalanceController powerBalanceController;
    private final StabilityController stabilityController;
    private final EconomicOptimizer economicOptimizer;
    private final DemandResponseService demandResponseService;
    private final ImpactLoadDetector impactLoadDetector;

    /**
     * 主控制循环 - 每5秒执行一次
     * 协调各控制器执行控制任务
     */
    @Scheduled(fixedRate = 5000)
    public void executeControlLoop() {
        try {
            // 1. 采集系统状态
            SystemState state = collectSystemState();

            // 2. 冲击负载检测与响应
            impactLoadDetector.detectAndRespond(state.loadPower);

            // 3. 执行控制策略
            executeControlStrategy(state);

            // 4. 稳定性控制（孤岛模式）
            stabilityController.stabilizeSystem(state.gridStatus, state.powerImbalance);

            // 5. 经济优化控制
            economicOptimizer.executeEconomicOptimization(
                state.powerImbalance, state.pvPower, state.windPower);

            // 6. 需求响应
            demandResponseService.executeDemandResponse(state.powerImbalance);

            // 7. 告警检查
            alarmService.checkAndGenerateAlarms(state.gridStatus);

            log.debug("控制循环完成 - 发电:{:.1f}kW 负载:{:.1f}kW 储能:{:.1f}kW 不平衡:{:.1f}kW",
                state.generation, state.loadPower, state.batteryPower, state.powerImbalance);

        } catch (Exception e) {
            log.error("控制循环执行异常", e);
        }
    }

    /**
     * 采集系统状态
     */
    private SystemState collectSystemState() {
        SystemState state = new SystemState();
        
        state.gridStatus = gridService.getStatus();
        state.pvPower = pvService.getTotalPower().doubleValue();
        state.windPower = windService.getTotalPower().doubleValue();
        state.loadPower = loadService.getTotalPower().doubleValue();
        state.batteryPower = batteryService.getTotalPower().doubleValue();
        
        state.generation = state.pvPower + state.windPower;
        state.powerImbalance = state.generation + state.batteryPower - state.loadPower;
        
        return state;
    }

    /**
     * 执行控制策略
     */
    private void executeControlStrategy(SystemState state) {
        ControlStrategy activeStrategy = controlService.getActiveStrategy();
        if (activeStrategy == null) {
            return;
        }

        Map<String, Object> controlResult = controlService.executeControl(state.powerImbalance);
        String action = (String) controlResult.get("action");

        // 获取控制输出
        double controlOutput = 0;
        if (controlResult.containsKey("output")) {
            controlOutput = ((BigDecimal) controlResult.get("output")).doubleValue();
        } else if (controlResult.containsKey("optimalOutput")) {
            controlOutput = ((BigDecimal) controlResult.get("optimalOutput")).doubleValue();
        }

        // 委托给PowerBalanceController执行
        powerBalanceController.executeControlAction(action, controlOutput, state.powerImbalance);
    }

    /**
     * 系统状态数据类
     */
    private static class SystemState {
        Map<String, Object> gridStatus;
        double pvPower;
        double windPower;
        double loadPower;
        double batteryPower;
        double generation;
        double powerImbalance;
    }
}
