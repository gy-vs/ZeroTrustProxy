<template>
  <div>
    <div style="display: flex; justify-content: space-between; margin-bottom: 20px">
      <h2>访问策略配置</h2>
      <el-button type="primary" @click="showDialog()">新增策略</el-button>
    </div>

    <el-table :data="policies" stripe>
      <el-table-column prop="name" label="策略名称" />
      <el-table-column prop="application.name" label="应用" />
      <el-table-column prop="allowedGroups" label="允许用户组">
        <template #default="{ row }">{{ row.allowedGroups?.join(', ') || '-' }}</template>
      </el-table-column>
      <el-table-column prop="allowedCidrs" label="IP白名单">
        <template #default="{ row }">{{ row.allowedCidrs?.join(', ') || '-' }}</template>
      </el-table-column>
      <el-table-column prop="requireMfa" label="强制MFA">
        <template #default="{ row }">{{ row.requireMfa ? '是' : '否' }}</template>
      </el-table-column>
      <el-table-column prop="enabled" label="状态">
        <template #default="{ row }">
          <el-switch v-model="row.enabled" @change="toggleStatus(row)" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150">
        <template #default="{ row }">
          <el-button size="small" @click="showDialog(row)">编辑</el-button>
          <el-button size="small" type="danger" @click="deletePolicy(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑策略' : '新增策略'">
      <el-form :model="form" :rules="rules" ref="formRef" label-width="100px">
        <el-form-item label="策略名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入策略名称" />
        </el-form-item>
        <el-form-item label="应用名称" prop="appName">
          <el-select v-model="form.appName" placeholder="请选择应用" style="width: 100%">
            <el-option v-for="app in applications" :key="app.name" :label="app.name" :value="app.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="允许用户组">
          <el-input v-model="form.allowedGroupsStr" placeholder="多个用逗号分隔，如: admins, users" />
        </el-form-item>
        <el-form-item label="IP白名单">
          <el-input v-model="form.allowedCidrsStr" placeholder="CIDR格式，如: 192.168.1.0/24" />
        </el-form-item>
        <el-form-item label="强制MFA">
          <el-switch v-model="form.requireMfa" />
        </el-form-item>
        <el-form-item label="优先级">
          <el-input-number v-model="form.priority" :min="0" :max="100" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="savePolicy">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick } from 'vue'
import { policyApi, applicationApi } from '../api'
import { toast, dialog } from '../composables/useGlobal'

const policies = ref([])
const applications = ref([])
const dialogVisible = ref(false)
const formRef = ref(null)
const form = ref({})

const rules = {
  name: [
    { required: true, message: '请输入策略名称', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9_\u4e00-\u9fa5-]+$/, message: '只能包含字母、数字、中文、下划线和横线', trigger: 'blur' }
  ],
  appName: [{ required: true, message: '请选择应用', trigger: 'change' }]
}

const loadPolicies = async () => {
  const res = await policyApi.list()
  policies.value = res.data
}

const loadApplications = async () => {
  const res = await applicationApi.list()
  applications.value = res.data
}

const showDialog = (policy = {}) => {
  form.value = {
    ...policy,
    appName: policy.application?.name || '',
    allowedGroupsStr: policy.allowedGroups?.join(', ') || '',
    allowedCidrsStr: policy.allowedCidrs?.join(', ') || '',
    priority: policy.priority || 0,
    requireMfa: policy.requireMfa || false
  }
  dialogVisible.value = true
  nextTick(() => {
    formRef.value?.clearValidate()
  })
}

const savePolicy = async () => {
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
      appName: form.value.appName,
      allowedGroups: form.value.allowedGroupsStr?.split(',').map(s => s.trim()).filter(Boolean) || [],
      allowedCidrs: form.value.allowedCidrsStr?.split(',').map(s => s.trim()).filter(Boolean) || [],
      requireMfa: form.value.requireMfa || false,
      priority: form.value.priority || 0
    }
    if (form.value.id) {
      await policyApi.update(form.value.id, data)
    } else {
      await policyApi.create(data)
    }
    dialogVisible.value = false
    loadPolicies()
    toast.success('保存成功')
  } catch (error) {
    toast.error('保存失败: ' + (error.response?.data?.message || error.message || '未知错误'))
  }
}

const toggleStatus = async (policy) => {
  try {
    await policyApi.updateStatus(policy.id, policy.enabled)
    toast.success(policy.enabled ? '已启用' : '已禁用')
  } catch (error) {
    toast.error('操作失败')
  }
}

const deletePolicy = async (policy) => {
  const { confirmed } = await dialog.confirm(`确定要删除策略 "${policy.name}" 吗？`, '删除确认')
  if (confirmed) {
    try {
      await policyApi.delete(policy.id)
      loadPolicies()
      toast.success('删除成功')
    } catch (error) {
      toast.error('删除失败')
    }
  }
}

onMounted(() => {
  loadPolicies()
  loadApplications()
})
</script>
