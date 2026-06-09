<template>
  <div class="topology-svg-container">
    <svg :viewBox="`0 0 ${width} ${height}`" :style="{minWidth: width + 'px'}" class="topology-svg">
      <defs>
        <!-- 电流流动动画 -->
        <linearGradient id="flowGradient" x1="0%" y1="0%" x2="100%" y2="0%">
          <stop offset="0%" style="stop-color:#67C23A;stop-opacity:1">
            <animate attributeName="offset" values="-1;1" dur="2s" repeatCount="indefinite" />
          </stop>
          <stop offset="50%" style="stop-color:#409EFF;stop-opacity:1">
            <animate attributeName="offset" values="-0.5;1.5" dur="2s" repeatCount="indefinite" />
          </stop>
          <stop offset="100%" style="stop-color:#67C23A;stop-opacity:1">
            <animate attributeName="offset" values="0;2" dur="2s" repeatCount="indefinite" />
          </stop>
        </linearGradient>
        
        <!-- 断开状态虚线 -->
        <pattern id="dashedPattern" patternUnits="userSpaceOnUse" width="10" height="1">
          <line x1="0" y1="0" x2="5" y2="0" stroke="#909399" stroke-width="2"/>
        </pattern>
        
        <!-- 发光效果 -->
        <filter id="glow">
          <feGaussianBlur stdDeviation="2" result="coloredBlur"/>
          <feMerge>
            <feMergeNode in="coloredBlur"/>
            <feMergeNode in="SourceGraphic"/>
          </feMerge>
        </filter>
        
        <!-- 箭头标记 -->
        <marker id="arrowGreen" markerWidth="10" markerHeight="10" refX="9" refY="3" orient="auto">
          <path d="M0,0 L0,6 L9,3 z" fill="#67C23A" />
        </marker>
        <marker id="arrowBlue" markerWidth="10" markerHeight="10" refX="9" refY="3" orient="auto">
          <path d="M0,0 L0,6 L9,3 z" fill="#409EFF" />
        </marker>
        <marker id="arrowOrange" markerWidth="10" markerHeight="10" refX="9" refY="3" orient="auto">
          <path d="M0,0 L0,6 L9,3 z" fill="#E6A23C" />
        </marker>
        <marker id="arrowRed" markerWidth="10" markerHeight="10" refX="9" refY="3" orient="auto">
          <path d="M0,0 L0,6 L9,3 z" fill="#F56C6C" />
        </marker>
      </defs>
      
      <!-- 主母线 -->
      <g class="main-bus">
        <rect :x="busX" :y="busY" :width="busWidth" height="8" rx="4" fill="url(#flowGradient)" filter="url(#glow)"/>
        <text :x="busX + busWidth/2" :y="busY - 10" text-anchor="middle" class="bus-label">
          AC 380V / 50Hz 主母线
        </text>
      </g>
      
      <!-- 光伏系统连接 -->
      <g v-for="(pv, index) in pvSystems" :key="'pv-'+pv.id" class="pv-connection">
        <line 
          :x1="getPvX(index)" :y1="pvY + nodeHeight" 
          :x2="getPvX(index)" :y2="busY"
          :stroke="pv.status === 'RUNNING' ? '#67C23A' : '#909399'"
          :stroke-width="pv.status === 'RUNNING' ? 3 : 2"
          :stroke-dasharray="pv.status === 'RUNNING' ? 'none' : '5,5'"
          :marker-end="pv.status === 'RUNNING' && pv.power > 0 ? 'url(#arrowGreen)' : ''"
        />
        <!-- 开关符号 -->
        <g :transform="`translate(${getPvX(index) - 8}, ${pvY + nodeHeight + 20})`">
          <rect width="16" height="16" rx="2" :fill="pv.status === 'RUNNING' ? '#67C23A' : '#909399'" opacity="0.2"/>
          <line x1="4" y1="8" x2="12" y2="8" :stroke="pv.status === 'RUNNING' ? '#67C23A' : '#909399'" stroke-width="2"/>
          <line v-if="pv.status === 'RUNNING'" x1="8" y1="4" x2="8" y2="12" stroke="#67C23A" stroke-width="2"/>
        </g>
        <!-- 功率流动指示 -->
        <text v-if="pv.power > 0" :x="getPvX(index) + 15" :y="pvY + nodeHeight + 40" class="power-label positive">
          ↑ {{ pv.power?.toFixed(0) }}kW
        </text>
      </g>
      
      <!-- 风电系统连接 -->
      <g v-for="(wind, index) in windSystems" :key="'wind-'+wind.id" class="wind-connection">
        <line 
          :x1="getWindX(index)" :y1="pvY + nodeHeight" 
          :x2="getWindX(index)" :y2="busY"
          :stroke="wind.status === 'RUNNING' ? '#409EFF' : '#909399'"
          :stroke-width="wind.status === 'RUNNING' ? 3 : 2"
          :stroke-dasharray="wind.status === 'RUNNING' ? 'none' : '5,5'"
          :marker-end="wind.status === 'RUNNING' && wind.power > 0 ? 'url(#arrowBlue)' : ''"
        />
        <g :transform="`translate(${getWindX(index) - 8}, ${pvY + nodeHeight + 20})`">
          <rect width="16" height="16" rx="2" :fill="wind.status === 'RUNNING' ? '#409EFF' : '#909399'" opacity="0.2"/>
          <line x1="4" y1="8" x2="12" y2="8" :stroke="wind.status === 'RUNNING' ? '#409EFF' : '#909399'" stroke-width="2"/>
          <line v-if="wind.status === 'RUNNING'" x1="8" y1="4" x2="8" y2="12" stroke="#409EFF" stroke-width="2"/>
        </g>
        <text v-if="wind.power > 0" :x="getWindX(index) + 15" :y="pvY + nodeHeight + 40" class="power-label positive">
          ↑ {{ wind.power?.toFixed(0) }}kW
        </text>
      </g>
      
      <!-- 储能系统连接 -->
      <g v-for="(bat, index) in batterySystems" :key="'bat-'+bat.id" class="battery-connection">
        <line 
          :x1="getBatX(index)" :y1="busY + 8" 
          :x2="getBatX(index)" :y2="batteryY"
          :stroke="getBatteryColor(bat)"
          :stroke-width="bat.mode !== 'STANDBY' ? 3 : 2"
          :stroke-dasharray="bat.mode === 'STANDBY' ? '5,5' : 'none'"
          :marker-end="bat.mode === 'DISCHARGE' ? 'url(#arrowOrange)' : ''"
          :marker-start="bat.mode === 'CHARGE' ? 'url(#arrowOrange)' : ''"
        />
        <g :transform="`translate(${getBatX(index) - 8}, ${busY + 25})`">
          <rect width="16" height="16" rx="2" :fill="getBatteryColor(bat)" opacity="0.2"/>
          <line x1="4" y1="8" x2="12" y2="8" :stroke="getBatteryColor(bat)" stroke-width="2"/>
          <line v-if="bat.mode !== 'STANDBY'" x1="8" y1="4" x2="8" y2="12" :stroke="getBatteryColor(bat)" stroke-width="2"/>
        </g>
        <text :x="getBatX(index) + 15" :y="busY + 50" class="power-label" :class="{ positive: bat.mode === 'DISCHARGE', negative: bat.mode === 'CHARGE' }">
          {{ bat.mode === 'DISCHARGE' ? '↑' : bat.mode === 'CHARGE' ? '↓' : '—' }} {{ Math.abs(bat.power || 0).toFixed(0) }}kW
        </text>
      </g>
      
      <!-- 电网连接 -->
      <g class="grid-connection">
        <line 
          :x1="gridX" :y1="busY + 8" 
          :x2="gridX" :y2="gridY"
          :stroke="grid?.mode === 'GRID_CONNECTED' ? '#409EFF' : '#909399'"
          :stroke-width="grid?.mode === 'GRID_CONNECTED' ? 4 : 2"
          :stroke-dasharray="grid?.mode === 'GRID_CONNECTED' ? 'none' : '8,4'"
        />
        <!-- 并网开关 -->
        <g :transform="`translate(${gridX - 12}, ${busY + 25})`">
          <rect width="24" height="24" rx="4" :fill="grid?.mode === 'GRID_CONNECTED' ? '#409EFF' : '#F56C6C'" opacity="0.2"/>
          <line x1="6" y1="12" x2="18" y2="12" :stroke="grid?.mode === 'GRID_CONNECTED' ? '#409EFF' : '#F56C6C'" stroke-width="3"/>
          <line v-if="grid?.mode === 'GRID_CONNECTED'" x1="12" y1="6" x2="12" y2="18" stroke="#409EFF" stroke-width="3"/>
          <text x="12" y="35" text-anchor="middle" class="switch-label">
            {{ grid?.mode === 'GRID_CONNECTED' ? '合闸' : '分闸' }}
          </text>
        </g>
        <text :x="gridX - 50" :y="busY + 60" class="power-label" text-anchor="end" :class="{ negative: grid?.gridPower > 0, positive: grid?.gridPower < 0 }">
          {{ grid?.gridPower > 0 ? '购电 ↓' : grid?.gridPower < 0 ? '售电 ↑' : '—' }} {{ Math.abs(grid?.gridPower || 0).toFixed(0) }}kW
        </text>
      </g>
      
      <!-- 负载连接 -->
      <g v-for="(load, index) in loads" :key="'load-'+load.id" class="load-connection">
        <line 
          :x1="getLoadX(index)" :y1="busY + 8" 
          :x2="getLoadX(index)" :y2="loadY"
          :stroke="load.status === 'ON' ? '#F56C6C' : '#909399'"
          :stroke-width="load.status === 'ON' ? 3 : 2"
          :stroke-dasharray="load.status === 'ON' ? 'none' : '5,5'"
          :marker-end="load.status === 'ON' ? 'url(#arrowRed)' : ''"
        />
        <g :transform="`translate(${getLoadX(index) - 8}, ${busY + 25})`">
          <rect width="16" height="16" rx="2" :fill="load.status === 'ON' ? '#F56C6C' : '#909399'" opacity="0.2"/>
          <line x1="4" y1="8" x2="12" y2="8" :stroke="load.status === 'ON' ? '#F56C6C' : '#909399'" stroke-width="2"/>
          <line v-if="load.status === 'ON'" x1="8" y1="4" x2="8" y2="12" stroke="#F56C6C" stroke-width="2"/>
        </g>
        <text v-if="load.status === 'ON'" :x="getLoadX(index) + 15" :y="busY + 50" class="power-label negative">
          ↓ {{ load.power?.toFixed(0) }}kW
        </text>
      </g>
      
      <!-- 光伏节点 -->
      <g v-for="(pv, index) in pvSystems" :key="'pv-node-'+pv.id" 
         :transform="`translate(${getPvX(index) - nodeWidth/2}, ${pvY})`"
         class="node-group">
        <rect :width="nodeWidth" :height="nodeHeight" rx="8" 
              :fill="pv.status === 'RUNNING' ? '#f0f9eb' : '#f4f4f5'" 
              :stroke="pv.status === 'RUNNING' ? '#67C23A' : '#909399'" stroke-width="2"/>
        <text :x="nodeWidth/2" y="20" text-anchor="middle" class="node-icon">☀️</text>
        <text :x="nodeWidth/2" y="40" text-anchor="middle" class="node-title">{{ pv.name }}</text>
        <text :x="nodeWidth/2" y="58" text-anchor="middle" class="node-value">{{ pv.power?.toFixed(1) }} kW</text>
        <rect :x="nodeWidth/2 - 25" y="65" width="50" height="18" rx="9" 
              :fill="pv.status === 'RUNNING' ? '#67C23A' : '#909399'"/>
        <text :x="nodeWidth/2" y="78" text-anchor="middle" class="node-status">{{ pv.status === 'RUNNING' ? '运行' : '停止' }}</text>
      </g>
      
      <!-- 风电节点 -->
      <g v-for="(wind, index) in windSystems" :key="'wind-node-'+wind.id" 
         :transform="`translate(${getWindX(index) - nodeWidth/2}, ${pvY})`"
         class="node-group">
        <rect :width="nodeWidth" :height="nodeHeight" rx="8" 
              :fill="wind.status === 'RUNNING' ? '#ecf5ff' : '#f4f4f5'" 
              :stroke="wind.status === 'RUNNING' ? '#409EFF' : '#909399'" stroke-width="2"/>
        <text :x="nodeWidth/2" y="20" text-anchor="middle" class="node-icon">🌬️</text>
        <text :x="nodeWidth/2" y="40" text-anchor="middle" class="node-title">{{ wind.name }}</text>
        <text :x="nodeWidth/2" y="58" text-anchor="middle" class="node-value">{{ wind.power?.toFixed(1) }} kW</text>
        <rect :x="nodeWidth/2 - 25" y="65" width="50" height="18" rx="9" 
              :fill="wind.status === 'RUNNING' ? '#409EFF' : '#909399'"/>
        <text :x="nodeWidth/2" y="78" text-anchor="middle" class="node-status">{{ wind.status === 'RUNNING' ? '运行' : '停止' }}</text>
      </g>
      
      <!-- 储能节点 -->
      <g v-for="(bat, index) in batterySystems" :key="'bat-node-'+bat.id" 
         :transform="`translate(${getBatX(index) - nodeWidth/2}, ${batteryY})`"
         class="node-group">
        <rect :width="nodeWidth" :height="batNodeHeight" rx="8" 
              :fill="bat.mode === 'STANDBY' ? '#fdf6ec' : bat.mode === 'CHARGE' ? '#ecf5ff' : '#fef0f0'" 
              :stroke="getBatteryColor(bat)" stroke-width="2"/>
        <text :x="nodeWidth/2" y="18" text-anchor="middle" class="node-icon">🔋</text>
        <text :x="nodeWidth/2" y="36" text-anchor="middle" class="node-title">{{ bat.name }}</text>
        <!-- SOC进度条 -->
        <rect :x="10" y="44" :width="nodeWidth - 20" height="12" rx="6" fill="#e0e0e0"/>
        <rect :x="10" y="44" :width="(nodeWidth - 20) * (bat.soc || 0) / 100" height="12" rx="6" :fill="getSocColor(bat.soc)"/>
        <text :x="nodeWidth/2" y="53" text-anchor="middle" class="soc-text">{{ bat.soc?.toFixed(0) }}%</text>
        <text :x="nodeWidth/2" y="70" text-anchor="middle" class="node-value">{{ bat.power?.toFixed(1) }} kW</text>
        <rect :x="nodeWidth/2 - 25" y="78" width="50" height="18" rx="9" :fill="getBatteryColor(bat)"/>
        <text :x="nodeWidth/2" y="91" text-anchor="middle" class="node-status">{{ getModeText(bat.mode) }}</text>
      </g>
      
      <!-- 电网节点 -->
      <g :transform="`translate(${gridX - nodeWidth/2}, ${gridY})`" class="node-group">
        <rect :width="nodeWidth" :height="nodeHeight" rx="8" 
              :fill="grid?.mode === 'GRID_CONNECTED' ? '#ecf5ff' : '#fef0f0'" 
              :stroke="grid?.mode === 'GRID_CONNECTED' ? '#409EFF' : '#F56C6C'" stroke-width="2"/>
        <text :x="nodeWidth/2" y="20" text-anchor="middle" class="node-icon">⚡</text>
        <text :x="nodeWidth/2" y="40" text-anchor="middle" class="node-title">公共电网</text>
        <text :x="nodeWidth/2" y="58" text-anchor="middle" class="node-value">{{ grid?.gridPower?.toFixed(1) }} kW</text>
        <rect :x="nodeWidth/2 - 25" y="65" width="50" height="18" rx="9" 
              :fill="grid?.mode === 'GRID_CONNECTED' ? '#409EFF' : '#F56C6C'"/>
        <text :x="nodeWidth/2" y="78" text-anchor="middle" class="node-status">{{ grid?.mode === 'GRID_CONNECTED' ? '并网' : '离网' }}</text>
      </g>
      
      <!-- 负载节点 -->
      <g v-for="(load, index) in loads.slice(0, 6)" :key="'load-node-'+load.id" 
         :transform="`translate(${getLoadX(index) - nodeWidth/2}, ${loadY})`"
         class="node-group">
        <rect :width="nodeWidth" :height="nodeHeight - 10" rx="8" 
              :fill="load.status === 'ON' ? '#fef0f0' : '#f4f4f5'" 
              :stroke="load.status === 'ON' ? '#F56C6C' : '#909399'" stroke-width="2"
              :class="{ 'impact-border': load.isImpact }"/>
        <text :x="nodeWidth/2" y="18" text-anchor="middle" class="node-icon">{{ getLoadEmoji(load.type) }}</text>
        <text :x="nodeWidth/2" y="35" text-anchor="middle" class="node-title small">{{ load.name }}</text>
        <text :x="nodeWidth/2" y="50" text-anchor="middle" class="node-value">{{ load.power?.toFixed(1) }} kW</text>
        <rect :x="nodeWidth/2 - 20" y="55" width="40" height="16" rx="8" 
              :fill="load.status === 'ON' ? '#F56C6C' : '#909399'"/>
        <text :x="nodeWidth/2" y="67" text-anchor="middle" class="node-status small">{{ load.status }}</text>
      </g>
    </svg>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  pvSystems: { type: Array, default: () => [] },
  windSystems: { type: Array, default: () => [] },
  batterySystems: { type: Array, default: () => [] },
  loads: { type: Array, default: () => [] },
  grid: { type: Object, default: () => ({}) }
})

const nodeWidth = 100
const nodeHeight = 90
const batNodeHeight = 105
const pvY = 20
const busY = 150
const batteryY = 235
const gridY = 420
const loadY = 235

// 动态计算宽度
const pvCount = computed(() => props.pvSystems?.length || 0)
const windCount = computed(() => props.windSystems?.length || 0)
const batCount = computed(() => props.batterySystems?.length || 0)
const loadCount = computed(() => Math.min(props.loads?.length || 0, 6))

// 计算所需宽度，确保右侧内容完整显示
const width = computed(() => {
  const genWidth = (pvCount.value + windCount.value) * 140 + 200
  const loadWidth = loadCount.value * 120 + 600
  const batWidth = batCount.value * 140 + 200
  return Math.max(1400, genWidth, loadWidth, batWidth + 800)
})
const height = 520
const busX = 50
const busWidth = computed(() => width.value - 100)

const getPvX = (index) => 100 + index * 140
const getWindX = (index) => 100 + pvCount.value * 140 + index * 140
// 储能节点与光伏节点对齐
const getBatX = (index) => 100 + index * 140
const getLoadX = (index) => {
  // 负载从储能之后开始分布
  const startX = Math.max(450, batCount.value * 140 + 180)
  return startX + index * 120
}
const gridX = computed(() => width.value - 80)

const getBatteryColor = (bat) => {
  if (bat.mode === 'CHARGE') return '#409EFF'
  if (bat.mode === 'DISCHARGE') return '#E6A23C'
  return '#909399'
}

const getSocColor = (soc) => {
  if (soc > 60) return '#67C23A'
  if (soc > 30) return '#E6A23C'
  return '#F56C6C'
}

const getModeText = (mode) => {
  const map = { CHARGE: '充电', DISCHARGE: '放电', STANDBY: '待机' }
  return map[mode] || mode
}

const getLoadEmoji = (type) => {
  const map = { OFFICE: '🏢', PRODUCTION: '🏭', LIGHTING: '💡', CHARGING: '🚗' }
  return map[type] || '📦'
}
</script>

<style lang="scss" scoped>
.topology-svg-container {
  width: 100%;
  overflow-x: auto;
  background: linear-gradient(135deg, #f5f7fa 0%, #e4e7ed 100%);
  border-radius: 8px;
  padding: 16px;
}

.topology-svg {
  min-width: 800px;
  height: auto;
  display: block;
  margin: 0 auto;
}

.bus-label {
  font-size: 12px;
  fill: #606266;
  font-weight: 600;
}

.power-label {
  font-size: 11px;
  fill: #606266;
  font-weight: 500;
  
  &.positive { fill: #67C23A; }
  &.negative { fill: #F56C6C; }
}

.switch-label {
  font-size: 10px;
  fill: #606266;
}

.node-group {
  cursor: default;
}

.node-icon {
  font-size: 20px;
}

.node-title {
  font-size: 11px;
  fill: #303133;
  font-weight: 600;
  
  &.small { font-size: 10px; }
}

.node-value {
  font-size: 12px;
  fill: #409EFF;
  font-weight: 600;
}

.node-status {
  font-size: 10px;
  fill: #fff;
  font-weight: 500;
  
  &.small { font-size: 9px; }
}

.soc-text {
  font-size: 9px;
  fill: #fff;
  font-weight: 600;
}

.impact-border {
  animation: pulse 1s ease-in-out infinite;
}

@keyframes pulse {
  0%, 100% { stroke-width: 2; }
  50% { stroke-width: 4; stroke: #E6A23C; }
}
</style>
