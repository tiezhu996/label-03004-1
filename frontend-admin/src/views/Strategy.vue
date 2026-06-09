<template>
  <div class="page-container">
    <div class="card mb-16">
      <div class="card-header">
        <span class="card-title">控制策略管理</span>
        <el-button type="primary" size="small" @click="showDialog()">新增策略</el-button>
      </div>
      
      <!-- 桌面端表格 -->
      <div class="table-wrapper hidden-sm-only">
        <el-table :data="strategies" v-loading="loading" size="small">
          <el-table-column prop="name" label="策略名称" min-width="100" />
          <el-table-column label="类型" width="90">
            <template #default="{ row }">
              <el-tag :type="getTypeTag(row.type)" size="small">{{ getTypeText(row.type) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="description" label="描述" show-overflow-tooltip min-width="120" />
          <el-table-column label="状态" width="70">
            <template #default="{ row }">
              <el-tag :type="row.isActive ? 'success' : 'info'" size="small">{{ row.isActive ? '激活' : '未激活' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="showDialog(row)">编辑</el-button>
              <el-button link type="success" size="small" @click="handleActivate(row)" :disabled="row.isActive">激活</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      
      <!-- 移动端卡片列表 -->
      <div class="mobile-list visible-sm-only">
        <div class="list-item" v-for="item in strategies" :key="item.id">
          <div class="item-header">
            <span class="item-name">{{ item.name }}</span>
            <el-tag :type="item.isActive ? 'success' : 'info'" size="small">{{ item.isActive ? '激活' : '未激活' }}</el-tag>
          </div>
          <div class="item-body">
            <div class="item-info full">
              <span class="label">类型</span>
              <el-tag :type="getTypeTag(item.type)" size="small">{{ getTypeText(item.type) }}</el-tag>
            </div>
            <div class="item-info full" v-if="item.description">
              <span class="label">描述</span>
              <span class="value desc">{{ item.description }}</span>
            </div>
          </div>
          <div class="item-actions">
            <el-button type="primary" size="small" @click="showDialog(item)">编辑</el-button>
            <el-button type="success" size="small" @click="handleActivate(item)" :disabled="item.isActive">激活</el-button>
          </div>
        </div>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :xs="24" :sm="24" :md="12">
        <div class="card">
          <div class="card-header">
            <span class="card-title">当前激活策略</span>
          </div>
          <div v-if="activeStrategy" class="active-strategy">
            <div class="strategy-name">{{ activeStrategy.name }}</div>
            <el-tag :type="getTypeTag(activeStrategy.type)" size="default">{{ getTypeText(activeStrategy.type) }}</el-tag>
            <div class="strategy-desc">{{ activeStrategy.description }}</div>
            <div class="strategy-params">
              <h4>参数配置</h4>
              <pre>{{ formatParams(activeStrategy.parameters) }}</pre>
            </div>
          </div>
          <el-empty v-else description="暂无激活策略" :image-size="60" />
        </div>
      </el-col>

      <el-col :xs="24" :sm="24" :md="12">
        <div class="card">
          <div class="card-header">
            <span class="card-title">策略执行测试</span>
          </div>
          <el-form :label-width="formLabelWidth" size="small">
            <el-form-item label="功率不平衡(kW)">
              <div class="slider-wrap">
                <el-slider v-model="testImbalance" :min="-500" :max="500" />
                <el-input-number v-model="testImbalance" :min="-500" :max="500" size="small" class="slider-input" />
              </div>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="handleExecute" :loading="executing">执行策略</el-button>
            </el-form-item>
          </el-form>
          <div v-if="executeResult" class="execute-result">
            <h4>执行结果</h4>
            <el-descriptions :column="1" border size="small">
              <el-descriptions-item label="策略">{{ executeResult.strategy }}</el-descriptions-item>
              <el-descriptions-item label="类型">{{ executeResult.type }}</el-descriptions-item>
              <el-descriptions-item label="控制动作">
                <el-tag :type="getActionTag(executeResult.action)" size="small">{{ getActionText(executeResult.action) }}</el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="控制输出" v-if="executeResult.output">{{ executeResult.output }}</el-descriptions-item>
              <el-descriptions-item label="误差" v-if="executeResult.error">{{ executeResult.error }}</el-descriptions-item>
            </el-descriptions>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑策略' : '新增策略'" :width="dialogWidth">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="类型" prop="type">
          <el-select v-model="form.type" style="width: 100%" @change="handleTypeChange">
            <el-option label="PID控制" value="PID" />
            <el-option label="模型预测控制" value="MPC" />
            <el-option label="规则控制" value="RULE_BASED" />
            <el-option label="经济优化" value="ECONOMIC" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-divider>参数配置</el-divider>
        <template v-if="form.type === 'PID'">
          <el-form-item label="Kp (比例)">
            <el-input-number v-model="form.parameters.kp" :min="0" :max="10" :step="0.1" :precision="2" style="width: 100%" />
          </el-form-item>
          <el-form-item label="Ki (积分)">
            <el-input-number v-model="form.parameters.ki" :min="0" :max="10" :step="0.01" :precision="2" style="width: 100%" />
          </el-form-item>
          <el-form-item label="Kd (微分)">
            <el-input-number v-model="form.parameters.kd" :min="0" :max="10" :step="0.01" :precision="2" style="width: 100%" />
          </el-form-item>
        </template>
        <template v-else-if="form.type === 'MPC'">
          <el-form-item label="预测时域(h)">
            <el-input-number v-model="form.parameters.horizon" :min="1" :max="48" style="width: 100%" />
          </el-form-item>
          <el-form-item label="成本权重">
            <el-slider v-model="form.parameters.costWeight" :min="0" :max="1" :step="0.1" />
          </el-form-item>
        </template>
        <template v-else-if="form.type === 'RULE_BASED'">
          <el-form-item label="SOC下限">
            <el-slider v-model="form.parameters.soc_low" :min="0" :max="0.5" :step="0.05" :format-tooltip="v => (v*100)+'%'" />
          </el-form-item>
          <el-form-item label="SOC上限">
            <el-slider v-model="form.parameters.soc_high" :min="0.5" :max="1" :step="0.05" :format-tooltip="v => (v*100)+'%'" />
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
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getStrategies, createStrategy, updateStrategy, activateStrategy, executeStrategy } from '@/api'

const strategies = ref([])
const activeStrategy = ref(null)
const loading = ref(false)
const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref()
const testImbalance = ref(0)
const executing = ref(false)
const executeResult = ref(null)
const windowWidth = ref(window.innerWidth)

const isMobile = computed(() => windowWidth.value < 768)
const dialogWidth = computed(() => isMobile.value ? '100%' : '600px')
const formLabelWidth = computed(() => windowWidth.value < 480 ? '90px' : '120px')

const form = reactive({
  id: null, name: '', type: 'PID', description: '',
  parameters: { kp: 0.5, ki: 0.1, kd: 0.05 }
})

const rules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  type: [{ required: true, message: '请选择类型', trigger: 'change' }]
}

const getTypeText = (type) => ({ PID: 'PID控制', MPC: '模型预测', RULE_BASED: '规则控制', ECONOMIC: '经济优化' }[type] || type)
const getTypeTag = (type) => ({ PID: 'primary', MPC: 'success', RULE_BASED: 'warning', ECONOMIC: 'danger' }[type] || '')
const getActionText = (action) => ({ CHARGE_BATTERY: '储能充电', DISCHARGE_BATTERY: '储能放电', REDUCE_LOAD: '削减负载', INCREASE_LOAD: '增加负载', MAINTAIN: '维持现状', NONE: '无动作' }[action] || action)
const getActionTag = (action) => ({ CHARGE_BATTERY: 'primary', DISCHARGE_BATTERY: 'warning', REDUCE_LOAD: 'danger', INCREASE_LOAD: 'success', MAINTAIN: 'info' }[action] || '')

const formatParams = (params) => {
  try {
    return JSON.stringify(JSON.parse(params), null, 2)
  } catch {
    return params
  }
}

const fetchData = async () => {
  loading.value = true
  try {
    strategies.value = await getStrategies()
    activeStrategy.value = strategies.value.find(s => s.isActive)
  } finally {
    loading.value = false
  }
}

const showDialog = (row) => {
  if (row) {
    Object.assign(form, row)
    try {
      form.parameters = JSON.parse(row.parameters)
    } catch {
      form.parameters = {}
    }
  } else {
    Object.assign(form, { id: null, name: '', type: 'PID', description: '', parameters: { kp: 0.5, ki: 0.1, kd: 0.05 } })
  }
  dialogVisible.value = true
}

const handleTypeChange = (type) => {
  const defaults = {
    PID: { kp: 0.5, ki: 0.1, kd: 0.05 },
    MPC: { horizon: 24, costWeight: 0.5 },
    RULE_BASED: { soc_low: 0.2, soc_high: 0.8 },
    ECONOMIC: { buy_price: 0.8, sell_price: 0.4 }
  }
  form.parameters = defaults[type] || {}
}

const handleSubmit = async () => {
  await formRef.value.validate()
  submitting.value = true
  try {
    if (form.id) {
      await updateStrategy(form.id, form)
      ElMessage.success('更新成功')
    } else {
      await createStrategy(form)
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    fetchData()
  } finally {
    submitting.value = false
  }
}

const handleActivate = async (row) => {
  await activateStrategy(row.id)
  ElMessage.success('策略已激活')
  fetchData()
}

const handleExecute = async () => {
  executing.value = true
  try {
    executeResult.value = await executeStrategy(testImbalance.value)
  } finally {
    executing.value = false
  }
}

onMounted(() => {
  fetchData()
  window.addEventListener('resize', () => { windowWidth.value = window.innerWidth })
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
      margin-bottom: 12px;
      
      .item-info {
        display: flex;
        align-items: center;
        gap: 8px;
        margin-bottom: 6px;
        
        &.full { width: 100%; }
        
        .label { font-size: 12px; color: #909399; min-width: 32px; }
        .value { 
          font-size: 13px; color: #606266;
          &.desc {
            overflow: hidden;
            text-overflow: ellipsis;
            white-space: nowrap;
          }
        }
      }
    }
    
    .item-actions {
      display: flex;
      gap: 8px;
    }
  }
}

// Slider 包装
.slider-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  
  .el-slider {
    flex: 1;
  }
  
  .slider-input {
    width: 100px;
    flex-shrink: 0;
  }
  
  @media (max-width: 480px) {
    flex-direction: column;
    align-items: stretch;
    
    .slider-input {
      width: 100%;
    }
  }
}

// 激活策略
.active-strategy {
  text-align: center;
  padding: 16px;

  .strategy-name {
    font-size: 18px;
    font-weight: 600;
    margin-bottom: 10px;
  }

  .strategy-desc {
    color: #606266;
    margin: 12px 0;
    font-size: 13px;
  }

  .strategy-params {
    text-align: left;
    background: #f5f7fa;
    padding: 12px;
    border-radius: 8px;
    margin-top: 12px;

    h4 { margin-bottom: 8px; font-size: 13px; }
    pre { margin: 0; font-size: 11px; overflow-x: auto; }
  }
  
  @media (max-width: 480px) {
    padding: 12px;
    .strategy-name { font-size: 16px; }
  }
}

.execute-result {
  margin-top: 16px;
  h4 { margin-bottom: 10px; font-size: 14px; }
}

.el-row .el-col {
  margin-bottom: 16px;
}
</style>
