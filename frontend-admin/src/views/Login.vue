<template>
  <div class="login-page">
    <!-- 动态背景 -->
    <div class="bg-container">
      <div class="bg-gradient"></div>
      <div class="bg-grid"></div>
      <div class="floating-shapes">
        <div class="shape shape-1"></div>
        <div class="shape shape-2"></div>
        <div class="shape shape-3"></div>
      </div>
    </div>

    <!-- 主内容区 -->
    <div class="main-container">
      <!-- 左侧信息区 -->
      <div class="info-section">
        <div class="logo-box">
          <div class="logo-circle">
            <svg viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
              <path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"/>
            </svg>
          </div>
        </div>
        <h1 class="system-title">微网控制系统</h1>
        <p class="system-subtitle">MicroGrid Control Platform</p>
        <p class="system-desc">工业园区智慧能源管理平台</p>
        
        <div class="feature-list">
          <div class="feature-item">
            <div class="feature-dot"></div>
            <span>多能互补 · 智能调度</span>
          </div>
          <div class="feature-item">
            <div class="feature-dot"></div>
            <span>实时监控 · 数据分析</span>
          </div>
          <div class="feature-item">
            <div class="feature-dot"></div>
            <span>安全可靠 · 高效运维</span>
          </div>
        </div>
      </div>

      <!-- 右侧登录区 -->
      <div class="login-section">
        <div class="login-box">
          <div class="login-header">
            <h2>用户登录</h2>
            <p>请输入您的账号信息</p>
          </div>

          <form class="login-form" @submit.prevent="handleLogin">
            <div class="form-group">
              <label>用户名</label>
              <div class="input-box" :class="{ focused: usernameFocused, filled: form.username }">
                <svg class="input-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/>
                  <circle cx="12" cy="7" r="4"/>
                </svg>
                <input 
                  type="text" 
                  v-model="form.username"
                  placeholder="请输入用户名"
                  autocomplete="off"
                  @focus="usernameFocused = true"
                  @blur="usernameFocused = false"
                />
              </div>
            </div>

            <div class="form-group">
              <label>密码</label>
              <div class="input-box" :class="{ focused: passwordFocused, filled: form.password }">
                <svg class="input-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  <rect x="3" y="11" width="18" height="11" rx="2" ry="2"/>
                  <path d="M7 11V7a5 5 0 0 1 10 0v4"/>
                </svg>
                <input 
                  :type="showPassword ? 'text' : 'password'" 
                  v-model="form.password"
                  placeholder="请输入密码"
                  autocomplete="off"
                  @focus="passwordFocused = true"
                  @blur="passwordFocused = false"
                />
                <button type="button" class="toggle-pwd" @click="showPassword = !showPassword">
                  <svg v-if="!showPassword" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/>
                    <circle cx="12" cy="12" r="3"/>
                  </svg>
                  <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24"/>
                    <line x1="1" y1="1" x2="23" y2="23"/>
                  </svg>
                </button>
              </div>
            </div>

            <button type="submit" class="submit-btn" :disabled="loading">
              <span v-if="!loading">登 录</span>
              <span v-else class="loading-text">
                <svg class="spinner" viewBox="0 0 24 24">
                  <circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="3" fill="none" stroke-dasharray="60" stroke-linecap="round"/>
                </svg>
                登录中...
              </span>
            </button>
          </form>

          <p class="copyright">© 2026 MicroGrid Control System</p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '@/api'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const showPassword = ref(false)
const usernameFocused = ref(false)
const passwordFocused = ref(false)

const form = reactive({ username: '', password: '' })

const handleLogin = async () => {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    const res = await login(form)
    userStore.setToken(res.token)
    userStore.setUserInfo({ userId: res.userId, username: res.username, nickname: res.nickname, role: res.role })
    ElMessage.success('登录成功')
    router.push('/dashboard')
  } catch (e) {
    ElMessage.error(e.message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<style lang="scss" scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
  background: #0a0e17;
  overflow: hidden;
}

// 背景
.bg-container {
  position: fixed;
  inset: 0;
  pointer-events: none;
}

.bg-gradient {
  position: absolute;
  inset: 0;
  background: 
    radial-gradient(circle at 20% 30%, rgba(56, 189, 248, 0.08) 0%, transparent 40%),
    radial-gradient(circle at 80% 70%, rgba(139, 92, 246, 0.08) 0%, transparent 40%),
    radial-gradient(circle at 50% 50%, rgba(34, 197, 94, 0.05) 0%, transparent 50%);
}

.bg-grid {
  position: absolute;
  inset: 0;
  background-image: 
    linear-gradient(rgba(56, 189, 248, 0.03) 1px, transparent 1px),
    linear-gradient(90deg, rgba(56, 189, 248, 0.03) 1px, transparent 1px);
  background-size: 50px 50px;
}

.floating-shapes {
  position: absolute;
  inset: 0;
  
  .shape {
    position: absolute;
    border-radius: 50%;
    filter: blur(60px);
    opacity: 0.5;
    animation: float 20s ease-in-out infinite;
  }
  
  .shape-1 {
    width: 400px;
    height: 400px;
    background: linear-gradient(135deg, #38bdf8, #818cf8);
    top: -100px;
    left: -100px;
  }
  
  .shape-2 {
    width: 300px;
    height: 300px;
    background: linear-gradient(135deg, #a78bfa, #f472b6);
    bottom: -50px;
    right: -50px;
    animation-delay: -7s;
  }
  
  .shape-3 {
    width: 250px;
    height: 250px;
    background: linear-gradient(135deg, #34d399, #38bdf8);
    top: 50%;
    left: 50%;
    animation-delay: -14s;
  }
}

@keyframes float {
  0%, 100% { transform: translate(0, 0) scale(1); }
  33% { transform: translate(30px, -30px) scale(1.1); }
  66% { transform: translate(-20px, 20px) scale(0.9); }
}

// 主容器
.main-container {
  display: flex;
  width: 1000px;
  max-width: 95vw;
  gap: 60px;
  position: relative;
  z-index: 1;
}

// 左侧信息
.info-section {
  flex: 1;
  padding: 40px 0;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.logo-box {
  margin-bottom: 30px;
  
  .logo-circle {
    width: 80px;
    height: 80px;
    background: linear-gradient(135deg, #38bdf8, #818cf8);
    border-radius: 20px;
    display: flex;
    align-items: center;
    justify-content: center;
    box-shadow: 0 20px 40px rgba(56, 189, 248, 0.3);
    
    svg {
      width: 40px;
      height: 40px;
      color: white;
    }
  }
}

.system-title {
  font-size: 42px;
  font-weight: 700;
  color: #f8fafc;
  margin-bottom: 8px;
  letter-spacing: 2px;
}

.system-subtitle {
  font-size: 16px;
  color: #64748b;
  margin-bottom: 16px;
  letter-spacing: 1px;
}

.system-desc {
  font-size: 18px;
  color: #94a3b8;
  margin-bottom: 50px;
}

.feature-list {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.feature-item {
  display: flex;
  align-items: center;
  gap: 16px;
  
  .feature-dot {
    width: 12px;
    height: 12px;
    background: linear-gradient(135deg, #38bdf8, #818cf8);
    border-radius: 50%;
    box-shadow: 0 0 20px rgba(56, 189, 248, 0.5);
  }
  
  span {
    font-size: 16px;
    color: #cbd5e1;
    letter-spacing: 1px;
  }
}

// 右侧登录
.login-section {
  width: 420px;
  display: flex;
  align-items: center;
}

.login-box {
  width: 100%;
  padding: 50px 40px;
  background: rgba(15, 23, 42, 0.8);
  backdrop-filter: blur(20px);
  border: 1px solid rgba(148, 163, 184, 0.1);
  border-radius: 24px;
  box-shadow: 0 25px 50px rgba(0, 0, 0, 0.5);
}

.login-header {
  text-align: center;
  margin-bottom: 40px;
  
  h2 {
    font-size: 28px;
    font-weight: 600;
    color: #f1f5f9;
    margin-bottom: 8px;
  }
  
  p {
    font-size: 14px;
    color: #64748b;
  }
}

.login-form {
  .form-group {
    margin-bottom: 24px;
    
    label {
      display: block;
      font-size: 14px;
      color: #94a3b8;
      margin-bottom: 10px;
      font-weight: 500;
    }
  }
  
  .input-box {
    position: relative;
    display: flex;
    align-items: center;
    background: rgba(30, 41, 59, 0.8);
    border: 2px solid rgba(71, 85, 105, 0.5);
    border-radius: 12px;
    transition: all 0.3s ease;
    
    &:hover {
      border-color: rgba(56, 189, 248, 0.5);
    }
    
    &.focused {
      border-color: #38bdf8;
      background: rgba(30, 41, 59, 1);
      box-shadow: 0 0 0 4px rgba(56, 189, 248, 0.1);
    }
    
    .input-icon {
      width: 20px;
      height: 20px;
      margin-left: 16px;
      color: #64748b;
      flex-shrink: 0;
      transition: color 0.3s;
    }
    
    &.focused .input-icon,
    &.filled .input-icon {
      color: #38bdf8;
    }
    
    input {
      flex: 1;
      height: 52px;
      padding: 0 16px;
      background: transparent;
      border: none;
      outline: none;
      font-size: 15px;
      color: #f1f5f9;
      
      &::placeholder {
        color: #475569;
      }
      
      &:-webkit-autofill {
        -webkit-box-shadow: 0 0 0 1000px rgba(30, 41, 59, 1) inset !important;
        -webkit-text-fill-color: #f1f5f9 !important;
        caret-color: #f1f5f9;
      }
    }
    
    .toggle-pwd {
      width: 44px;
      height: 44px;
      display: flex;
      align-items: center;
      justify-content: center;
      background: transparent;
      border: none;
      cursor: pointer;
      margin-right: 4px;
      border-radius: 8px;
      transition: background 0.2s;
      
      &:hover {
        background: rgba(56, 189, 248, 0.1);
      }
      
      svg {
        width: 20px;
        height: 20px;
        color: #64748b;
      }
    }
  }
  
  .submit-btn {
    width: 100%;
    height: 54px;
    margin-top: 32px;
    background: linear-gradient(135deg, #38bdf8, #818cf8);
    border: none;
    border-radius: 12px;
    font-size: 16px;
    font-weight: 600;
    color: white;
    cursor: pointer;
    transition: all 0.3s ease;
    
    &:hover:not(:disabled) {
      transform: translateY(-2px);
      box-shadow: 0 15px 30px rgba(56, 189, 248, 0.4);
    }
    
    &:active:not(:disabled) {
      transform: translateY(0);
    }
    
    &:disabled {
      opacity: 0.7;
      cursor: not-allowed;
    }
    
    .loading-text {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      
      .spinner {
        width: 20px;
        height: 20px;
        animation: spin 1s linear infinite;
      }
    }
  }
}

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

.copyright {
  margin-top: 30px;
  text-align: center;
  font-size: 12px;
  color: #475569;
}

// 响应式
@media (max-width: 900px) {
  .main-container {
    flex-direction: column;
    padding: 40px 20px;
    gap: 40px;
  }
  
  .info-section {
    text-align: center;
    padding: 0;
    
    .logo-box {
      display: flex;
      justify-content: center;
    }
    
    .feature-list {
      align-items: center;
    }
  }
  
  .login-section {
    width: 100%;
  }
  
  .system-title {
    font-size: 32px;
  }
}
</style>
