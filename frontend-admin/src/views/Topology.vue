<template>
  <div class="page-container">
    <div class="card">
      <div class="card-header">
        <span class="card-title">微网系统拓扑图</span>
        <div class="header-actions">
          <el-switch v-model="useSvgView" active-text="SVG视图" inactive-text="卡片视图" style="margin-right: 16px"/>
          <el-button type="primary" @click="fetchData(true)" :disabled="loading" class="refresh-btn">刷新数据</el-button>
        </div>
      </div>
      
      <!-- SVG拓扑视图 -->
      <div v-if="useSvgView" class="svg-topology-wrapper">
        <TopologySvg 
          :pvSystems="topology.pvSystems"
          :windSystems="topology.windSystems"
          :batterySystems="topology.batterySystems"
          :loads="topology.loads"
          :grid="topology.grid"
        />
        <div class="svg-legend">
          <div class="legend-item"><span class="legend-color" style="background:#67C23A"></span>光伏发电</div>
          <div class="legend-item"><span class="legend-color" style="background:#409EFF"></span>风力发电</div>
          <div class="legend-item"><span class="legend-color" style="background:#E6A23C"></span>储能系统</div>
          <div class="legend-item"><span class="legend-color" style="background:#F56C6C"></span>负载消耗</div>
          <div class="legend-item"><span class="legend-line solid"></span>连接/合闸</div>
          <div class="legend-item"><span class="legend-line dashed"></span>断开/分闸</div>
        </div>
      </div>
      
      <!-- 卡片拓扑视图 -->
      <div v-else class="topology-container">
        <!-- 发电侧 -->
        <div class="topology-section generation">
          <h3>发电侧</h3>
          <div class="nodes">
            <div v-for="pv in topology.pvSystems" :key="'pv-'+pv.id" class="node pv-node">
              <el-icon :size="32" color="#67C23A"><Sunny /></el-icon>
              <div class="node-name">{{ pv.name }}</div>
              <div class="node-value">{{ pv.power?.toFixed(1) }} kW</div>
              <el-tag size="small" :type="pv.status === 'RUNNING' ? 'success' : 'info'">{{ pv.status }}</el-tag>
            </div>
            <div v-for="wind in topology.windSystems" :key="'wind-'+wind.id" class="node wind-node">
              <svg viewBox="0 0 24 24" width="32" height="32" fill="#409EFF">
                <path d="M4 10a1 1 0 0 1 1-1h6V4a1 1 0 0 1 1.707-.707l8 8a1 1 0 0 1 0 1.414l-8 8A1 1 0 0 1 11 20v-5H5a1 1 0 0 1-1-1v-4z"/>
              </svg>
              <div class="node-name">{{ wind.name }}</div>
              <div class="node-value">{{ wind.power?.toFixed(1) }} kW</div>
              <el-tag size="small" :type="wind.status === 'RUNNING' ? 'success' : 'info'">{{ wind.status }}</el-tag>
            </div>
          </div>
        </div>

        <!-- 母线 -->
        <div class="bus-bar">
          <div class="bus-line"></div>
          <div class="bus-info">
            <div>电压: {{ topology.grid?.voltage?.toFixed(1) }} V</div>
            <div>频率: {{ topology.grid?.frequency?.toFixed(2) }} Hz</div>
          </div>
        </div>

        <!-- 加载遮罩 -->
        <div v-if="refreshing" class="loading-overlay">
          <div class="loading-spinner"></div>
          <span>数据刷新中...</span>
        </div>

        <!-- 储能 -->
        <div class="topology-section storage">
          <h3>储能系统</h3>
          <div class="nodes">
            <div v-for="bat in topology.batterySystems" :key="'bat-'+bat.id" class="node battery-node">
              <el-icon :size="32" color="#E6A23C"><Coin /></el-icon>
              <div class="node-name">{{ bat.name }}</div>
              <div class="node-value">SOC: {{ bat.soc?.toFixed(1) }}%</div>
              <div class="node-value">{{ bat.power?.toFixed(1) }} kW</div>
              <el-tag size="small" :type="getModeType(bat.mode)">{{ getModeText(bat.mode) }}</el-tag>
            </div>
          </div>
        </div>

        <!-- 电网 -->
        <div class="topology-section grid">
          <h3>电网连接</h3>
          <div class="nodes">
            <div class="node grid-node">
              <el-icon :size="40" color="#409EFF"><Connection /></el-icon>
              <div class="node-name">公共电网</div>
              <div class="node-value">{{ topology.grid?.gridPower?.toFixed(1) }} kW</div>
              <el-tag size="small" :type="topology.grid?.mode === 'GRID_CONNECTED' ? 'success' : 'warning'">
                {{ topology.grid?.mode === 'GRID_CONNECTED' ? '并网' : '离网' }}
              </el-tag>
            </div>
          </div>
        </div>

        <!-- 负载侧 -->
        <div class="topology-section loads">
          <h3>负载侧</h3>
          <div class="nodes">
            <div v-for="load in topology.loads" :key="'load-'+load.id" class="node load-node" :class="{ impact: load.isImpact }">
              <el-icon :size="24" :color="getLoadColor(load.type)">
                <component :is="getLoadIcon(load.type)" />
              </el-icon>
              <div class="node-name">{{ load.name }}</div>
              <div class="node-value">{{ load.power?.toFixed(1) }} kW</div>
              <el-tag size="small" :type="load.status === 'ON' ? 'success' : 'info'">{{ load.status }}</el-tag>
            </div>
          </div>
        </div>
      </div>

      <!-- 功率平衡 -->
      <div class="balance-info">
        <el-row :gutter="16">
          <el-col :span="4">
            <div class="balance-item">
              <span class="label">总发电</span>
              <span class="value success">{{ topology.balance?.totalGeneration?.toFixed(1) }} kW</span>
            </div>
          </el-col>
          <el-col :span="4">
            <div class="balance-item">
              <span class="label">储能功率</span>
              <span class="value" :class="{ warning: topology.balance?.batteryPower < 0 }">{{ topology.balance?.batteryPower?.toFixed(1) }} kW</span>
            </div>
          </el-col>
          <el-col :span="4">
            <div class="balance-item">
              <span class="label">总负载</span>
              <span class="value danger">{{ topology.balance?.loadPower?.toFixed(1) }} kW</span>
            </div>
          </el-col>
          <el-col :span="4">
            <div class="balance-item">
              <span class="label">购电</span>
              <span class="value">{{ topology.balance?.gridImport?.toFixed(1) }} kW</span>
            </div>
          </el-col>
          <el-col :span="4">
            <div class="balance-item">
              <span class="label">售电</span>
              <span class="value success">{{ topology.balance?.gridExport?.toFixed(1) }} kW</span>
            </div>
          </el-col>
          <el-col :span="4">
            <div class="balance-item">
              <span class="label">净功率</span>
              <span class="value" :class="{ success: topology.balance?.netPower >= 0, danger: topology.balance?.netPower < 0 }">
                {{ topology.balance?.netPower?.toFixed(1) }} kW
              </span>
            </div>
          </el-col>
        </el-row>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { getDashboardTopology } from '@/api'
import TopologySvg from '@/components/TopologySvg.vue'

const topology = ref({})
const loading = ref(false)
const refreshing = ref(false)
const useSvgView = ref(true)
let timer

const fetchData = async (isManual = false) => {
  if (isManual) {
    refreshing.value = true
    loading.value = true
  }
  try {
    topology.value = await getDashboardTopology()
  } finally {
    if (isManual) {
      loading.value = false
      setTimeout(() => { refreshing.value = false }, 300)
    }
  }
}

const getModeType = (mode) => {
  const map = { CHARGE: 'primary', DISCHARGE: 'warning', STANDBY: 'info' }
  return map[mode] || 'info'
}

const getModeText = (mode) => {
  const map = { CHARGE: '充电', DISCHARGE: '放电', STANDBY: '待机' }
  return map[mode] || mode
}

const getLoadIcon = (type) => {
  const map = { OFFICE: 'OfficeBuilding', PRODUCTION: 'SetUp', LIGHTING: 'Sunny', CHARGING: 'Van' }
  return map[type] || 'Box'
}

const getLoadColor = (type) => {
  const map = { OFFICE: '#409EFF', PRODUCTION: '#F56C6C', LIGHTING: '#E6A23C', CHARGING: '#67C23A' }
  return map[type] || '#909399'
}

onMounted(() => {
  fetchData(false)
  timer = setInterval(() => fetchData(false), 3000)
})

onUnmounted(() => clearInterval(timer))
</script>

<style lang="scss" scoped>
.page-container {
  padding: 16px;
}

.card {
  background: #fff;
  border-radius: 8px;
  box-shadow: 0 2px 12px rgba(0,0,0,0.1);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16px 20px;
  border-bottom: 1px solid #ebeef5;
  
  .card-title {
    font-size: 16px;
    font-weight: 600;
    color: #303133;
  }
  
  .header-actions {
    display: flex;
    align-items: center;
  }
}

.svg-topology-wrapper {
  padding: 16px;
  
  .svg-legend {
    display: flex;
    justify-content: center;
    gap: 24px;
    margin-top: 16px;
    padding: 12px;
    background: #fff;
    border-radius: 8px;
    flex-wrap: wrap;
    
    .legend-item {
      display: flex;
      align-items: center;
      gap: 8px;
      font-size: 12px;
      color: #606266;
    }
    
    .legend-color {
      width: 16px;
      height: 16px;
      border-radius: 4px;
    }
    
    .legend-line {
      width: 24px;
      height: 3px;
      
      &.solid {
        background: #409EFF;
      }
      
      &.dashed {
        background: repeating-linear-gradient(90deg, #909399 0, #909399 4px, transparent 4px, transparent 8px);
      }
    }
  }
}

.topology-container {
  display: flex;
  flex-direction: column;
  gap: 24px;
  padding: 24px;
  background: #f8f9fa;
  border-radius: 0 0 8px 8px;
  position: relative;
  
  @media (max-width: 767px) {
    padding: 16px;
    gap: 16px;
  }
}

.loading-overlay {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(255, 255, 255, 0.85);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  z-index: 10;
  border-radius: 0 0 8px 8px;
  
  span {
    color: #409EFF;
    font-size: 14px;
  }
}

.loading-spinner {
  width: 40px;
  height: 40px;
  border: 3px solid #e0e0e0;
  border-top-color: #409EFF;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

.refresh-btn {
  width: 100px;
}

.topology-section {
  h3 {
    font-size: 14px;
    color: #606266;
    margin-bottom: 12px;
    padding-left: 8px;
    border-left: 3px solid #409EFF;
  }

  .nodes {
    display: flex;
    flex-wrap: wrap;
    gap: 16px;
    
    @media (max-width: 767px) {
      gap: 12px;
    }
  }
}

.node {
  background: #fff;
  border-radius: 8px;
  padding: 16px;
  min-width: 140px;
  text-align: center;
  box-shadow: 0 2px 8px rgba(0,0,0,0.1);
  transition: all 0.3s;
  
  @media (max-width: 767px) {
    padding: 12px;
    min-width: 120px;
    flex: 1 1 calc(50% - 6px);
  }

  &:hover {
    transform: translateY(-2px);
    box-shadow: 0 4px 12px rgba(0,0,0,0.15);
  }

  .node-name {
    font-size: 13px;
    color: #303133;
    margin: 8px 0 4px;
    
    @media (max-width: 767px) {
      font-size: 12px;
    }
  }

  .node-value {
    font-size: 14px;
    font-weight: 600;
    color: #409EFF;
    margin-bottom: 8px;
    
    @media (max-width: 767px) {
      font-size: 13px;
    }
  }

  &.impact {
    border: 2px solid #E6A23C;
  }
}

.bus-bar {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 0 24px;
  
  @media (max-width: 767px) {
    flex-direction: column;
    padding: 0;
  }

  .bus-line {
    flex: 1;
    height: 4px;
    background: linear-gradient(90deg, #67C23A, #409EFF, #E6A23C);
    border-radius: 2px;
    
    @media (max-width: 767px) {
      width: 100%;
    }
  }

  .bus-info {
    background: #fff;
    padding: 8px 16px;
    border-radius: 4px;
    font-size: 12px;
    color: #606266;
    box-shadow: 0 2px 8px rgba(0,0,0,0.1);
    display: flex;
    gap: 16px;
    
    @media (max-width: 767px) {
      width: 100%;
      justify-content: center;
    }
  }
}

.balance-info {
  margin: 0 24px 24px;
  padding: 16px;
  background: #fff;
  border-radius: 8px;
  
  @media (max-width: 767px) {
    margin: 0 16px 16px;
    padding: 12px;
    
    .el-row {
      flex-wrap: wrap;
    }
    
    .el-col {
      flex: 0 0 33.33%;
      max-width: 33.33%;
      margin-bottom: 12px;
    }
  }

  .balance-item {
    text-align: center;

    .label {
      display: block;
      font-size: 12px;
      color: #909399;
      margin-bottom: 4px;
    }

    .value {
      font-size: 18px;
      font-weight: 600;
      color: #303133;
      
      @media (max-width: 767px) {
        font-size: 14px;
      }

      &.success { color: #67C23A; }
      &.warning { color: #E6A23C; }
      &.danger { color: #F56C6C; }
    }
  }
}
</style>
