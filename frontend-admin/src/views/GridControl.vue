<template>
  <div class="page-container">
    <el-row :gutter="16" class="top-row">
      <el-col :xs="24" :sm="24" :md="12">
        <div class="card status-card">
          <div class="card-header">
            <span class="card-title">电网状态</span>
            <el-tag :type="gridStatus.systemStable ? 'success' : 'danger'" size="small">
              {{ gridStatus.systemStable ? '系统稳定' : '系统异常' }}
            </el-tag>
          </div>
          <div class="status-body">
            <el-descriptions :column="descColumn" border size="small">
              <el-descriptions-item label="运行模式">
                <el-tag :type="gridStatus.mode === 'GRID_CONNECTED' ? 'success' : 'warning'" size="small">
                  {{ gridStatus.mode === 'GRID_CONNECTED' ? '并网模式' : '离网模式' }}
                </el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="余电上网">
                <el-tag :type="gridStatus.exportEnabled ? 'success' : 'info'" size="small">
                  {{ gridStatus.exportEnabled ? '已启用' : '已禁用' }}
                </el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="电压">
                <span :class="{ warning: !gridStatus.voltageStable }">{{ gridStatus.voltage?.toFixed(1) }} V</span>
              </el-descriptions-item>
              <el-descriptions-item label="频率">
                <span :class="{ warning: !gridStatus.frequencyStable }">{{ gridStatus.frequency?.toFixed(2) }} Hz</span>
              </el-descriptions-item>
              <el-descriptions-item label="相角">{{ gridStatus.phaseAngle?.toFixed(2) }}°</el-descriptions-item>
              <el-descriptions-item label="电网交换功率">
                <span :class="{ success: gridStatus.gridPower < 0, danger: gridStatus.gridPower > 0 }">
                  {{ gridStatus.gridPower?.toFixed(1) }} kW
                </span>
              </el-descriptions-item>
              <el-descriptions-item label="PCC电压">{{ gridStatus.pccVoltage?.toFixed(1) }} V</el-descriptions-item>
              <el-descriptions-item label="PCC电流">{{ gridStatus.pccCurrent?.toFixed(1) }} A</el-descriptions-item>
            </el-descriptions>

            <div class="control-actions">
              <div class="btn-row">
                <el-button type="primary" size="small" @click="handleSwitchMode('GRID_CONNECTED')" :disabled="gridStatus.mode === 'GRID_CONNECTED'">
                  切换并网
                </el-button>
                <el-button type="warning" size="small" @click="handleSwitchMode('ISLANDED')" :disabled="gridStatus.mode === 'ISLANDED'">
                  切换离网
                </el-button>
              </div>
              <el-button :type="gridStatus.exportEnabled ? 'info' : 'success'" size="small" @click="handleToggleExport" class="export-btn">
                {{ gridStatus.exportEnabled ? '禁用余电上网' : '启用余电上网' }}
              </el-button>
            </div>
          </div>
        </div>
      </el-col>

      <el-col :xs="24" :sm="24" :md="12">
        <div class="card chart-card">
          <div class="card-header">
            <span class="card-title">功率平衡</span>
          </div>
          <div ref="balanceChartRef" class="chart-box"></div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="mt-16">
      <el-col :xs="24" :sm="12" :md="12">
        <div class="card">
          <div class="card-header">
            <span class="card-title">电压监测</span>
          </div>
          <div class="gauge-container">
            <div ref="voltageGaugeRef" class="gauge-box"></div>
            <div class="gauge-info">
              <div class="range">正常范围: 361V - 399V (±5%)</div>
              <div class="current">当前: {{ gridStatus.voltage?.toFixed(1) }} V</div>
            </div>
          </div>
        </div>
      </el-col>
      <el-col :xs="24" :sm="12" :md="12">
        <div class="card">
          <div class="card-header">
            <span class="card-title">频率监测</span>
          </div>
          <div class="gauge-container">
            <div ref="freqGaugeRef" class="gauge-box"></div>
            <div class="gauge-info">
              <div class="range">正常范围: 49.8Hz - 50.2Hz (±0.2Hz)</div>
              <div class="current">当前: {{ gridStatus.frequency?.toFixed(2) }} Hz</div>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getGridStatus, getGridBalance, switchGridMode, setGridExport } from '@/api'

const gridStatus = ref({})
const balance = ref({})
const balanceChartRef = ref()
const voltageGaugeRef = ref()
const freqGaugeRef = ref()
const windowWidth = ref(window.innerWidth)
let balanceChart, voltageGauge, freqGauge, timer

const descColumn = computed(() => windowWidth.value < 768 ? 1 : 2)

const fetchData = async () => {
  gridStatus.value = await getGridStatus()
  balance.value = await getGridBalance()
  updateCharts()
}

const updateCharts = () => {
  if (balanceChart) {
    balanceChart.setOption({
      series: [{
        data: [
          { value: balance.value.pvPower || 0, name: '光伏' },
          { value: balance.value.windPower || 0, name: '风电' },
          { value: Math.abs(balance.value.batteryPower || 0), name: '储能' },
          { value: balance.value.loadPower || 0, name: '负载' },
          { value: Math.abs(balance.value.gridImport || 0) + Math.abs(balance.value.gridExport || 0), name: '电网' }
        ]
      }]
    })
  }

  if (voltageGauge) {
    voltageGauge.setOption({
      series: [{ data: [{ value: gridStatus.value.voltage || 380 }] }]
    })
  }

  if (freqGauge) {
    freqGauge.setOption({
      series: [{ data: [{ value: gridStatus.value.frequency || 50 }] }]
    })
  }
}

const handleSwitchMode = async (mode) => {
  const modeText = mode === 'GRID_CONNECTED' ? '并网' : '离网'
  await ElMessageBox.confirm(`确定要切换到${modeText}模式吗？`, '提示', { type: 'warning' })
  await switchGridMode(mode)
  ElMessage.success(`已切换到${modeText}模式`)
  fetchData()
}

const handleToggleExport = async () => {
  const enabled = !gridStatus.value.exportEnabled
  await setGridExport(enabled)
  ElMessage.success(`余电上网已${enabled ? '启用' : '禁用'}`)
  fetchData()
}

const resizeCharts = () => {
  windowWidth.value = window.innerWidth
  balanceChart?.resize()
  voltageGauge?.resize()
  freqGauge?.resize()
}

onMounted(() => {
  balanceChart = echarts.init(balanceChartRef.value)
  balanceChart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0 },
    series: [{
      type: 'pie',
      radius: ['40%', '70%'],
      label: { formatter: '{b}: {c} kW' },
      data: []
    }]
  })

  voltageGauge = echarts.init(voltageGaugeRef.value)
  voltageGauge.setOption({
    series: [{
      type: 'gauge',
      min: 340,
      max: 420,
      splitNumber: 4,
      radius: '85%',
      axisLine: {
        lineStyle: {
          width: 12,
          color: [[0.25, '#F56C6C'], [0.5, '#E6A23C'], [0.75, '#67C23A'], [1, '#F56C6C']]
        }
      },
      axisTick: { show: false },
      splitLine: { length: 12, lineStyle: { width: 2, color: '#999' } },
      axisLabel: { distance: 18, fontSize: 11, color: '#666' },
      pointer: { width: 4, length: '60%' },
      detail: { 
        formatter: '{value} V', 
        fontSize: 14, 
        offsetCenter: [0, '70%'],
        color: '#303133'
      },
      data: [{ value: 380 }]
    }]
  })

  freqGauge = echarts.init(freqGaugeRef.value)
  freqGauge.setOption({
    series: [{
      type: 'gauge',
      min: 49.5,
      max: 50.5,
      splitNumber: 4,
      radius: '85%',
      axisLine: {
        lineStyle: {
          width: 12,
          color: [[0.3, '#F56C6C'], [0.4, '#E6A23C'], [0.6, '#67C23A'], [0.7, '#E6A23C'], [1, '#F56C6C']]
        }
      },
      axisTick: { show: false },
      splitLine: { length: 12, lineStyle: { width: 2, color: '#999' } },
      axisLabel: { distance: 18, fontSize: 11, color: '#666' },
      pointer: { width: 4, length: '60%' },
      detail: { 
        formatter: '{value} Hz', 
        fontSize: 14, 
        offsetCenter: [0, '70%'],
        color: '#303133'
      },
      data: [{ value: 50 }]
    }]
  })

  fetchData()
  timer = setInterval(fetchData, 3000)
  window.addEventListener('resize', resizeCharts)
})

onUnmounted(() => {
  clearInterval(timer)
  window.removeEventListener('resize', resizeCharts)
  balanceChart?.dispose()
  voltageGauge?.dispose()
  freqGauge?.dispose()
})
</script>

<style lang="scss" scoped>
// 第一行卡片等高
.top-row {
  display: flex;
  flex-wrap: wrap;
  
  .el-col {
    display: flex;
    margin-bottom: 16px;
  }
  
  .card {
    width: 100%;
    display: flex;
    flex-direction: column;
  }
}

.status-card {
  .card-header {
    flex-shrink: 0;
  }
  
  .status-body {
    flex: 1;
    display: flex;
    flex-direction: column;
  }
  
  .control-actions {
    margin-top: auto;
    padding-top: 16px;
  }
}

.chart-card {
  .chart-box {
    flex: 1;
    min-height: 280px;
  }
}

.chart-box {
  height: 280px;
  @media (max-width: 768px) { height: 260px; }
}

.gauge-box {
  height: 180px;
  @media (max-width: 768px) { height: 160px; }
}

.control-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  
  .btn-row {
    display: flex;
    gap: 8px;
  }
  
  @media (max-width: 480px) {
    flex-direction: column;
    align-items: stretch;
    
    .btn-row {
      width: 100%;
      .el-button { flex: 1; }
    }
    
    .export-btn {
      width: 100%;
    }
  }
}

.gauge-container {
  .gauge-info {
    text-align: center;
    padding-top: 8px;
    .range { font-size: 12px; color: #909399; }
    .current { font-size: 14px; font-weight: 600; margin-top: 4px; }
  }
}

.warning { color: #F56C6C; font-weight: 600; }
.success { color: #67C23A; }
.danger { color: #F56C6C; }

.el-row {
  .el-col {
    margin-bottom: 16px;
  }
}
</style>
