<template>
  <el-container class="layout-container">
    <!-- 移动端遮罩 -->
    <div class="mobile-overlay" :class="{ active: sidebarOpen }" @click="sidebarOpen = false"></div>
    
    <!-- 侧边栏 -->
    <el-aside :width="sidebarWidth" class="aside" :class="{ collapsed: isCollapsed, 'mobile-open': sidebarOpen }">
      <div class="logo">
        <el-icon :size="isCollapsed ? 24 : 28" color="#409EFF"><Monitor /></el-icon>
        <span v-show="!isCollapsed" class="logo-text">微网控制系统</span>
      </div>
      <el-menu 
        :default-active="route.path" 
        router 
        background-color="#001529" 
        text-color="#ffffffb3" 
        active-text-color="#fff"
        :collapse="isCollapsed"
        @select="handleMenuSelect"
      >
        <el-menu-item index="/dashboard"><el-icon><DataAnalysis /></el-icon><span>系统总览</span></el-menu-item>
        <el-menu-item index="/topology"><el-icon><Share /></el-icon><span>系统拓扑</span></el-menu-item>
        <el-sub-menu index="energy">
          <template #title><el-icon><Sunny /></el-icon><span>能源生产</span></template>
          <el-menu-item index="/pv">光伏系统</el-menu-item>
          <el-menu-item index="/wind">风电系统</el-menu-item>
        </el-sub-menu>
        <el-menu-item index="/battery"><el-icon><Coin /></el-icon><span>储能系统</span></el-menu-item>
        <el-menu-item index="/load"><el-icon><OfficeBuilding /></el-icon><span>负载管理</span></el-menu-item>
        <el-menu-item index="/grid"><el-icon><Connection /></el-icon><span>电网控制</span></el-menu-item>
        <el-menu-item index="/strategy"><el-icon><Setting /></el-icon><span>控制策略</span></el-menu-item>
        <el-menu-item index="/alarm"><el-icon><Bell /></el-icon><span>告警管理</span></el-menu-item>
        <el-menu-item index="/report"><el-icon><Document /></el-icon><span>运行报告</span></el-menu-item>
        <el-sub-menu index="system" v-if="isAdmin">
          <template #title><el-icon><Tools /></el-icon><span>系统管理</span></template>
          <el-menu-item index="/user">用户管理</el-menu-item>
          <el-menu-item index="/log">操作日志</el-menu-item>
        </el-sub-menu>
        <el-menu-item index="/log" v-if="!isAdmin"><el-icon><Document /></el-icon><span>操作日志</span></el-menu-item>
      </el-menu>
    </el-aside>
    
    <el-container class="main-container">
      <el-header class="header">
        <div class="header-left">
          <!-- 移动端菜单按钮 -->
          <button class="menu-toggle" @click="sidebarOpen = !sidebarOpen">
            <el-icon :size="20"><Fold v-if="sidebarOpen" /><Expand v-else /></el-icon>
          </button>
          <!-- 桌面端折叠按钮 -->
          <button class="collapse-btn" @click="isCollapsed = !isCollapsed">
            <el-icon :size="18"><Fold v-if="!isCollapsed" /><Expand v-else /></el-icon>
          </button>
          <span class="page-title">{{ route.meta.title }}</span>
        </div>
        <div class="header-right">
          <el-dropdown @command="handleCommand">
            <span class="user-info">
              <el-avatar :size="32" icon="User" />
              <span class="username">{{ userStore.userInfo.nickname || userStore.userInfo.username }}</span>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { logout } from '@/api'
import { Fold, Expand, Document } from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const isCollapsed = ref(false)
const sidebarOpen = ref(false)
const windowWidth = ref(window.innerWidth)

// 判断是否为管理员
const isAdmin = computed(() => userStore.userInfo.role === 'ADMIN')

const isMobile = computed(() => windowWidth.value < 768)
const isTablet = computed(() => windowWidth.value >= 768 && windowWidth.value < 1024)

const sidebarWidth = computed(() => {
  if (isMobile.value) return '220px'
  return isCollapsed.value ? '64px' : '220px'
})

const handleResize = () => {
  windowWidth.value = window.innerWidth
  if (isMobile.value) {
    sidebarOpen.value = false
  }
}

const handleMenuSelect = () => {
  if (isMobile.value) {
    sidebarOpen.value = false
  }
}

const handleCommand = async (cmd) => {
  if (cmd === 'logout') {
    await logout()
    userStore.logout()
    router.push('/login')
  }
}

onMounted(() => {
  window.addEventListener('resize', handleResize)
  if (isTablet.value) {
    isCollapsed.value = true
  }
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
})
</script>

<style lang="scss" scoped>
.layout-container {
  height: 100vh;
  overflow: hidden;
}

// 移动端遮罩
.mobile-overlay {
  display: none;
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.5);
  z-index: 998;
  opacity: 0;
  transition: opacity 0.3s;
  
  &.active {
    opacity: 1;
  }
  
  @media (max-width: 767px) {
    display: block;
    pointer-events: none;
    
    &.active {
      pointer-events: auto;
    }
  }
}

// 侧边栏
.aside {
  background: #001529;
  overflow-y: auto;
  overflow-x: hidden;
  transition: width 0.3s ease;
  z-index: 999;

  .logo {
    height: 60px;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
    color: #fff;
    font-size: 16px;
    font-weight: 600;
    border-bottom: 1px solid #ffffff1a;
    white-space: nowrap;
    overflow: hidden;
    
    .logo-text {
      transition: opacity 0.3s;
    }
  }

  .el-menu {
    border-right: none;
    
    &:not(.el-menu--collapse) {
      width: 220px;
    }
  }
  
  &.collapsed .logo {
    padding: 0;
  }
  
  // 移动端侧边栏
  @media (max-width: 767px) {
    position: fixed;
    left: 0;
    top: 0;
    height: 100vh;
    transform: translateX(-100%);
    transition: transform 0.3s ease;
    
    &.mobile-open {
      transform: translateX(0);
    }
  }
}

// 主容器
.main-container {
  flex: 1;
  overflow: hidden;
}

// 头部
.header {
  background: #fff;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.1);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 16px;
  height: 60px;

  .header-left {
    display: flex;
    align-items: center;
    gap: 12px;
  }
  
  .menu-toggle {
    display: none;
    align-items: center;
    justify-content: center;
    width: 36px;
    height: 36px;
    border: none;
    background: #f5f7fa;
    border-radius: 8px;
    cursor: pointer;
    transition: background 0.2s;
    
    &:hover {
      background: #e4e7ed;
    }
    
    @media (max-width: 767px) {
      display: flex;
    }
  }
  
  .collapse-btn {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 32px;
    height: 32px;
    border: none;
    background: transparent;
    border-radius: 6px;
    cursor: pointer;
    transition: background 0.2s;
    
    &:hover {
      background: #f5f7fa;
    }
    
    @media (max-width: 767px) {
      display: none;
    }
  }

  .page-title {
    font-size: 18px;
    font-weight: 600;
    color: #303133;
    
    @media (max-width: 767px) {
      font-size: 16px;
    }
  }

  .user-info {
    display: flex;
    align-items: center;
    gap: 8px;
    cursor: pointer;

    .username {
      color: #606266;
      
      @media (max-width: 480px) {
        display: none;
      }
    }
  }
}

// 主内容区
.main {
  background: #f5f7fa;
  padding: 0;
  overflow-y: auto;
  height: calc(100vh - 60px);
}
</style>
