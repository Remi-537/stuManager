<template>
  <el-card shadow="never">
    <div class="toolbar">
      <el-button @click="load">刷新</el-button>
      <span class="tip">菜单树数据来自 GET /api/system/menu/tree</span>
    </div>
    <el-tree v-if="tree.length" :data="tree" :props="{ label: 'menuName', children: 'children' }"
             default-expand-all :expand-on-click-node="false" class="menu-tree">
      <template #default="{ data }">
        <span class="node">
          <span class="name">{{ data.menuName }}</span>
          <el-tag size="small" :type="typeTag(data.menuType)">{{ typeText(data.menuType) }}</el-tag>
          <el-text v-if="data.path" type="info" size="small">{{ data.path }}</el-text>
          <el-text v-if="data.perms" type="warning" size="small">{{ data.perms }}</el-text>
        </span>
      </template>
    </el-tree>
    <el-empty v-else :description="loading ? '加载中...' : '暂无菜单数据'" />
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getMenuTree } from '../api/menu'

const tree = ref([])
const loading = ref(false)

const typeText = (t) => ({ D: '目录', C: '菜单', F: '按钮' }[t] || t)
const typeTag = (t) => ({ D: 'warning', C: 'success', F: 'info' }[t] || 'info')

async function load() {
  loading.value = true
  try {
    tree.value = await getMenuTree()
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.toolbar { margin-bottom: 12px; display: flex; align-items: center; gap: 8px; }
.tip { color: #909399; font-size: 12px; }
.menu-tree { max-height: calc(100vh - 220px); overflow: auto; }
.node { display: flex; align-items: center; gap: 8px; }
.name { font-weight: 500; }
</style>
