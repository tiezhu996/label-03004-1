import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import router from '@/router'

const api = axios.create({
  baseURL: '/api',
  timeout: 10000
})

api.interceptors.request.use(config => {
  const userStore = useUserStore()
  if (userStore.token) {
    config.headers.Authorization = `Bearer ${userStore.token}`
  }
  return config
})

api.interceptors.response.use(
  response => {
    const { code, message, data } = response.data
    if (code === 200) {
      return data
    }
    // 不在拦截器中显示错误，由调用方处理
    return Promise.reject(new Error(message || '请求失败'))
  },
  error => {
    if (error.response?.status === 401) {
      const userStore = useUserStore()
      userStore.logout()
      router.push('/login')
      ElMessage.error('登录已过期，请重新登录')
      return Promise.reject(error)
    }
    // 网络错误等由调用方处理
    const message = error.response?.data?.message || '网络错误'
    return Promise.reject(new Error(message))
  }
)

// Auth
export const login = data => api.post('/auth/login', data)
export const logout = () => api.post('/auth/logout')

// Dashboard
export const getDashboardOverview = () => api.get('/dashboard/overview')
export const getDashboardTopology = () => api.get('/dashboard/topology')
export const getDashboardTrends = (type, hours) => api.get('/dashboard/trends', { params: { type, hours } })

// PV
export const getPvSystems = () => api.get('/pv/systems')
export const getPvSystem = id => api.get(`/pv/systems/${id}`)
export const createPvSystem = data => api.post('/pv/systems', data)
export const updatePvSystem = (id, data) => api.put(`/pv/systems/${id}`, data)
export const getPvRealtimeData = () => api.get('/pv/data/realtime')

// Wind
export const getWindSystems = () => api.get('/wind/systems')
export const getWindSystem = id => api.get(`/wind/systems/${id}`)
export const createWindSystem = data => api.post('/wind/systems', data)
export const updateWindSystem = (id, data) => api.put(`/wind/systems/${id}`, data)
export const getWindRealtimeData = () => api.get('/wind/data/realtime')

// Battery
export const getBatterySystems = () => api.get('/battery/systems')
export const getBatterySystem = id => api.get(`/battery/systems/${id}`)
export const createBatterySystem = data => api.post('/battery/systems', data)
export const updateBatterySystem = (id, data) => api.put(`/battery/systems/${id}`, data)
export const chargeBattery = (id, power) => api.post(`/battery/systems/${id}/charge`, null, { params: { power } })
export const dischargeBattery = (id, power) => api.post(`/battery/systems/${id}/discharge`, null, { params: { power } })
export const standbyBattery = id => api.post(`/battery/systems/${id}/standby`)
export const getBatteryRealtimeData = () => api.get('/battery/data/realtime')

// Load
export const getLoads = () => api.get('/loads')
export const getLoad = id => api.get(`/loads/${id}`)
export const createLoad = data => api.post('/loads', data)
export const updateLoad = (id, data) => api.put(`/loads/${id}`, data)
export const switchLoad = (id, status) => api.post(`/loads/${id}/switch`, null, { params: { status } })
export const triggerImpact = id => api.post(`/loads/${id}/trigger-impact`)
export const getLoadRealtimeData = () => api.get('/loads/data/realtime')

// Grid
export const getGridStatus = () => api.get('/grid/status')
export const switchGridMode = mode => api.post('/grid/mode', null, { params: { mode } })
export const getGridBalance = () => api.get('/grid/balance')
export const setGridExport = enabled => api.post('/grid/export', null, { params: { enabled } })

// Strategy
export const getStrategies = () => api.get('/strategies')
export const getStrategy = id => api.get(`/strategies/${id}`)
export const createStrategy = data => api.post('/strategies', data)
export const updateStrategy = (id, data) => api.put(`/strategies/${id}`, data)
export const activateStrategy = id => api.post(`/strategies/${id}/activate`)
export const executeStrategy = powerImbalance => api.post('/strategies/execute', null, { params: { powerImbalance } })

// Alarm
export const getAlarms = params => api.get('/alarms', { params })
export const acknowledgeAlarm = id => api.put(`/alarms/${id}/ack`)
export const resolveAlarm = id => api.put(`/alarms/${id}/resolve`)
export const getAlarmStatistics = () => api.get('/alarms/statistics')

// User
export const getUsers = params => api.get('/users', { params })
export const createUser = data => api.post('/users', data)
export const updateUser = (id, data) => api.put(`/users/${id}`, data)
export const deleteUser = id => api.delete(`/users/${id}`)

// Log
export const getLogs = params => api.get('/logs', { params })

// Report
export const getDailyReport = date => api.get('/report/daily', { params: { date } })
export const getMonthlyReport = (year, month) => api.get('/report/monthly', { params: { year, month } })
export const exportDailyReport = date => api.get('/report/daily/export', { params: { date }, responseType: 'blob' })
export const exportMonthlyReport = (year, month) => api.get('/report/monthly/export', { params: { year, month }, responseType: 'blob' })

export default api
