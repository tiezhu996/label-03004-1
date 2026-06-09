<template>
  <teleport to="body">
    <transition name="fade">
      <div v-if="visible" class="confirm-dialog-overlay" @click.self="handleCancel">
        <div class="confirm-dialog">
          <div class="confirm-dialog-header">
            <span :class="['confirm-dialog-icon', type]">
              <svg v-if="type === 'warning'" viewBox="0 0 24 24" width="24" height="24" fill="currentColor">
                <path d="M1 21h22L12 2 1 21zm12-3h-2v-2h2v2zm0-4h-2v-4h2v4z"/>
              </svg>
              <svg v-else-if="type === 'danger'" viewBox="0 0 24 24" width="24" height="24" fill="currentColor">
                <path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-2h2v2zm0-4h-2V7h2v6z"/>
              </svg>
              <svg v-else viewBox="0 0 24 24" width="24" height="24" fill="currentColor">
                <path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z"/>
              </svg>
            </span>
            <span class="confirm-dialog-title">{{ title }}</span>
          </div>
          <div class="confirm-dialog-body">
            <slot>{{ message }}</slot>
          </div>
          <div class="confirm-dialog-footer">
            <button class="btn btn-default" @click="handleCancel" :disabled="loading">
              {{ cancelText }}
            </button>
            <button 
              :class="['btn', type === 'danger' ? 'btn-danger' : 'btn-primary']" 
              @click="handleConfirm"
              :disabled="loading"
            >
              <span v-if="loading" class="loading-spinner-small"></span>
              {{ confirmText }}
            </button>
          </div>
        </div>
      </div>
    </transition>
  </teleport>
</template>

<script setup>
import { ref } from 'vue'

const props = defineProps({
  visible: {
    type: Boolean,
    default: false
  },
  title: {
    type: String,
    default: '确认操作'
  },
  message: {
    type: String,
    default: '确定要执行此操作吗？'
  },
  type: {
    type: String,
    default: 'warning',
    validator: (value) => ['info', 'warning', 'danger'].includes(value)
  },
  confirmText: {
    type: String,
    default: '确定'
  },
  cancelText: {
    type: String,
    default: '取消'
  },
  loading: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['confirm', 'cancel', 'update:visible'])

const handleConfirm = () => {
  emit('confirm')
}

const handleCancel = () => {
  emit('cancel')
  emit('update:visible', false)
}
</script>

<style scoped>
.confirm-dialog-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.5);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
}

.confirm-dialog {
  background: #fff;
  border-radius: 8px;
  padding: 24px;
  min-width: 400px;
  max-width: 500px;
  box-shadow: 0 4px 24px rgba(0, 0, 0, 0.15);
}

.confirm-dialog-header {
  display: flex;
  align-items: center;
  margin-bottom: 16px;
}

.confirm-dialog-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: 12px;
}

.confirm-dialog-icon.warning {
  color: #e6a23c;
}

.confirm-dialog-icon.danger {
  color: #f56c6c;
}

.confirm-dialog-icon.info {
  color: #409eff;
}

.confirm-dialog-title {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
}

.confirm-dialog-body {
  color: #606266;
  font-size: 14px;
  line-height: 1.6;
  margin-bottom: 24px;
}

.confirm-dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}

.loading-spinner-small {
  display: inline-block;
  width: 14px;
  height: 14px;
  border: 2px solid rgba(255, 255, 255, 0.3);
  border-top-color: #fff;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
  margin-right: 6px;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.2s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}

@media (max-width: 768px) {
  .confirm-dialog {
    min-width: auto;
    margin: 20px;
  }
}
</style>
