<template>
  <div>
    <div style="display: flex; justify-content: space-between; margin-bottom: 20px">
      <h2>应用管理</h2>
      <el-button type="primary" @click="showDialog()">新增应用</el-button>
    </div>

    <el-table :data="applications" stripe>
      <el-table-column prop="name" label="应用名称" />
      <el-table-column prop="upstream" label="后端地址" />
      <el-table-column prop="pathPrefix" label="路径前缀" />
      <el-table-column prop="enabled" label="状态">
        <template #default="{ row }">
          <el-switch v-model="row.enabled" @change="toggleStatus(row)" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150">
        <template #default="{ row }">
          <el-button size="small" @click="showDialog(row)">编辑</el-button>
          <el-button size="small" type="danger" @click="deleteApp(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑应用' : '新增应用'">
      <el-form :model="form" :rules="rules" ref="formRef" label-width="100px">
        <el-form-item label="应用名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入应用名称" />
        </el-form-item>
        <el-form-item label="后端地址" prop="upstream">
          <el-input v-model="form.upstream" placeholder="如: http://backend:8080" />
        </el-form-item>
        <el-form-item label="路径前缀" prop="pathPrefix">
          <el-input v-model="form.pathPrefix" placeholder="如: /api" />
        </el-form-item>
        <el-form-item label="Host">
          <el-input v-model="form.host" placeholder="可选，基于域名匹配" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveApp">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick } from 'vue'
import { applicationApi } from '../api'
import { toast, dialog } from '../composables/useGlobal'

const applications = ref([])
const dialogVisible = ref(false)
const formRef = ref(null)
const form = ref({})

const rules = {
  name: [
    { required: true, message: '请输入应用名称', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9_-]+$/, message: '只能包含字母、数字、下划线和横线', trigger: 'blur' }
  ],
  upstream: [
    { required: true, message: '请输入后端地址', trigger: 'blur' },
    { pattern: /^https?:\/\/.+/, message: '请输入有效的URL地址，如 http://backend:8080', trigger: 'blur' }
  ],
  pathPrefix: [
    { required: true, message: '请输入路径前缀', trigger: 'blur' },
    { pattern: /^\/.*/, message: '路径前缀必须以 / 开头', trigger: 'blur' }
  ]
}

const loadApps = async () => {
  const res = await applicationApi.list()
  applications.value = res.data
}

const showDialog = (app = {}) => {
  form.value = { ...app }
  dialogVisible.value = true
  nextTick(() => {
    formRef.value?.clearValidate()
  })
}

const saveApp = async () => {
  if (!formRef.value) return
  
  try {
    await formRef.value.validate()
  } catch {
    toast.warning('请填写必填项')
    return
  }

  try {
    const data = {
      name: form.value.name,
      upstream: form.value.upstream,
      pathPrefix: form.value.pathPrefix,
      host: form.value.host || null,
      description: form.value.description || null
    }
    if (form.value.id) {
      await applicationApi.update(form.value.id, data)
    } else {
      await applicationApi.create(data)
    }
    dialogVisible.value = false
    loadApps()
    toast.success('保存成功')
  } catch (error) {
    toast.error('保存失败: ' + (error.response?.data?.message || error.message || '未知错误'))
  }
}

const toggleStatus = async (app) => {
  try {
    await applicationApi.updateStatus(app.id, app.enabled)
    toast.success(app.enabled ? '已启用' : '已禁用')
  } catch (error) {
    toast.error('操作失败')
  }
}

const deleteApp = async (app) => {
  const { confirmed } = await dialog.confirm(`确定要删除应用 "${app.name}" 吗？`, '删除确认')
  if (confirmed) {
    try {
      await applicationApi.delete(app.id)
      loadApps()
      toast.success('删除成功')
    } catch (error) {
      toast.error('删除失败')
    }
  }
}

onMounted(loadApps)
</script>
