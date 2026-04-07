<template>
  <el-container class="layout" v-if="isLoggedIn">
    <el-aside width="200px">
      <div class="logo">ZeroTrust IAP</div>
      <el-menu :default-active="$route.path" router>
        <el-menu-item index="/dashboard">
          <span>安全态势</span>
        </el-menu-item>
        <el-menu-item index="/applications">
          <span>应用管理</span>
        </el-menu-item>
        <el-menu-item index="/policies">
          <span>策略配置</span>
        </el-menu-item>
        <el-menu-item index="/audit">
          <span>访问审计</span>
        </el-menu-item>
      </el-menu>
      <div class="logout" @click="handleLogout">退出登录</div>
    </el-aside>
    <el-main>
      <router-view />
    </el-main>
  </el-container>
  <router-view v-else />
  
  <!-- 全局组件 -->
  <GlobalToast ref="toastRef" />
  <GlobalDialog ref="dialogRef" />
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import GlobalToast from './components/GlobalToast.vue'
import GlobalDialog from './components/GlobalDialog.vue'
import { setToastRef, setDialogRef, toast, dialog } from './composables/useGlobal'

const route = useRoute()
const router = useRouter()

const toastRef = ref(null)
const dialogRef = ref(null)

onMounted(() => {
  setToastRef(toastRef.value)
  setDialogRef(dialogRef.value)
})

const isLoggedIn = computed(() => {
  return route.path !== '/login' && localStorage.getItem('admin_token')
})

const handleLogout = async () => {
  const { confirmed } = await dialog.confirm('确定要退出登录吗？', '退出确认')
  if (confirmed) {
    localStorage.removeItem('admin_token')
    toast.success('已退出登录')
    router.push('/login')
  }
}
</script>

<style>
body { margin: 0; }
.layout { height: 100vh; }
.el-aside { background: #304156; display: flex; flex-direction: column; }
.logo { color: #fff; font-size: 18px; font-weight: bold; padding: 20px; text-align: center; border-bottom: 1px solid #3d4a5a; }
.el-menu { border: none; background: #304156; flex: 1; }
.el-menu-item { color: #bfcbd9; }
.el-menu-item.is-active { background: #263445; color: #409eff; }
.logout { color: #bfcbd9; padding: 15px; text-align: center; cursor: pointer; border-top: 1px solid #3d4a5a; }
.logout:hover { color: #fff; }
</style>
