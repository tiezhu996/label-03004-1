import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue')
  },
  {
    path: '/',
    component: () => import('@/views/Layout.vue'),
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'Dashboard', component: () => import('@/views/Dashboard.vue'), meta: { title: '系统总览' } },
      { path: 'topology', name: 'Topology', component: () => import('@/views/Topology.vue'), meta: { title: '系统拓扑' } },
      { path: 'pv', name: 'PvSystem', component: () => import('@/views/PvSystem.vue'), meta: { title: '光伏系统' } },
      { path: 'wind', name: 'WindSystem', component: () => import('@/views/WindSystem.vue'), meta: { title: '风电系统' } },
      { path: 'battery', name: 'BatterySystem', component: () => import('@/views/BatterySystem.vue'), meta: { title: '储能系统' } },
      { path: 'load', name: 'LoadSystem', component: () => import('@/views/LoadSystem.vue'), meta: { title: '负载管理' } },
      { path: 'grid', name: 'GridControl', component: () => import('@/views/GridControl.vue'), meta: { title: '电网控制' } },
      { path: 'strategy', name: 'Strategy', component: () => import('@/views/Strategy.vue'), meta: { title: '控制策略' } },
      { path: 'alarm', name: 'Alarm', component: () => import('@/views/Alarm.vue'), meta: { title: '告警管理' } },
      { path: 'report', name: 'Report', component: () => import('@/views/Report.vue'), meta: { title: '运行报告' } },
      { path: 'user', name: 'User', component: () => import('@/views/User.vue'), meta: { title: '用户管理', requireAdmin: true } },
      { path: 'log', name: 'Log', component: () => import('@/views/Log.vue'), meta: { title: '操作日志' } }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, _from, next) => {
  const userStore = useUserStore()
  if (to.path !== '/login' && !userStore.token) {
    next('/login')
  } else if (to.meta.requireAdmin && userStore.userInfo.role !== 'ADMIN') {
    // 需要管理员权限但当前用户不是管理员，重定向到首页
    next('/dashboard')
  } else {
    next()
  }
})

export default router
