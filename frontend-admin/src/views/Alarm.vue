<template>
  <div class="page-container">
    <el-row :gutter="16" class="mb-16">
      <el-col :xs="12" :sm="6">
        <div class="card stat-card danger">
          <div class="stat-value">{{ stats.critical || 0 }}</div>
          <div class="stat-label">严重告警</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="card stat-card warning">
          <div class="stat-value">{{ stats.error || 0 }}</div>
          <div class="stat-label">错误告警</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="card stat-card">
          <div class="stat-value">{{ stats.warning || 0 }}</div>
          <div class="stat-label">警告</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="card stat-card">
          <div class="stat-value">{{ stats.totalActive || 0 }}</div>
          <div class="stat-label">活动总数</div>
        </div>
      </el-col>
    </el-row>

    <div class="card">
      <div class="card-header">
        <span class="card-title">告警列表</span>
        <div class="filters">
          <el-select v-model="filters.level" placeholder="级别" clearable class="filter-select">
            <el-option label="严重" value="CRITICAL" />
            <el-option label="错误" value="ERROR" />
            <el-option label="警告" value="WARNING" />
            <el-option label="信息" value="INFO" />
          </el-select>
          <el-select v-model="filters.status" placeholder="状态" clearable class="filter-select">
            <el-option label="活动" value="ACTIVE" />
            <el-option label="已确认" value="ACKNOWLEDGED" />
            <el-option label="已解除" value="RESOLVED" />
          </el-select>
          <el-button type="primary" @click="fetchData">查询</el-button>
        </div>
      </div>
      
      <!-- 桌面端表格 -->
      <div class="table-wrapper hidden-sm-only">
        <el-table :data="alarms" v-loading="loading">
          <el-table-column label="级别" width="80">
            <template #default="{ row }">
              <el-tag :type="getLevelType(row.level)" effect="dark" size="small">{{ getLevelText(row.level) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="source" label="来源" width="100" />
          <el-table-column prop="message" label="告警信息" show-overflow-tooltip min-width="150" />
          <el-table-column label="状态" width="80">
            <template #default="{ row }">
              <el-tag :type="getStatusType(row.status)" size="small">{{ getStatusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="时间" width="160" />
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="handleAck(row)" :disabled="row.status !== 'ACTIVE'">确认</el-button>
              <el-button link type="success" size="small" @click="handleResolve(row)" :disabled="row.status === 'RESOLVED'">解除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      
      <!-- 移动端卡片列表 -->
      <div class="mobile-list visible-sm-only">
        <div class="list-item" v-for="item in alarms" :key="item.id">
          <div class="item-header">
            <el-tag :type="getLevelType(item.level)" effect="dark" size="small">{{ getLevelText(item.level) }}</el-tag>
            <el-tag :type="getStatusType(item.status)" size="small">{{ getStatusText(item.status) }}</el-tag>
          </div>
          <div class="item-message">{{ item.message }}</div>
          <div class="item-meta">
            <span>来源: {{ item.source }}</span>
            <span>{{ item.createTime }}</span>
          </div>
          <div class="item-actions">
            <el-button type="primary" size="small" @click="handleAck(item)" :disabled="item.status !== 'ACTIVE'">确认</el-button>
            <el-button type="success" size="small" @click="handleResolve(item)" :disabled="item.status === 'RESOLVED'">解除</el-button>
          </div>
        </div>
      </div>
      
      <div class="pagination">
        <el-pagination
          v-model:current-page="pagination.page"
          v-model:page-size="pagination.size"
          :total="pagination.total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @change="fetchData"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getAlarms, getAlarmStatistics, acknowledgeAlarm, resolveAlarm } from '@/api'

const alarms = ref([])
const stats = ref({})
const loading = ref(false)
const filters = reactive({ level: '', status: '' })
const pagination = reactive({ page: 1, size: 10, total: 0 })

const getLevelType = (level) => ({ CRITICAL: 'danger', ERROR: 'warning', WARNING: 'warning', INFO: 'info' }[level] || 'info')
const getLevelText = (level) => ({ CRITICAL: '严重', ERROR: '错误', WARNING: '警告', INFO: '信息' }[level] || level)
const getStatusType = (status) => ({ ACTIVE: 'danger', ACKNOWLEDGED: 'warning', RESOLVED: 'success' }[status] || 'info')
const getStatusText = (status) => ({ ACTIVE: '活动', ACKNOWLEDGED: '已确认', RESOLVED: '已解除' }[status] || status)

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getAlarms({ page: pagination.page, size: pagination.size, ...filters })
    alarms.value = res.records
    pagination.total = res.total
    stats.value = await getAlarmStatistics()
  } finally {
    loading.value = false
  }
}

const handleAck = async (row) => {
  await acknowledgeAlarm(row.id)
  ElMessage.success('告警已确认')
  fetchData()
}

const handleResolve = async (row) => {
  await resolveAlarm(row.id)
  ElMessage.success('告警已解除')
  fetchData()
}

onMounted(fetchData)
</script>

<style lang="scss" scoped>
.filters {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  
  .filter-select {
    width: 100px;
    @media (max-width: 480px) { width: 80px; }
  }
}

.table-wrapper {
  overflow-x: auto;
}

.hidden-sm-only {
  @media (max-width: 768px) { display: none !important; }
}
.visible-sm-only {
  display: none !important;
  @media (max-width: 768px) { display: block !important; }
}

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
      margin-bottom: 8px;
    }
    
    .item-message {
      font-size: 14px;
      color: #303133;
      margin-bottom: 8px;
      line-height: 1.4;
    }
    
    .item-meta {
      display: flex;
      justify-content: space-between;
      font-size: 12px;
      color: #909399;
      margin-bottom: 10px;
    }
    
    .item-actions {
      display: flex;
      gap: 8px;
    }
  }
}

.pagination {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
  
  @media (max-width: 480px) {
    justify-content: center;
  }
}
</style>
