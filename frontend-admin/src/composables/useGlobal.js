import { ref } from 'vue'

// Toast 单例
const toastRef = ref(null)

export const setToastRef = (ref) => {
  toastRef.value = ref
}

export const toast = {
  success: (msg, duration) => toastRef.value?.show(msg, 'success', duration),
  error: (msg, duration) => toastRef.value?.show(msg, 'error', duration),
  warning: (msg, duration) => toastRef.value?.show(msg, 'warning', duration),
  info: (msg, duration) => toastRef.value?.show(msg, 'info', duration)
}

// Dialog 单例
const dialogRef = ref(null)

export const setDialogRef = (ref) => {
  dialogRef.value = ref
}

export const dialog = {
  open: (options) => dialogRef.value?.open(options),
  close: () => dialogRef.value?.close(),
  
  // 快捷方法
  confirm: (content, title = '确认') => {
    return dialogRef.value?.open({ title, content })
  },
  alert: (content, title = '提示') => {
    return dialogRef.value?.open({ title, content, showCancel: false })
  }
}
