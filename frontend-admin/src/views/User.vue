<template>
  <div class="page-container">
    <div class="card">
      <div class="card-header">
        <span class="card-title">用户管理</span>
        <el-button type="primary" @click="showDialog()">新增用户</el-button>
      </div>
      
      <!-- 桌面端表格 -->
      <div class="table-wrapper hidden-sm-only">
        <el-table :data="users" v-loading="loading">
          <el-table-column prop="username" label="用户名" min-width="100" />
          <el-table-column prop="nickname" label="昵称" min-width="100" />
          <el-table-column label="角色" width="90">
            <template #default="{ row }">
              <el-tag :type="row.role === 'ADMIN' ? 'danger' : ''" size="small">{{ row.role === 'ADMIN' ? '管理员' : '操作员' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="70">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '正常' : '禁用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="创建时间" width="160" />
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="showDialog(row)">编辑</el-button>
              <el-button link type="danger" size="small" @click="handleDelete(row)" :disabled="row.username === 'admin'">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      
      <!-- 移动端卡片列表 -->
      <div class="mobile-list visible-sm-only">
        <div class="list-item" v-for="item in users" :key="item.id">
          <div class="item-header">
            <span class="item-name">{{ item.username }}</span>
            <el-tag :type="item.role === 'ADMIN' ? 'danger' : ''" size="small">{{ item.role === 'ADMIN' ? '管理员' : '操作员' }}</el-tag>
          </div>
          <div class="item-body">
            <div class="item-info">
              <span class="label">昵称</span>
              <span class="value">{{ item.nickname || '-' }}</span>
            </div>
            <div class="item-info">
              <span class="label">状态</span>
              <el-tag :type="item.status === 1 ? 'success' : 'info'" size="small">{{ item.status === 1 ? '正常' : '禁用' }}</el-tag>
            </div>
          </div>
          <div class="item-actions">
            <el-button type="primary" size="small" @click="showDialog(item)">编辑</el-button>
            <el-button type="danger" size="small" @click="handleDelete(item)" :disabled="item.username === 'admin'">删除</el-button>
          </div>
        </div>
      </div>
      
      <div class="pagination">
        <el-pagination
          v-model:current-page="pagination.page"
          v-model:page-size="pagination.size"
          :total="pagination.total"
          layout="total, prev, pager, next"
          @change="fetchData"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑用户' : '新增用户'" :width="dialogWidth">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item label="密码" :prop="form.id ? '' : 'password'">
          <el-input v-model="form.password" type="password" :placeholder="form.id ? '留空则不修改' : ''" show-password />
        </el-form-item>
        <el-form-item label="昵称">
          <el-input v-model="form.nickname" />
        </el-form-item>
        <el-form-item label="角色" prop="role">
          <el-select v-model="form.role" style="width: 100%">
            <el-option label="管理员" value="ADMIN" />
            <el-option label="操作员" value="OPERATOR" />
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
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getUsers, createUser, updateUser, deleteUser } from '@/api'

const users = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref()
const pagination = reactive({ page: 1, size: 10, total: 0 })
const windowWidth = ref(window.innerWidth)

const isMobile = computed(() => windowWidth.value < 768)
const dialogWidth = computed(() => isMobile.value ? '100%' : '450px')

const form = reactive({ id: null, username: '', password: '', nickname: '', role: 'OPERATOR' })

// 动态校验规则：编辑时密码可选
const rules = computed(() => ({
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: form.id 
    ? [] // 编辑时密码可选
    : [{ required: true, message: '请输入密码', trigger: 'blur' }],
  role: [{ required: true, message: '请选择角色', trigger: 'change' }]
}))

const fetchData = async () => {
  loading.value = true
  try {
    const res = await getUsers({ page: pagination.page, size: pagination.size })
    users.value = res.records
    pagination.total = res.total
  } finally {
    loading.value = false
  }
}

const showDialog = (row) => {
  if (row) {
    Object.assign(form, { ...row, password: '' })
  } else {
    Object.assign(form, { id: null, username: '', password: '', nickname: '', role: 'OPERATOR' })
  }
  dialogVisible.value = true
}

const handleSubmit = async () => {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  submitting.value = true
  try {
    if (form.id) {
      await updateUser(form.id, form)
      ElMessage.success('更新成功')
    } else {
      await createUser(form)
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    fetchData()
  } catch (err) {
    ElMessage.error(err.message || '操作失败')
  } finally {
    submitting.value = false
  }
}

const handleDelete = async (row) => {
  await ElMessageBox.confirm(`确定要删除用户 ${row.username} 吗？`, '提示', { type: 'warning' })
  await deleteUser(row.id)
  ElMessage.success('删除成功')
  fetchData()
}

const handleResize = () => { windowWidth.value = window.innerWidth }

onMounted(() => {
  fetchData()
  window.addEventListener('resize', handleResize)
})
</script>

<style lang="scss" scoped>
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

.pagination {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
  
  @media (max-width: 480px) {
    justify-content: center;
  }
}
</style>
