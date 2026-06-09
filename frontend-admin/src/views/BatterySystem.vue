<template>
  <div class="page-container">
    <div class="card mb-16">
      <div class="card-header">
        <span class="card-title">储能系统管理</span>
        <el-button type="primary" @click="showDialog()">
          <span class="hidden-xs">新增储能系统</span>
          <span class="visible-xs-inline">新增</span>
        </el-button>
      </div>
      
      <!-- 桌面端表格 -->
      <div class="table-wrapper hidden-sm-only">
        <el-table :data="systems" v-loading="loading">
          <el-table-column prop="name" label="名称" min-width="100" />
          <el-table-column prop="capacity" label="容量(kWh)" width="100" />
          <el-table-column prop="maxChargeRate" label="充电(kW)" width="90" />
          <el-table-column prop="maxDischargeRate" label="放电(kW)" width="90" />
          <el-table-column label="SOC范围" width="100">
            <template #default="{ row }">{{ (row.socMin * 100).toFixed(0) }}%-{{ (row.socMax * 100).toFixed(0) }}%</template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <span class="status-tag" :class="row.status.toLowerCase()">{{ getStatusText(row.status) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="80" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="showDialog(row)">编辑</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      
      <!-- 移动端卡片列表 -->
      <div class="mobile-list visible-sm-only">
        <div class="list-item" v-for="item in systems" :key="item.id" @click="showDialog(item)">
          <div class="item-header">
            <span class="item-name">{{ item.name }}</span>
            <span class="status-tag" :class="item.status.toLowerCase()">{{ getStatusText(item.status) }}</span>
          </div>
          <div class="item-body">
            <div class="item-info">
              <span class="label">容量</span>
              <span class="value">{{ item.capacity }} kWh</span>
            </div>
            <div class="item-info">
              <span class="label">最大充电</span>
              <span class="value">{{ item.maxChargeRate }} kW</span>
            </div>
            <div class="item-info">
              <span class="label">最大放电</span>
              <span class="value">{{ item.maxDischargeRate }} kW</span>
            </div>
            <div class="item-info">
              <span class="label">SOC范围</span>
              <span class="value">{{ (item.socMin * 100).toFixed(0) }}%-{{ (item.socMax * 100).toFixed(0) }}%</span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-header">
        <span class="card-title">实时数据与控制</span>
      </div>
      <el-row :gutter="16">
        <el-col :xs="24" :sm="12" :md="12" v-for="item in realtimeData" :key="item.id">
          <div class="battery-card">
            <div class="battery-header">
              <el-icon :size="28" color="#E6A23C"><Coin /></el-icon>
              <span class="name">{{ item.name }}</span>
              <span class="status-tag" :class="item.mode?.toLowerCase()">{{ getModeText(item.mode) }}</span>
            </div>
            
            <div class="battery-soc">
              <div class="soc-bar">
                <div class="soc-fill" :style="{ width: item.soc + '%', background: getSocColor(item.soc) }"></div>
              </div>
              <div class="soc-value">SOC: {{ item.soc?.toFixed(1) }}%</div>
            </div>

            <el-row :gutter="8" class="battery-data">
              <el-col :xs="8" :sm="8">
                <div class="data-item">
                  <span class="label">功率</span>
                  <span class="value" :class="{ charge: item.power > 0, discharge: item.power < 0 }">
                    {{ item.power?.toFixed(1) }} kW
                  </span>
                </div>
              </el-col>
              <el-col :xs="8" :sm="8">
                <div class="data-item">
                  <span class="label">电压</span>
                  <span class="value">{{ item.voltage?.toFixed(1) }} V</span>
                </div>
              </el-col>
              <el-col :xs="8" :sm="8">
                <div class="data-item">
                  <span class="label">温度</span>
                  <span class="value">{{ item.temperature?.toFixed(1) }} ℃</span>
                </div>
              </el-col>
            </el-row>

            <div class="battery-control">
              <el-button-group>
                <el-button type="primary" @click="handleCharge(item)" :disabled="item.mode === 'CHARGE'">
                  <el-icon><Upload /></el-icon> 充电
                </el-button>
                <el-button type="warning" @click="handleDischarge(item)" :disabled="item.mode === 'DISCHARGE'">
                  <el-icon><Download /></el-icon> 放电
                </el-button>
                <el-button @click="handleStandby(item)" :disabled="item.mode === 'STANDBY'">
                  <el-icon><VideoPause /></el-icon> 待机
                </el-button>
              </el-button-group>
            </div>
          </div>
        </el-col>
      </el-row>
    </div>

    <!-- 充放电对话框 -->
    <el-dialog v-model="controlDialogVisible" :title="controlType === 'charge' ? '充电控制' : '放电控制'" width="400px">
      <el-form label-width="100px">
        <el-form-item label="目标系统">{{ controlTarget?.name }}</el-form-item>
        <el-form-item label="设定功率(kW)">
          <el-slider v-model="controlPower" :min="0" :max="controlType === 'charge' ? controlTarget?.maxChargeRate : controlTarget?.maxDischargeRate" show-input />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="controlDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="executeControl" :loading="controlling">确定</el-button>
      </template>
    </el-dialog>

    <!-- 编辑对话框 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑储能系统' : '新增储能系统'" :width="dialogWidth">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="140px">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="容量(kWh)" prop="capacity">
          <el-input-number v-model="form.capacity" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="最大充电功率(kW)">
          <el-input-number v-model="form.maxChargeRate" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="最大放电功率(kW)">
          <el-input-number v-model="form.maxDischargeRate" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="SOC下限">
          <el-slider v-model="form.socMin" :min="0" :max="0.5" :step="0.05" :format-tooltip="v => (v*100).toFixed(0)+'%'" />
        </el-form-item>
        <el-form-item label="SOC上限">
          <el-slider v-model="form.socMax" :min="0.5" :max="1" :step="0.05" :format-tooltip="v => (v*100).toFixed(0)+'%'" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSubmit" :loading="submitting">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getBatterySystems, getBatteryRealtimeData, createBatterySystem, updateBatterySystem, chargeBattery, dischargeBattery, standbyBattery } from '@/api'

const systems = ref([])
const realtimeData = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref()
const controlDialogVisible = ref(false)
const controlType = ref('')
const controlTarget = ref(null)
const controlPower = ref(100)
const controlling = ref(false)
const windowWidth = ref(window.innerWidth)
let timer

const isMobile = computed(() => windowWidth.value < 768)
const dialogWidth = computed(() => isMobile.value ? '100%' : '500px')

const form = reactive({
  id: null, name: '', capacity: 1000, maxChargeRate: 250, maxDischargeRate: 250,
  chargeEfficiency: 0.95, dischargeEfficiency: 0.95, socMin: 0.1, socMax: 0.9
})

const rules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  capacity: [{ required: true, message: '请输入容量', trigger: 'blur' }]
}

const getStatusText = (status) => {
  const map = { STANDBY: '待机', CHARGING: '充电中', DISCHARGING: '放电中' }
  return map[status] || status
}

const getModeText = (mode) => {
  const map = { STANDBY: '待机', CHARGE: '充电', DISCHARGE: '放电' }
  return map[mode] || mode
}

const getSocColor = (soc) => {
  if (soc < 20) return '#F56C6C'
  if (soc < 50) return '#E6A23C'
  return '#67C23A'
}

const fetchData = async () => {
  loading.value = true
  try {
    systems.value = await getBatterySystems()
    realtimeData.value = await getBatteryRealtimeData()
  } finally {
    loading.value = false
  }
}

const showDialog = (row) => {
  if (row) {
    Object.assign(form, row)
  } else {
    Object.assign(form, { id: null, name: '', capacity: 1000, maxChargeRate: 250, maxDischargeRate: 250, chargeEfficiency: 0.95, dischargeEfficiency: 0.95, socMin: 0.1, socMax: 0.9 })
  }
  dialogVisible.value = true
}

const handleSubmit = async () => {
  await formRef.value.validate()
  submitting.value = true
  try {
    if (form.id) {
      await updateBatterySystem(form.id, form)
      ElMessage.success('更新成功')
    } else {
      await createBatterySystem(form)
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    fetchData()
  } finally {
    submitting.value = false
  }
}

const handleCharge = (item) => {
  controlType.value = 'charge'
  controlTarget.value = item
  controlPower.value = Math.min(100, item.maxChargeRate)
  controlDialogVisible.value = true
}

const handleDischarge = (item) => {
  controlType.value = 'discharge'
  controlTarget.value = item
  controlPower.value = Math.min(100, item.maxDischargeRate)
  controlDialogVisible.value = true
}

const handleStandby = async (item) => {
  await standbyBattery(item.id)
  ElMessage.success('已切换至待机模式')
  fetchData()
}

const executeControl = async () => {
  controlling.value = true
  try {
    if (controlType.value === 'charge') {
      await chargeBattery(controlTarget.value.id, controlPower.value)
      ElMessage.success('开始充电')
    } else {
      await dischargeBattery(controlTarget.value.id, controlPower.value)
      ElMessage.success('开始放电')
    }
    controlDialogVisible.value = false
    fetchData()
  } finally {
    controlling.value = false
  }
}

const handleResize = () => { windowWidth.value = window.innerWidth }

onMounted(() => {
  fetchData()
  timer = setInterval(() => getBatteryRealtimeData().then(d => realtimeData.value = d), 2000)
  window.addEventListener('resize', handleResize)
})

onUnmounted(() => {
  clearInterval(timer)
  window.removeEventListener('resize', handleResize)
})
</script>

<style lang="scss" scoped>
// 表格容器
.table-wrapper {
  overflow-x: auto;
}

// 移动端隐藏/显示
.hidden-sm-only {
  @media (max-width: 768px) { display: none !important; }
}
.visible-sm-only {
  display: none !important;
  @media (max-width: 768px) { display: block !important; }
}
.hidden-xs {
  @media (max-width: 480px) { display: none !important; }
}
.visible-xs-inline {
  display: none !important;
  @media (max-width: 480px) { display: inline !important; }
}

// 移动端列表
.mobile-list {
  .list-item {
    background: #f8f9fa;
    border-radius: 8px;
    padding: 12px;
    margin-bottom: 12px;
    cursor: pointer;
    
    .item-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 10px;
      .item-name { font-weight: 600; font-size: 15px; color: #303133; }
    }
    
    .item-body {
      display: grid;
      grid-template-columns: repeat(2, 1fr);
      gap: 8px;
      
      .item-info {
        .label { display: block; font-size: 11px; color: #909399; margin-bottom: 2px; }
        .value { font-size: 14px; font-weight: 600; color: #606266; }
      }
    }
  }
}

// 储能卡片
.battery-card {
  background: #fff;
  border-radius: 8px;
  padding: 16px;
  box-shadow: 0 2px 8px rgba(0,0,0,0.1);
  margin-bottom: 16px;

  .battery-header {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-bottom: 16px;
    flex-wrap: wrap;
    .name { font-size: 15px; font-weight: 600; flex: 1; min-width: 100px; }
  }

  .battery-soc {
    margin-bottom: 16px;
    .soc-bar {
      height: 20px;
      background: #f0f0f0;
      border-radius: 10px;
      overflow: hidden;
      .soc-fill {
        height: 100%;
        border-radius: 10px;
        transition: width 0.5s;
      }
    }
    .soc-value {
      text-align: center;
      margin-top: 8px;
      font-size: 16px;
      font-weight: 700;
      color: #303133;
    }
  }

  .battery-data {
    margin-bottom: 16px;
    .data-item {
      text-align: center;
      .label { display: block; font-size: 11px; color: #909399; }
      .value {
        font-size: 14px;
        font-weight: 600;
        &.charge { color: #67C23A; }
        &.discharge { color: #F56C6C; }
      }
    }
  }

  .battery-control {
    text-align: center;
    
    .el-button-group {
      @media (max-width: 480px) {
        display: flex;
        flex-direction: column;
        gap: 8px;
        width: 100%;
        
        .el-button {
          margin-left: 0 !important;
          width: 100%;
        }
      }
    }
  }
  
  @media (max-width: 480px) {
    padding: 12px;
    .battery-soc .soc-bar { height: 16px; }
    .battery-soc .soc-value { font-size: 14px; }
  }
}
</style>
