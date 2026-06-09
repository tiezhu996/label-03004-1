<template>
  <div class="page-container">
    <div class="card mb-16">
      <div class="card-header">
        <span class="card-title">负载管理</span>
        <el-button type="primary" @click="showDialog()">
          <span class="hidden-xs">新增负载</span>
          <span class="visible-xs-inline">新增</span>
        </el-button>
      </div>
      
      <!-- 桌面端表格 -->
      <div class="table-wrapper hidden-sm-only">
        <el-table :data="loads" v-loading="loading">
          <el-table-column prop="name" label="名称" min-width="100" />
          <el-table-column label="类型" width="90">
            <template #default="{ row }">
              <el-tag :type="getTypeTag(row.type)" size="small">{{ getTypeText(row.type) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="ratedPower" label="额定功率(kW)" width="110" />
          <el-table-column prop="priority" label="优先级" width="70" />
          <el-table-column label="可切除" width="70">
            <template #default="{ row }">{{ row.isSheddable ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column label="冲击性" width="90">
            <template #default="{ row }">
              <el-tag v-if="row.isImpact" type="warning" size="small">冲击</el-tag>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="70">
            <template #default="{ row }">
              <el-switch v-model="row.status" active-value="ON" inactive-value="OFF" @change="handleSwitch(row)" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="showDialog(row)">编辑</el-button>
              <el-button link type="warning" size="small" v-if="row.isImpact" @click="handleTriggerImpact(row)">冲击</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      
      <!-- 移动端卡片列表 -->
      <div class="mobile-list visible-sm-only">
        <div class="list-item" v-for="item in loads" :key="item.id">
          <div class="item-header">
            <span class="item-name">{{ item.name }}</span>
            <el-switch v-model="item.status" active-value="ON" inactive-value="OFF" @change="handleSwitch(item)" />
          </div>
          <div class="item-body">
            <div class="item-info">
              <span class="label">类型</span>
              <el-tag :type="getTypeTag(item.type)" size="small">{{ getTypeText(item.type) }}</el-tag>
            </div>
            <div class="item-info">
              <span class="label">额定功率</span>
              <span class="value">{{ item.ratedPower }} kW</span>
            </div>
            <div class="item-info">
              <span class="label">优先级</span>
              <span class="value">{{ item.priority }}</span>
            </div>
            <div class="item-info">
              <span class="label">冲击性</span>
              <el-tag v-if="item.isImpact" type="warning" size="small">是</el-tag>
              <span v-else class="value">否</span>
            </div>
          </div>
          <div class="item-actions">
            <el-button type="primary" size="small" @click="showDialog(item)">编辑</el-button>
            <el-button type="warning" size="small" v-if="item.isImpact" @click="handleTriggerImpact(item)">触发冲击</el-button>
          </div>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-header">
        <span class="card-title">实时负载数据</span>
      </div>
      <el-row :gutter="16">
        <el-col :xs="12" :sm="8" :md="6" v-for="item in realtimeData" :key="item.id">
          <div class="load-card" :class="{ impact: item.isImpact, off: item.status === 'OFF' }">
            <div class="load-header">
              <el-icon :size="20" :color="getTypeColor(item.type)">
                <component :is="getTypeIcon(item.type)" />
              </el-icon>
              <span class="name">{{ item.name }}</span>
            </div>
            <div class="load-power">
              <span class="value">{{ item.power?.toFixed(1) }}</span>
              <span class="unit">kW</span>
            </div>
            <div class="load-info">
              <span>额定: {{ item.ratedPower }} kW</span>
              <span>优先级: {{ item.priority }}</span>
            </div>
            <el-progress :percentage="(item.power / item.ratedPower * 100).toFixed(0)" :stroke-width="6" :color="getProgressColor(item)" />
          </div>
        </el-col>
      </el-row>
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑负载' : '新增负载'" :width="dialogWidth">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="类型" prop="type">
          <el-select v-model="form.type" style="width: 100%">
            <el-option label="办公负载" value="OFFICE" />
            <el-option label="生产负载" value="PRODUCTION" />
            <el-option label="照明负载" value="LIGHTING" />
            <el-option label="充电负载" value="CHARGING" />
          </el-select>
        </el-form-item>
        <el-form-item label="额定功率(kW)" prop="ratedPower">
          <el-input-number v-model="form.ratedPower" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="优先级">
          <el-slider v-model="form.priority" :min="1" :max="10" show-stops />
        </el-form-item>
        <el-form-item label="可切除">
          <el-switch v-model="form.isSheddable" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="冲击性负载">
          <el-switch v-model="form.isImpact" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <template v-if="form.isImpact">
          <el-form-item label="冲击峰值功率(kW)">
            <el-input-number v-model="form.impactPeakPower" :min="0" style="width: 100%" />
          </el-form-item>
          <el-form-item label="冲击持续时间(秒)">
            <el-input-number v-model="form.impactDuration" :min="1" style="width: 100%" />
          </el-form-item>
        </template>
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
import { ElMessage, ElMessageBox } from 'element-plus'
import { getLoads, getLoadRealtimeData, createLoad, updateLoad, switchLoad, triggerImpact } from '@/api'

const loads = ref([])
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
  id: null, name: '', type: 'OFFICE', ratedPower: 100, priority: 5, isSheddable: 1, isImpact: 0, impactPeakPower: null, impactDuration: null
})

const rules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择类型', trigger: 'change' }],
  ratedPower: [{ required: true, message: '请输入额定功率', trigger: 'blur' }]
}

const getTypeText = (type) => ({ OFFICE: '办公', PRODUCTION: '生产', LIGHTING: '照明', CHARGING: '充电' }[type] || type)
const getTypeTag = (type) => ({ OFFICE: '', PRODUCTION: 'danger', LIGHTING: 'warning', CHARGING: 'success' }[type] || '')
const getTypeIcon = (type) => ({ OFFICE: 'OfficeBuilding', PRODUCTION: 'SetUp', LIGHTING: 'Sunny', CHARGING: 'Van' }[type] || 'Box')
const getTypeColor = (type) => ({ OFFICE: '#409EFF', PRODUCTION: '#F56C6C', LIGHTING: '#E6A23C', CHARGING: '#67C23A' }[type] || '#909399')

const getProgressColor = (item) => {
  if (item.status === 'OFF') return '#909399'
  const ratio = item.power / item.ratedPower
  if (ratio > 1.5) return '#F56C6C'
  if (ratio > 1) return '#E6A23C'
  return '#67C23A'
}

const fetchData = async () => {
  loading.value = true
  try {
    loads.value = await getLoads()
    realtimeData.value = await getLoadRealtimeData()
  } finally {
    loading.value = false
  }
}

const showDialog = (row) => {
  if (row) {
    Object.assign(form, row)
  } else {
    Object.assign(form, { id: null, name: '', type: 'OFFICE', ratedPower: 100, priority: 5, isSheddable: 1, isImpact: 0, impactPeakPower: null, impactDuration: null })
  }
  dialogVisible.value = true
}

const handleSubmit = async () => {
  await formRef.value.validate()
  submitting.value = true
  try {
    if (form.id) {
      await updateLoad(form.id, form)
      ElMessage.success('更新成功')
    } else {
      await createLoad(form)
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    fetchData()
  } finally {
    submitting.value = false
  }
}

const handleSwitch = async (row) => {
  await switchLoad(row.id, row.status)
  ElMessage.success(`负载已${row.status === 'ON' ? '开启' : '关闭'}`)
}

const handleTriggerImpact = async (row) => {
  await ElMessageBox.confirm(`确定要触发 ${row.name} 的冲击负载吗？`, '提示', { type: 'warning' })
  await triggerImpact(row.id)
  ElMessage.success('冲击负载已触发')
}

const handleResize = () => { windowWidth.value = window.innerWidth }

onMounted(() => {
  fetchData()
  timer = setInterval(() => getLoadRealtimeData().then(d => realtimeData.value = d), 2000)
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
      margin-bottom: 12px;
      
      .item-info {
        .label { display: block; font-size: 11px; color: #909399; margin-bottom: 2px; }
        .value { font-size: 14px; font-weight: 600; color: #606266; }
      }
    }
    
    .item-actions {
      display: flex;
      gap: 8px;
    }
  }
}

// 负载卡片
.load-card {
  background: #fff;
  border-radius: 8px;
  padding: 16px;
  box-shadow: 0 2px 8px rgba(0,0,0,0.1);
  margin-bottom: 16px;
  transition: all 0.3s;

  &.impact { border: 2px solid #E6A23C; }
  &.off { opacity: 0.6; }

  .load-header {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-bottom: 12px;
    .name { font-size: 14px; font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  }

  .load-power {
    text-align: center;
    margin-bottom: 12px;
    .value { font-size: 28px; font-weight: 700; color: #303133; }
    .unit { font-size: 13px; color: #909399; margin-left: 4px; }
  }

  .load-info {
    display: flex;
    justify-content: space-between;
    font-size: 12px;
    color: #909399;
    margin-bottom: 12px;
  }
  
  @media (max-width: 480px) {
    padding: 12px;
    .load-power .value { font-size: 24px; }
  }
}
</style>
