<template>
  <div class="page-container">
    <div class="card mb-16">
      <div class="card-header">
        <span class="card-title">光伏系统管理</span>
        <el-button type="primary" size="default" @click="showDialog()">
          <el-icon class="hidden-xs"><Plus /></el-icon>
          <span>新增</span>
        </el-button>
      </div>
      
      <!-- 桌面端表格 -->
      <div class="table-wrapper hidden-sm-only">
        <el-table :data="systems" v-loading="loading" size="default">
          <el-table-column prop="name" label="名称" min-width="120" />
          <el-table-column prop="capacity" label="容量(kW)" width="100" />
          <el-table-column label="效率" width="80">
            <template #default="{ row }">{{ (row.efficiency * 100).toFixed(0) }}%</template>
          </el-table-column>
          <el-table-column prop="panelCount" label="面板数" width="80" />
          <el-table-column prop="tiltAngle" label="角度(°)" width="80" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <span class="status-tag" :class="row.status.toLowerCase()">{{ statusText(row.status) }}</span>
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
            <span class="status-tag" :class="item.status.toLowerCase()">{{ statusText(item.status) }}</span>
          </div>
          <div class="item-body">
            <div class="item-info">
              <span class="label">容量</span>
              <span class="value">{{ item.capacity }} kW</span>
            </div>
            <div class="item-info">
              <span class="label">效率</span>
              <span class="value">{{ (item.efficiency * 100).toFixed(0) }}%</span>
            </div>
            <div class="item-info">
              <span class="label">面板</span>
              <span class="value">{{ item.panelCount }}</span>
            </div>
            <div class="item-info">
              <span class="label">角度</span>
              <span class="value">{{ item.tiltAngle }}°</span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-header">
        <span class="card-title">实时数据</span>
      </div>
      <el-row :gutter="16">
        <el-col :xs="24" :sm="12" :md="8" v-for="item in realtimeData" :key="item.id">
          <div class="data-card">
            <div class="data-header">
              <el-icon :size="20" color="#67C23A"><Sunny /></el-icon>
              <span class="name">{{ item.name }}</span>
              <span class="status-tag" :class="item.status.toLowerCase()">{{ statusText(item.status) }}</span>
            </div>
            <div class="data-grid">
              <div class="data-item">
                <span class="label">当前功率</span>
                <span class="value primary">{{ item.power?.toFixed(1) }}<small>kW</small></span>
              </div>
              <div class="data-item">
                <span class="label">光照强度</span>
                <span class="value">{{ item.irradiance?.toFixed(0) }}<small>W/m²</small></span>
              </div>
              <div class="data-item">
                <span class="label">温度</span>
                <span class="value">{{ item.temperature?.toFixed(1) }}<small>℃</small></span>
              </div>
              <div class="data-item">
                <span class="label">电压</span>
                <span class="value">{{ item.voltage?.toFixed(1) }}<small>V</small></span>
              </div>
            </div>
            <div class="progress-wrap">
              <el-progress 
                :percentage="Math.min((item.power / item.capacity * 100), 100)" 
                :stroke-width="6"
                :show-text="false"
                color="#67C23A"
              />
              <span class="progress-text">{{ ((item.power / item.capacity) * 100).toFixed(0) }}%</span>
            </div>
          </div>
        </el-col>
      </el-row>
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑光伏系统' : '新增光伏系统'" :width="dialogWidth">
      <el-form ref="formRef" :model="form" :rules="rules" :label-width="isMobile ? '80px' : '100px'" size="default">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入名称" />
        </el-form-item>
        <el-form-item label="装机容量" prop="capacity">
          <el-input-number v-model="form.capacity" :min="0" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="转换效率" prop="efficiency">
          <el-input-number v-model="form.efficiency" :min="0" :max="1" :step="0.01" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="面板数量" prop="panelCount">
          <el-input-number v-model="form.panelCount" :min="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="倾斜角度" prop="tiltAngle">
          <el-input-number v-model="form.tiltAngle" :min="0" :max="90" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态" prop="status" v-if="form.id">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="运行中" value="RUNNING" />
            <el-option label="停机" value="STOPPED" />
            <el-option label="维护中" value="MAINTENANCE" />
          </el-select>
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
import { Plus } from '@element-plus/icons-vue'
import { getPvSystems, getPvRealtimeData, createPvSystem, updatePvSystem } from '@/api'

const systems = ref([])
const realtimeData = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref()
const windowWidth = ref(window.innerWidth)
let timer

const isMobile = computed(() => windowWidth.value < 768)
const dialogWidth = computed(() => isMobile.value ? '100%' : '500px')

const form = reactive({
  id: null, name: '', capacity: 100, efficiency: 0.18, panelCount: 100, tiltAngle: 30, status: 'RUNNING'
})

const rules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  capacity: [{ required: true, message: '请输入容量', trigger: 'blur' }]
}

const statusText = (status) => {
  const map = { RUNNING: '运行中', STOPPED: '停机', MAINTENANCE: '维护', STANDBY: '待机' }
  return map[status] || status
}

const fetchData = async () => {
  loading.value = true
  try {
    systems.value = await getPvSystems()
    realtimeData.value = await getPvRealtimeData()
  } finally {
    loading.value = false
  }
}

const showDialog = (row) => {
  if (row) {
    Object.assign(form, row)
  } else {
    Object.assign(form, { id: null, name: '', capacity: 100, efficiency: 0.18, panelCount: 100, tiltAngle: 30, status: 'RUNNING' })
  }
  dialogVisible.value = true
}

const handleSubmit = async () => {
  await formRef.value.validate()
  submitting.value = true
  try {
    if (form.id) {
      await updatePvSystem(form.id, form)
      ElMessage.success('更新成功')
    } else {
      await createPvSystem(form)
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    fetchData()
  } finally {
    submitting.value = false
  }
}

const handleResize = () => { windowWidth.value = window.innerWidth }

onMounted(() => {
  fetchData()
  timer = setInterval(() => getPvRealtimeData().then(d => realtimeData.value = d), 3000)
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
  @media (max-width: 768px) {
    display: none !important;
  }
}

.visible-sm-only {
  display: none !important;
  @media (max-width: 768px) {
    display: block !important;
  }
}

// 移动端列表
.mobile-list {
  .list-item {
    background: #f8f9fa;
    border-radius: 8px;
    padding: 12px;
    margin-bottom: 12px;
    cursor: pointer;
    transition: background 0.2s;
    
    &:hover, &:active {
      background: #f0f2f5;
    }
    
    .item-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 10px;
      
      .item-name {
        font-weight: 600;
        font-size: 15px;
        color: #303133;
      }
    }
    
    .item-body {
      display: grid;
      grid-template-columns: repeat(4, 1fr);
      gap: 8px;
      
      .item-info {
        text-align: center;
        
        .label {
          display: block;
          font-size: 11px;
          color: #909399;
          margin-bottom: 2px;
        }
        
        .value {
          font-size: 14px;
          font-weight: 600;
          color: #606266;
        }
      }
    }
  }
}

// 数据卡片
.data-card {
  background: #fff;
  border-radius: 10px;
  padding: 16px;
  box-shadow: 0 2px 8px rgba(0,0,0,0.08);
  margin-bottom: 16px;
  border: 1px solid #ebeef5;

  .data-header {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-bottom: 14px;
    
    .name {
      flex: 1;
      font-weight: 600;
      font-size: 14px;
      color: #303133;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
  }

  .data-grid {
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 12px;
    margin-bottom: 14px;
  }

  .data-item {
    text-align: center;
    padding: 8px;
    background: #f8f9fa;
    border-radius: 6px;

    .label {
      display: block;
      font-size: 11px;
      color: #909399;
      margin-bottom: 4px;
    }

    .value {
      font-size: 18px;
      font-weight: 700;
      color: #303133;
      
      &.primary {
        color: #67C23A;
      }
      
      small {
        font-size: 11px;
        font-weight: 400;
        color: #909399;
        margin-left: 2px;
      }
    }
  }
  
  .progress-wrap {
    display: flex;
    align-items: center;
    gap: 10px;
    
    .el-progress {
      flex: 1;
    }
    
    .progress-text {
      font-size: 12px;
      font-weight: 600;
      color: #67C23A;
      min-width: 36px;
      text-align: right;
    }
  }
}

// 响应式调整
@media (max-width: 480px) {
  .data-card {
    padding: 12px;
    
    .data-item .value {
      font-size: 16px;
    }
  }
}
</style>
