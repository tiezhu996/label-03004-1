<template>
  <div class="report-container">
    <!-- 报告类型和日期选择 -->
    <el-card class="filter-card">
      <div class="filter-form">
        <div class="filter-row">
          <div class="filter-item">
            <span class="filter-label">报告类型</span>
            <el-radio-group v-model="reportType" @change="handleTypeChange" size="small">
              <el-radio-button value="daily">日报</el-radio-button>
              <el-radio-button value="monthly">月报</el-radio-button>
            </el-radio-group>
          </div>
          <div class="filter-item">
            <span class="filter-label">{{ reportType === 'daily' ? '选择日期' : '选择月份' }}</span>
            <el-date-picker 
              v-if="reportType === 'daily'"
              v-model="selectedDate" 
              type="date" 
              placeholder="选择日期" 
              :disabled-date="disableFuture" 
              value-format="YYYY-MM-DD"
              size="small"
              class="date-picker" />
            <el-date-picker 
              v-else
              v-model="selectedMonth" 
              type="month" 
              placeholder="选择月份"
              :disabled-date="disableFuture" 
              value-format="YYYY-MM"
              size="small"
              class="date-picker" />
          </div>
        </div>
        <div class="filter-actions">
          <el-button type="primary" @click="loadReport" :loading="loading" size="small">
            <el-icon><Search /></el-icon><span>生成报告</span>
          </el-button>
          <el-button type="success" @click="exportReport" :loading="exporting" :disabled="!reportData" size="small">
            <el-icon><Download /></el-icon><span>导出Excel</span>
          </el-button>
        </div>
      </div>
    </el-card>

    <!-- 报告内容 -->
    <template v-if="reportData">
      <!-- 基本信息 -->
      <el-card class="section-card">
        <template #header><span class="section-title">📊 报告概览</span></template>
        <div class="overview-grid">
          <div class="overview-item">
            <span class="overview-label">报告类型</span>
            <span class="overview-value">{{ reportType === 'daily' ? '日报' : '月报' }}</span>
          </div>
          <div class="overview-item">
            <span class="overview-label">报告周期</span>
            <span class="overview-value">{{ reportData.period }}</span>
          </div>
          <div class="overview-item">
            <span class="overview-label">生成时间</span>
            <span class="overview-value">{{ reportData.generatedAt }}</span>
          </div>
          <div class="overview-item">
            <span class="overview-label">数据点数</span>
            <span class="overview-value">{{ reportData.dataPoints || '-' }}</span>
          </div>
        </div>
      </el-card>

      <!-- 发电统计 -->
      <el-card class="section-card">
        <template #header><span class="section-title">⚡ 发电统计</span></template>
        <div class="stat-grid stat-grid-3">
          <div class="stat-box pv">
            <div class="stat-label">光伏发电量</div>
            <div class="stat-value">{{ formatNumber(reportData.generation?.pvEnergy) }} <span class="stat-unit">kWh</span></div>
          </div>
          <div class="stat-box wind">
            <div class="stat-label">风电发电量</div>
            <div class="stat-value">{{ formatNumber(reportData.generation?.windEnergy) }} <span class="stat-unit">kWh</span></div>
          </div>
          <div class="stat-box total">
            <div class="stat-label">总发电量</div>
            <div class="stat-value">{{ formatNumber(reportData.generation?.totalEnergy) }} <span class="stat-unit">kWh</span></div>
          </div>
        </div>
      </el-card>

      <!-- 负载与储能 -->
      <el-card class="section-card">
        <template #header><span class="section-title">🔋 负载与储能</span></template>
        <div class="stat-grid stat-grid-4">
          <div class="stat-box load">
            <div class="stat-label">总用电量</div>
            <div class="stat-value">{{ formatNumber(reportData.load?.totalEnergy) }} <span class="stat-unit">kWh</span></div>
          </div>
          <div class="stat-box charge">
            <div class="stat-label">储能充电量</div>
            <div class="stat-value">{{ formatNumber(reportData.battery?.chargeEnergy) }} <span class="stat-unit">kWh</span></div>
          </div>
          <div class="stat-box discharge">
            <div class="stat-label">储能放电量</div>
            <div class="stat-value">{{ formatNumber(reportData.battery?.dischargeEnergy) }} <span class="stat-unit">kWh</span></div>
          </div>
          <div class="stat-box soc">
            <div class="stat-label">平均SOC</div>
            <div class="stat-value">{{ formatNumber(reportData.battery?.avgSoc) }} <span class="stat-unit">%</span></div>
          </div>
        </div>
      </el-card>

      <!-- 经济分析 -->
      <el-card class="section-card">
        <template #header><span class="section-title">💰 经济分析</span></template>
        <div class="stat-grid stat-grid-4">
          <div class="stat-box income">
            <div class="stat-label">售电收入</div>
            <div class="stat-value">¥{{ formatNumber(reportData.economic?.exportRevenue) }}</div>
          </div>
          <div class="stat-box cost">
            <div class="stat-label">购电成本</div>
            <div class="stat-value">¥{{ formatNumber(reportData.economic?.importCost) }}</div>
          </div>
          <div class="stat-box profit">
            <div class="stat-label">总经济效益</div>
            <div class="stat-value" :class="{ positive: reportData.economic?.totalBenefit > 0, negative: reportData.economic?.totalBenefit < 0 }">
              ¥{{ formatNumber(reportData.economic?.totalBenefit) }}
            </div>
          </div>
          <div class="stat-box saving">
            <div class="stat-label">自发自用节省</div>
            <div class="stat-value">¥{{ formatNumber(reportData.economic?.selfConsumeSaving) }}</div>
          </div>
        </div>
      </el-card>

      <!-- 效率分析 -->
      <el-card class="section-card">
        <template #header><span class="section-title">📈 效率分析</span></template>
        <div class="stat-grid stat-grid-4">
          <div class="stat-box">
            <div class="stat-label">能源利用率</div>
            <div class="stat-value">{{ formatNumber(reportData.efficiency?.energyUtilization) }} <span class="stat-unit">%</span></div>
          </div>
          <div class="stat-box">
            <div class="stat-label">可再生能源渗透率</div>
            <div class="stat-value">{{ formatNumber(reportData.efficiency?.renewablePenetration) }} <span class="stat-unit">%</span></div>
          </div>
          <div class="stat-box">
            <div class="stat-label">储能利用率</div>
            <div class="stat-value">{{ formatNumber(reportData.efficiency?.batteryUtilization) }} <span class="stat-unit">%</span></div>
          </div>
          <div class="stat-box">
            <div class="stat-label">自给率</div>
            <div class="stat-value">{{ formatNumber(reportData.economic?.selfSufficiencyRate) }} <span class="stat-unit">%</span></div>
          </div>
        </div>
      </el-card>

      <!-- 同比/环比分析 (仅月报) -->
      <el-card class="section-card" v-if="reportType === 'monthly' && reportData.comparison">
        <template #header><span class="section-title">📉 对比分析</span></template>
        <div class="table-wrapper">
          <el-table :data="comparisonData" stripe size="small">
            <el-table-column prop="metric" label="指标" min-width="100" />
            <el-table-column prop="current" label="本期" min-width="80" />
            <el-table-column prop="lastMonth" label="上月" min-width="80" />
            <el-table-column prop="lastYear" label="去年同期" min-width="80" />
            <el-table-column label="环比" min-width="70">
              <template #default="{ row }">
                <span :class="getChangeClass(row.momChange)">{{ formatChange(row.momChange) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="同比" min-width="70">
              <template #default="{ row }">
                <span :class="getChangeClass(row.yoyChange)">{{ formatChange(row.yoyChange) }}</span>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-card>
    </template>

    <!-- 空状态 -->
    <el-empty v-else-if="!loading" description="请选择日期并生成报告" />
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Download } from '@element-plus/icons-vue'
import { getDailyReport, getMonthlyReport, exportDailyReport, exportMonthlyReport } from '@/api'
import axios from 'axios'
import { useUserStore } from '@/stores/user'

const reportType = ref('daily')
const selectedDate = ref('')
const selectedMonth = ref('')
const loading = ref(false)
const exporting = ref(false)
const reportData = ref(null)

const userStore = useUserStore()

const disableFuture = (date) => date > new Date()

const handleTypeChange = () => {
  reportData.value = null
}

const loadReport = async () => {
  if (reportType.value === 'daily' && !selectedDate.value) {
    ElMessage.warning('请选择日期')
    return
  }
  if (reportType.value === 'monthly' && !selectedMonth.value) {
    ElMessage.warning('请选择月份')
    return
  }
  
  loading.value = true
  try {
    if (reportType.value === 'daily') {
      reportData.value = await getDailyReport(selectedDate.value)
    } else {
      const [year, month] = selectedMonth.value.split('-')
      reportData.value = await getMonthlyReport(parseInt(year), parseInt(month))
    }
    ElMessage.success('报告生成成功')
  } catch (e) {
    ElMessage.error('报告生成失败')
  } finally {
    loading.value = false
  }
}

const exportReport = async () => {
  exporting.value = true
  try {
    let response, filename
    const config = {
      responseType: 'blob',
      headers: { Authorization: `Bearer ${userStore.token}` }
    }
    
    if (reportType.value === 'daily') {
      response = await axios.get(`/api/report/daily/export?date=${selectedDate.value}`, config)
      filename = `microgrid_daily_report_${selectedDate.value}.xlsx`
    } else {
      const [year, month] = selectedMonth.value.split('-')
      response = await axios.get(`/api/report/monthly/export?year=${year}&month=${month}`, config)
      filename = `microgrid_monthly_report_${year}_${month}.xlsx`
    }
    
    // 下载文件
    const url = window.URL.createObjectURL(new Blob([response.data]))
    const link = document.createElement('a')
    link.href = url
    link.setAttribute('download', filename)
    document.body.appendChild(link)
    link.click()
    link.remove()
    window.URL.revokeObjectURL(url)
    
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error('导出失败')
  } finally {
    exporting.value = false
  }
}

const formatNumber = (val) => {
  if (val === null || val === undefined) return '-'
  return Number(val).toFixed(2)
}

const formatChange = (val) => {
  if (val === null || val === undefined) return '-'
  const prefix = val > 0 ? '+' : ''
  return `${prefix}${val.toFixed(2)}%`
}

const getChangeClass = (val) => {
  if (val > 0) return 'positive'
  if (val < 0) return 'negative'
  return ''
}

const comparisonData = computed(() => {
  if (!reportData.value?.comparison) return []
  const c = reportData.value.comparison
  return [
    { metric: '总发电量(kWh)', current: formatNumber(c.currentGeneration), lastMonth: formatNumber(c.lastMonthGeneration), lastYear: formatNumber(c.lastYearGeneration), momChange: c.generationMoM, yoyChange: c.generationYoY },
    { metric: '总用电量(kWh)', current: formatNumber(c.currentConsumption), lastMonth: formatNumber(c.lastMonthConsumption), lastYear: formatNumber(c.lastYearConsumption), momChange: c.consumptionMoM, yoyChange: c.consumptionYoY },
    { metric: '净收益(元)', current: formatNumber(c.currentProfit), lastMonth: formatNumber(c.lastMonthProfit), lastYear: formatNumber(c.lastYearProfit), momChange: c.profitMoM, yoyChange: c.profitYoY }
  ]
})
</script>

<style lang="scss" scoped>
.report-container {
  padding: 16px;
  
  @media (max-width: 767px) {
    padding: 12px;
  }
}

.filter-card {
  margin-bottom: 16px;
  
  :deep(.el-card__body) {
    padding: 16px;
    
    @media (max-width: 767px) {
      padding: 12px;
    }
  }
}

.filter-form {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: flex-end;
  
  @media (max-width: 767px) {
    flex-direction: column;
    align-items: stretch;
  }
}

.filter-row {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  flex: 1;
  
  @media (max-width: 767px) {
    flex-direction: column;
  }
}

.filter-item {
  display: flex;
  flex-direction: column;
  gap: 6px;
  
  .filter-label {
    font-size: 13px;
    color: #606266;
  }
  
  .date-picker {
    width: 160px;
    
    @media (max-width: 767px) {
      width: 100%;
    }
  }
}

.filter-actions {
  display: flex;
  gap: 8px;
  
  @media (max-width: 767px) {
    margin-top: 4px;
    
    .el-button {
      flex: 1;
    }
  }
}

.section-card {
  margin-bottom: 16px;
  
  :deep(.el-card__header) {
    padding: 12px 16px;
    
    @media (max-width: 767px) {
      padding: 10px 12px;
    }
  }
  
  :deep(.el-card__body) {
    padding: 16px;
    
    @media (max-width: 767px) {
      padding: 12px;
    }
  }
  
  .section-title {
    font-size: 15px;
    font-weight: 600;
    
    @media (max-width: 767px) {
      font-size: 14px;
    }
  }
}

// 概览网格
.overview-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
  
  @media (max-width: 767px) {
    grid-template-columns: repeat(2, 1fr);
  }
}

.overview-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 8px 12px;
  background: #f5f7fa;
  border-radius: 6px;
  
  .overview-label {
    font-size: 12px;
    color: #909399;
  }
  
  .overview-value {
    font-size: 14px;
    color: #303133;
    font-weight: 500;
    word-break: break-all;
  }
}

// 统计卡片网格
.stat-grid {
  display: grid;
  gap: 12px;
  
  &.stat-grid-3 {
    grid-template-columns: repeat(3, 1fr);
    
    @media (max-width: 767px) {
      grid-template-columns: 1fr;
    }
  }
  
  &.stat-grid-4 {
    grid-template-columns: repeat(4, 1fr);
    
    @media (max-width: 767px) {
      grid-template-columns: repeat(2, 1fr);
    }
    
    @media (max-width: 400px) {
      grid-template-columns: 1fr;
    }
  }
}

.stat-box {
  background: #f5f7fa;
  border-radius: 8px;
  padding: 16px 12px;
  text-align: center;
  
  @media (max-width: 767px) {
    padding: 12px 10px;
  }
  
  .stat-label {
    color: #606266;
    font-size: 13px;
    margin-bottom: 8px;
    line-height: 1.3;
    
    @media (max-width: 767px) {
      font-size: 12px;
      margin-bottom: 6px;
    }
  }
  
  .stat-value {
    font-size: 20px;
    font-weight: 600;
    color: #303133;
    line-height: 1.2;
    
    @media (max-width: 767px) {
      font-size: 18px;
    }
  }
  
  .stat-unit {
    font-size: 12px;
    font-weight: 400;
    color: #909399;
  }
  
  &.pv { background: linear-gradient(135deg, #fff7e6 0%, #ffe7ba 100%); }
  &.wind { background: linear-gradient(135deg, #e6f7ff 0%, #bae7ff 100%); }
  &.total { background: linear-gradient(135deg, #f6ffed 0%, #d9f7be 100%); }
  &.load { background: linear-gradient(135deg, #fff1f0 0%, #ffccc7 100%); }
  &.charge { background: linear-gradient(135deg, #e6fffb 0%, #b5f5ec 100%); }
  &.discharge { background: linear-gradient(135deg, #fff0f6 0%, #ffd6e7 100%); }
  &.soc { background: linear-gradient(135deg, #f9f0ff 0%, #efdbff 100%); }
  &.income { background: linear-gradient(135deg, #f6ffed 0%, #b7eb8f 100%); }
  &.cost { background: linear-gradient(135deg, #fff1f0 0%, #ffa39e 100%); }
  &.profit { background: linear-gradient(135deg, #fffbe6 0%, #ffe58f 100%); }
  &.saving { background: linear-gradient(135deg, #e6f7ff 0%, #91d5ff 100%); }
}

.table-wrapper {
  overflow-x: auto;
  -webkit-overflow-scrolling: touch;
}

.positive {
  color: #52c41a;
  font-weight: 500;
}

.negative {
  color: #f5222d;
  font-weight: 500;
}
</style>
