<template>
  <div class="page-container">
    <div class="card">
      <div class="card-header">
        <span class="card-title">操作日志</span>
        <div class="filters">
          <el-input v-model="filters.username" placeholder="用户名" clearable style="width: 150px" />
          <el-select v-model="filters.module" placeholder="模块" clearable style="width: 150px; margin-left: 8px">
            <el-option label="用户管理" value="用户管理" />
            <el-option label="光伏管理" value="光伏管理" />
            <el-option label="风电管理" value="风电管理" />
            <el-option label="储能管理" value="储能管理" />
            <el-option label="负载管理" value="负载管理" />
            <el-option label="电网控制" value="电网控制" />
            <el-option label="策略管理" value="策略管理" />
            <el-option label="告警管理" value="告警管理" />
          </el-select>
          <el-button type="primary" @click="fetchData" style="margin-left: 8px">查询</el-button>
        </div>
      </div>
      <el-table :data="logs" v-loading="loading">
        <el-table-column prop="username" label="操作用户" width="120" />
        <el-table-column prop="module" label="模块" width="120">
          <template #default="{ row }">
            <el-tag>{{ row.module }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="operation" label="操作" width="150" />
        <el-table-column prop="detail" label="详情" show-overflow-tooltip />
        <el-table-column prop="ip" label="IP地址" width="140" />
        <el-table-column prop="createTime" label="操作时间" width="180" />
      </el-table>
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
import { getLogs } from '@/api'

const logs = ref([])
const loading = ref(false)
const filters = reactive({ username: '', module: '' })
const pagination = reactive({ page: 1, size: 10, total: 0 })

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getLogs({ page: pagination.page, size: pagination.size, ...filters })
    logs.value = res.records
    pagination.total = res.total
  } finally {
    loading.value = false
  }
}

onMounted(fetchData)
</script>

<style lang="scss" scoped>
.filters {
  display: flex;
  align-items: center;
}

.pagination {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
