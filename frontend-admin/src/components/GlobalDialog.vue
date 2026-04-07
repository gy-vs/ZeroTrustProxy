<template>
  <Teleport to="body">
    <Transition name="dialog-fade">
      <div v-if="visible" class="dialog-overlay" @click.self="handleOverlayClick">
        <div class="dialog-container" :style="{ width: width }">
          <div class="dialog-header">
            <span class="dialog-title">{{ title }}</span>
            <span class="dialog-close" @click="handleClose">✕</span>
          </div>
          <div class="dialog-body">
            <p v-if="content">{{ content }}</p>
            <slot></slot>
          </div>
          <div class="dialog-footer" v-if="showFooter">
            <button class="btn btn-cancel" @click="handleCancel" v-if="showCancel">{{ cancelText }}</button>
            <button class="btn btn-confirm" @click="handleConfirm">{{ confirmText }}</button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<script setup>
import { ref } from 'vue'

const visible = ref(false)
const title = ref('提示')
const content = ref('')
const width = ref('420px')
const showFooter = ref(true)
const showCancel = ref(true)
const confirmText = ref('确定')
const cancelText = ref('取消')
const closeOnClickOverlay = ref(true)

let resolvePromise = null

const open = (options = {}) => {
  title.value = options.title || '提示'
  content.value = options.content || ''
  width.value = options.width || '420px'
  showFooter.value = options.showFooter !== false
  showCancel.value = options.showCancel !== false
  confirmText.value = options.confirmText || '确定'
  cancelText.value = options.cancelText || '取消'
  closeOnClickOverlay.value = options.closeOnClickOverlay !== false
  visible.value = true
  
  return new Promise((resolve) => {
    resolvePromise = resolve
  })
}

const close = () => {
  visible.value = false
}

const handleConfirm = () => {
  visible.value = false
  resolvePromise?.({ confirmed: true })
}

const handleCancel = () => {
  visible.value = false
  resolvePromise?.({ confirmed: false })
}

const handleClose = () => {
  visible.value = false
  resolvePromise?.({ confirmed: false })
}

const handleOverlayClick = () => {
  if (closeOnClickOverlay.value) {
    handleClose()
  }
}

defineExpose({ open, close })
</script>

<style scoped>
.dialog-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.5);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 9998;
}
.dialog-container {
  background: #fff;
  border-radius: 8px;
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.2);
  overflow: hidden;
}
.dialog-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16px 20px;
  border-bottom: 1px solid #eee;
}
.dialog-title { font-size: 16px; font-weight: 600; color: #303133; }
.dialog-close { cursor: pointer; color: #909399; font-size: 16px; }
.dialog-close:hover { color: #409eff; }
.dialog-body { padding: 20px; color: #606266; line-height: 1.6; }
.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
  padding: 12px 20px;
  border-top: 1px solid #eee;
}
.btn {
  padding: 8px 20px;
  border-radius: 4px;
  font-size: 14px;
  cursor: pointer;
  border: none;
  transition: all 0.2s;
}
.btn-cancel { background: #f5f5f5; color: #606266; }
.btn-cancel:hover { background: #e8e8e8; }
.btn-confirm { background: #409eff; color: #fff; }
.btn-confirm:hover { background: #66b1ff; }
.dialog-fade-enter-active, .dialog-fade-leave-active { transition: opacity 0.3s ease; }
.dialog-fade-enter-from, .dialog-fade-leave-to { opacity: 0; }
</style>
