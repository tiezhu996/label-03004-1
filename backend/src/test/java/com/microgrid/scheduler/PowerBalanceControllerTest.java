package com.microgrid.scheduler;

import com.microgrid.entity.BatterySystem;
import com.microgrid.entity.Load;
import com.microgrid.mapper.DispatchRecordMapper;
import com.microgrid.service.AlarmService;
import com.microgrid.service.BatteryService;
import com.microgrid.service.LoadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("功率平衡控制器测试")
class PowerBalanceControllerTest {

    @Mock
    private BatteryService batteryService;

    @Mock
    private LoadService loadService;

    @Mock
    private AlarmService alarmService;

    @Mock
    private DispatchRecordMapper dispatchRecordMapper;

    @InjectMocks
    private PowerBalanceController powerBalanceController;

    private BatterySystem mockBattery;
    private Load mockLoad;

    @BeforeEach
    void setUp() {
        mockBattery = new BatterySystem();
        mockBattery.setId(1L);
        mockBattery.setName("测试电池");
        mockBattery.setMaxChargeRate(BigDecimal.valueOf(200));
        mockBattery.setMaxDischargeRate(BigDecimal.valueOf(200));

        mockLoad = new Load();
        mockLoad.setId(1L);
        mockLoad.setName("测试负载");
        mockLoad.setRatedPower(BigDecimal.valueOf(50));
        mockLoad.setPriority(2);
        mockLoad.setIsSheddable(1);
        mockLoad.setStatus("ON");
    }

    @Test
    @DisplayName("执行电池充电")
    void testExecuteBatteryCharge() {
        when(batteryService.listSystems()).thenReturn(Collections.singletonList(mockBattery));

        powerBalanceController.executeBatteryCharge(100);

        verify(batteryService).charge(eq(1L), any(BigDecimal.class));
        verify(dispatchRecordMapper).insert(any());
    }

    @Test
    @DisplayName("执行电池放电")
    void testExecuteBatteryDischarge() {
        when(batteryService.listSystems()).thenReturn(Collections.singletonList(mockBattery));

        powerBalanceController.executeBatteryDischarge(100);

        verify(batteryService).discharge(eq(1L), any(BigDecimal.class));
        verify(dispatchRecordMapper).insert(any());
    }

    @Test
    @DisplayName("执行负载切除")
    void testExecuteLoadShedding() {
        when(loadService.listLoads()).thenReturn(Collections.singletonList(mockLoad));

        powerBalanceController.executeLoadShedding(100);

        verify(loadService).switchLoad(eq(1L), eq("OFF"));
        verify(alarmService).createAlarm(eq("WARNING"), eq("LOAD"), eq(1L), anyString());
        verify(dispatchRecordMapper).insert(any());
    }

    @Test
    @DisplayName("执行负载恢复")
    void testExecuteLoadRestore() {
        mockLoad.setStatus("OFF");
        when(loadService.listLoads()).thenReturn(Collections.singletonList(mockLoad));

        powerBalanceController.executeLoadRestore();

        verify(loadService).switchLoad(eq(1L), eq("ON"));
        verify(dispatchRecordMapper).insert(any());
    }

    @Test
    @DisplayName("控制动作分发-充电")
    void testExecuteControlActionCharge() {
        when(batteryService.listSystems()).thenReturn(Collections.singletonList(mockBattery));

        powerBalanceController.executeControlAction("CHARGE_BATTERY", 100, 50);

        verify(batteryService).charge(eq(1L), any(BigDecimal.class));
    }

    @Test
    @DisplayName("控制动作分发-放电")
    void testExecuteControlActionDischarge() {
        when(batteryService.listSystems()).thenReturn(Collections.singletonList(mockBattery));

        powerBalanceController.executeControlAction("DISCHARGE_BATTERY", -100, -50);

        verify(batteryService).discharge(eq(1L), any(BigDecimal.class));
    }

    @Test
    @DisplayName("控制动作分发-无动作")
    void testExecuteControlActionNone() {
        powerBalanceController.executeControlAction("NONE", 0, 0);
        powerBalanceController.executeControlAction("MAINTAIN", 0, 0);
        powerBalanceController.executeControlAction(null, 0, 0);

        verifyNoInteractions(batteryService);
        verifyNoInteractions(loadService);
    }

    @Test
    @DisplayName("多电池充电功率分配")
    void testMultipleBatteryCharge() {
        BatterySystem battery2 = new BatterySystem();
        battery2.setId(2L);
        battery2.setName("测试电池2");
        battery2.setMaxChargeRate(BigDecimal.valueOf(150));

        when(batteryService.listSystems()).thenReturn(Arrays.asList(mockBattery, battery2));

        powerBalanceController.executeBatteryCharge(300);

        verify(batteryService).charge(eq(1L), any(BigDecimal.class));
        verify(batteryService).charge(eq(2L), any(BigDecimal.class));
    }

    @Test
    @DisplayName("按优先级切除负载")
    void testLoadSheddingByPriority() {
        Load highPriorityLoad = new Load();
        highPriorityLoad.setId(2L);
        highPriorityLoad.setName("高优先级负载");
        highPriorityLoad.setRatedPower(BigDecimal.valueOf(100));
        highPriorityLoad.setPriority(5);
        highPriorityLoad.setIsSheddable(1);
        highPriorityLoad.setStatus("ON");

        when(loadService.listLoads()).thenReturn(Arrays.asList(highPriorityLoad, mockLoad));

        powerBalanceController.executeLoadShedding(50);

        // 应该先切除低优先级的mockLoad(优先级2)，而不是highPriorityLoad(优先级5)
        verify(loadService).switchLoad(eq(1L), eq("OFF"));
        verify(loadService, never()).switchLoad(eq(2L), anyString());
    }
}
