<template>
  <div class="page-container">
    <div class="card mb-16">
      <div class="card-header">
        <span class="card-title">风电系统管理</span>
        <el-button type="primary" @click="showDialog()">
          <span class="hidden-xs">新增风电系统</span>
          <span class="visible-xs-inline">新增</span>
        </el-button>
      </div>
      
      <!-- 桌面端表格 -->
      <div class="table-wrapper hidden-sm-only">
        <el-table :data="systems" v-loading="loading">
          <el-table-column prop="name" label="名称" min-width="100" />
          <el-table-column prop="capacity" label="容量(kW)" width="90" />
          <el-table-column prop="cutInSpeed" label="切入(m/s)" width="90" />
          <el-table-column prop="ratedSpeed" label="额定(m/s)" width="90" />
          <el-table-column prop="cutOutSpeed" label="切出(m/s)" width="90" />
          <el-table-column label="状态" width="90">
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
              <span class="label">切入风速</span>
              <span class="value">{{ item.cutInSpeed }} m/s</span>
            </div>
            <div class="item-info">
              <span class="label">额定风速</span>
              <span class="value">{{ item.ratedSpeed }} m/s</span>
            </div>
            <div class="item-info">
              <span class="label">切出风速</span>
              <span class="value">{{ item.cutOutSpeed }} m/s</span>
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
        <el-col :xs="24" :sm="12" :md="12" v-for="item in realtimeData" :key="item.id">
          <div class="data-card">
            <div class="data-header">
              <el-icon :size="24" color="#409EFF"><WindPower /></el-icon>
              <span>{{ item.name }}</span>
              <span class="status-tag" :class="item.status.toLowerCase()">{{ item.status }}</span>
            </div>
            <el-row :gutter="8" class="data-body">
              <el-col :xs="8" :sm="8">
                <div class="data-item">
                  <span class="label">当前功率</span>
                  <span class="value primary">{{ item.power?.toFixed(1) }} kW</span>
                </div>
              </el-col>
              <el-col :xs="8" :sm="8">
                <div class="data-item">
                  <span class="label">风速</span>
                  <span class="value">{{ item.windSpeed?.toFixed(1) }} m/s</span>
                </div>
              </el-col>
              <el-col :xs="8" :sm="8">
                <div class="data-item">
                  <span class="label">风向</span>
                  <span class="value">{{ item.windDirection?.toFixed(0) }}°</span>
                </div>
              </el-col>
              <el-col :xs="8" :sm="8">
                <div class="data-item">
                  <span class="label">转速</span>
                  <span class="value">{{ item.rpm?.toFixed(1) }} rpm</span>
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
                  <span class="label">电流</span>
                  <span class="value">{{ item.current?.toFixed(1) }} A</span>
                </div>
              </el-col>
            </el-row>
            <el-progress :percentage="(item.power / item.capacity * 100)" :stroke-width="8" status="success" />
          </div>
        </el-col>
      </el-row>
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑风电系统' : '新增风电系统'" :width="dialogWidth">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="装机容量(kW)" prop="capacity">
          <el-input-number v-model="form.capacity" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="切入风速(m/s)" prop="cutInSpeed">
          <el-input-number v-model="form.cutInSpeed" :min="0" :precision="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="额定风速(m/s)" prop="ratedSpeed">
          <el-input-number v-model="form.ratedSpeed" :min="0" :precision="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="切出风速(m/s)" prop="cutOutSpeed">
          <el-input-number v-model="form.cutOutSpeed" :min="0" :precision="1" style="width: 100%" />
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
import { getWindSystems, getWindRealtimeData, createWindSystem, updateWindSystem } from '@/api'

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

const statusText = (status) => ({ RUNNING: '运行中', STOPPED: '停机', MAINTENANCE: '维护' }[status] || status)

const form = reactive({
  id: null, name: '', capacity: 500, cutInSpeed: 3, ratedSpeed: 12, cutOutSpeed: 25, status: 'RUNNING'
})

const rules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  capacity: [{ required: true, message: '请输入容量', trigger: 'blur' }]
}

const fetchData = async () => {
  loading.value = true
  try {
    systems.value = await getWindSystems()
    realtimeData.value = await getWindRealtimeData()
  } finally {
    loading.value = false
  }
}

const showDialog = (row) => {
  if (row) {
    Object.assign(form, row)
  } else {
    Object.assign(form, { id: null, name: '', capacity: 500, cutInSpeed: 3, ratedSpeed: 12, cutOutSpeed: 25, status: 'RUNNING' })
  }
  dialogVisible.value = true
}

const handleSubmit = async () => {
  await formRef.value.validate()
  submitting.value = true
  try {
    if (form.id) {
      await updateWindSystem(form.id, form)
      ElMessage.success('更新成功')
    } else {
      await createWindSystem(form)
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
  timer = setInterval(() => getWindRealtimeData().then(d => realtimeData.value = d), 3000)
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

// 数据卡片
.data-card {
  background: #fff;
  border-radius: 8px;
  padding: 16px;
  box-shadow: 0 2px 8px rgba(0,0,0,0.1);
  margin-bottom: 16px;

  .data-header {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-bottom: 16px;
    font-weight: 600;
    flex-wrap: wrap;
  }

  .data-body { margin-bottom: 16px; }

  .data-item {
    text-align: center;
    padding: 8px 0;
    .label { display: block; font-size: 11px; color: #909399; }
    .value { 
      font-size: 14px; 
      font-weight: 600; 
      color: #303133;
      &.primary { color: #409EFF; }
    }
  }
  
  @media (max-width: 480px) {
    padding: 12px;
    .data-item .value { font-size: 13px; }
  }
}
</style>
