<template>
  <div class="page-container dashboard">
    <!-- 统计卡片 -->
    <el-row :gutter="16" class="mb-24 stat-row">
      <el-col :xs="12" :sm="8" :md="4">
        <div class="card stat-card">
          <div class="stat-value">{{ overview.totalGeneration?.toFixed(1) || 0 }}</div>
          <div class="stat-label">总发电功率 (kW)</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="8" :md="4">
        <div class="card stat-card success">
          <div class="stat-value">{{ overview.pvPower?.toFixed(1) || 0 }}</div>
          <div class="stat-label">光伏功率 (kW)</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="8" :md="4">
        <div class="card stat-card">
          <div class="stat-value">{{ overview.windPower?.toFixed(1) || 0 }}</div>
          <div class="stat-label">风电功率 (kW)</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="8" :md="4">
        <div class="card stat-card warning">
          <div class="stat-value">{{ overview.loadPower?.toFixed(1) || 0 }}</div>
          <div class="stat-label">负载功率 (kW)</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="8" :md="4">
        <div class="card stat-card" :class="{ danger: overview.gridPower > 0 }">
          <div class="stat-value">{{ overview.gridPower?.toFixed(1) || 0 }}</div>
          <div class="stat-label">电网交换 (kW)</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="8" :md="4">
        <div class="card stat-card success">
          <div class="stat-value">{{ overview.selfSufficiency || 0 }}%</div>
          <div class="stat-label">自给率</div>
        </div>
      </el-col>
    </el-row>

    <!-- 系统状态 -->
    <el-row :gutter="16" class="mb-24 status-row">
      <el-col :xs="24" :sm="24" :md="8">
        <div class="card status-card">
          <div class="card-header">
            <span class="card-title">电网状态</span>
            <el-tag :type="overview.systemStable ? 'success' : 'danger'" size="small">
              {{ overview.systemStable ? '系统稳定' : '系统异常' }}
            </el-tag>
          </div>
          <div class="status-content">
            <el-descriptions :column="1" border size="small">
              <el-descriptions-item label="运行模式">
                <el-tag size="small">{{ overview.gridMode === 'GRID_CONNECTED' ? '并网' : '离网' }}</el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="电压">{{ overview.voltage?.toFixed(1) }} V</el-descriptions-item>
              <el-descriptions-item label="频率">{{ overview.frequency?.toFixed(2) }} Hz</el-descriptions-item>
            </el-descriptions>
          </div>
        </div>
      </el-col>
      <el-col :xs="24" :sm="12" :md="8">
        <div class="card status-card">
          <div class="card-header">
            <span class="card-title">储能状态</span>
          </div>
          <div class="status-content">
            <div ref="batteryChartRef" class="chart-container chart-sm"></div>
          </div>
        </div>
      </el-col>
      <el-col :xs="24" :sm="12" :md="8">
        <div class="card status-card">
          <div class="card-header">
            <span class="card-title">告警统计</span>
          </div>
          <div class="status-content alarm-content">
            <div class="alarm-grid">
              <div class="alarm-stat critical">
                <div class="num">{{ overview.alarmStats?.critical || 0 }}</div>
                <div class="label">严重</div>
              </div>
              <div class="alarm-stat error">
                <div class="num">{{ overview.alarmStats?.error || 0 }}</div>
                <div class="label">错误</div>
              </div>
              <div class="alarm-stat warning">
                <div class="num">{{ overview.alarmStats?.warning || 0 }}</div>
                <div class="label">警告</div>
              </div>
              <div class="alarm-stat info">
                <div class="num">{{ overview.alarmStats?.info || 0 }}</div>
                <div class="label">信息</div>
              </div>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 趋势图表 -->
    <el-row :gutter="16">
      <el-col :xs="24" :md="12">
        <div class="card">
          <div class="card-header">
            <span class="card-title">发电趋势</span>
          </div>
          <div ref="genChartRef" class="chart-container chart-lg"></div>
        </div>
      </el-col>
      <el-col :xs="24" :md="12">
        <div class="card">
          <div class="card-header">
            <span class="card-title">负载趋势</span>
          </div>
          <div ref="loadChartRef" class="chart-container chart-lg"></div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import * as echarts from 'echarts'
import { getDashboardOverview, getDashboardTrends, getBatteryRealtimeData } from '@/api'

const overview = ref({})
const batteryChartRef = ref()
const genChartRef = ref()
const loadChartRef = ref()
let batteryChart, genChart, loadChart
let timer

const resizeCharts = () => {
  batteryChart?.resize()
  genChart?.resize()
  loadChart?.resize()
}

const fetchData = async () => {
  overview.value = await getDashboardOverview()
  
  // 储能图表
  const batteryData = await getBatteryRealtimeData()
  if (batteryChart) {
    batteryChart.setOption({
      series: [{
        data: batteryData.map(b => ({
          value: b.soc,
          name: b.name
        }))
      }]
    })
  }
}

const fetchTrends = async () => {
  const genData = await getDashboardTrends('generation', 24)
  const loadData = await getDashboardTrends('load', 24)
  
  if (genChart) {
    genChart.setOption({
      xAxis: { data: genData.data.map(d => d.time.substring(11, 16)) },
      series: [
        { name: '光伏', data: genData.data.map(d => d.pv) },
        { name: '风电', data: genData.data.map(d => d.wind) }
      ]
    })
  }
  
  if (loadChart) {
    loadChart.setOption({
      xAxis: { data: loadData.data.map(d => d.time.substring(11, 16)) },
      series: [
        { name: '总负载', data: loadData.data.map(d => d.total) },
        { name: '生产', data: loadData.data.map(d => d.production) },
        { name: '办公', data: loadData.data.map(d => d.office) }
      ]
    })
  }
}

onMounted(() => {
  // 初始化图表
  batteryChart = echarts.init(batteryChartRef.value)
  batteryChart.setOption({
    tooltip: { trigger: 'item' },
    series: [{
      type: 'pie',
      radius: ['50%', '70%'],
      label: { show: true, formatter: '{b}: {c}%' },
      data: []
    }]
  })

  genChart = echarts.init(genChartRef.value)
  genChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['光伏', '风电'] },
    grid: { left: 50, right: 20, bottom: 30, top: 40 },
    xAxis: { type: 'category', data: [] },
    yAxis: { type: 'value', name: 'kW' },
    series: [
      { name: '光伏', type: 'line', smooth: true, areaStyle: { opacity: 0.3 }, itemStyle: { color: '#67C23A' } },
      { name: '风电', type: 'line', smooth: true, areaStyle: { opacity: 0.3 }, itemStyle: { color: '#409EFF' } }
    ]
  })

  loadChart = echarts.init(loadChartRef.value)
  loadChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['总负载', '生产', '办公'] },
    grid: { left: 50, right: 20, bottom: 30, top: 40 },
    xAxis: { type: 'category', data: [] },
    yAxis: { type: 'value', name: 'kW' },
    series: [
      { name: '总负载', type: 'line', smooth: true, itemStyle: { color: '#E6A23C' } },
      { name: '生产', type: 'line', smooth: true, itemStyle: { color: '#F56C6C' } },
      { name: '办公', type: 'line', smooth: true, itemStyle: { color: '#909399' } }
    ]
  })

  fetchData()
  fetchTrends()
  timer = setInterval(fetchData, 5000)
  window.addEventListener('resize', resizeCharts)
})

onUnmounted(() => {
  clearInterval(timer)
  window.removeEventListener('resize', resizeCharts)
  batteryChart?.dispose()
  genChart?.dispose()
  loadChart?.dispose()
})
</script>

<style lang="scss" scoped>
.dashboard {
  .stat-row {
    .el-col {
      margin-bottom: 16px;
    }
  }
  
  .status-row {
    display: flex;
    flex-wrap: wrap;
    
    .el-col {
      margin-bottom: 16px;
      display: flex;
    }
    
    .card {
      width: 100%;
    }
  }
}

// 状态卡片等高
.status-card {
  display: flex;
  flex-direction: column;
  min-height: 220px;
  
  .card-header {
    flex-shrink: 0;
  }
  
  .status-content {
    flex: 1;
    display: flex;
    flex-direction: column;
    justify-content: center;
    
    &.alarm-content {
      padding: 8px 0;
    }
  }
  
  @media (max-width: 768px) {
    min-height: auto;
  }
}

// 告警统计网格
.alarm-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  padding: 0 4px;
}

.chart-container {
  width: 100%;
  
  &.chart-sm {
    height: 140px;
  }
  
  &.chart-lg {
    height: 300px;
    
    @media (max-width: 768px) {
      height: 250px;
    }
    
    @media (max-width: 480px) {
      height: 220px;
    }
  }
}

.alarm-stat {
  text-align: center;
  padding: 14px 4px;
  border-radius: 8px;
  
  .num {
    font-size: 24px;
    font-weight: 700;
  }
  
  .label {
    font-size: 12px;
    margin-top: 4px;
    color: #606266;
  }
  
  &.critical { background: #fef0f0; .num { color: #F56C6C; } }
  &.error { background: #fdf6ec; .num { color: #E6A23C; } }
  &.warning { background: #fdf6ec; .num { color: #E6A23C; } }
  &.info { background: #f4f4f5; .num { color: #909399; } }
}
</style>
