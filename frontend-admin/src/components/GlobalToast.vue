<template>
  <Teleport to="body">
    <Transition name="toast-fade">
      <div v-if="visible" class="global-toast" :class="type">
        <span class="toast-icon">{{ iconMap[type] }}</span>
        <span class="toast-message">{{ message }}</span>
      </div>
    </Transition>
  </Teleport>
</template>

<script setup>
import { ref } from 'vue'

const visible = ref(false)
const message = ref('')
const type = ref('info')

const iconMap = {
  success: '✓',
  error: '✕',
  warning: '⚠',
  info: 'ℹ'
}

let timer = null

const show = (msg, msgType = 'info', duration = 3000) => {
  if (timer) clearTimeout(timer)
  message.value = msg
  type.value = msgType
  visible.value = true
  timer = setTimeout(() => {
    visible.value = false
  }, duration)
}

defineExpose({ show })
</script>

<style scoped>
.global-toast {
  position: fixed;
  top: 20px;
  left: 50%;
  transform: translateX(-50%);
  padding: 12px 24px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;
  z-index: 9999;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.15);
}
.toast-icon { font-size: 16px; font-weight: bold; }
.success { background: #f0f9eb; color: #67c23a; border: 1px solid #e1f3d8; }
.error { background: #fef0f0; color: #f56c6c; border: 1px solid #fde2e2; }
.warning { background: #fdf6ec; color: #e6a23c; border: 1px solid #faecd8; }
.info { background: #f4f4f5; color: #909399; border: 1px solid #e9e9eb; }
.toast-fade-enter-active, .toast-fade-leave-active { transition: all 0.3s ease; }
.toast-fade-enter-from, .toast-fade-leave-to { opacity: 0; transform: translateX(-50%) translateY(-20px); }
</style>
