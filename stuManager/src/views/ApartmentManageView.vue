<script setup lang="ts">
/** 公寓管理：楼栋、楼层、房间、床位与入住学生的一体化视图。 */
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import AppButton from '@/components/AppButton.vue'
import AppActionMenu from '@/components/AppActionMenu.vue'
import AppCard from '@/components/AppCard.vue'
import AppEmptyState from '@/components/AppEmptyState.vue'
import AppErrorState from '@/components/AppErrorState.vue'
import AppIcon from '@/components/AppIcon.vue'
import AppInput from '@/components/AppInput.vue'
import PeopleHeader from '@/components/people/PeopleHeader.vue'
import '@/styles/people.css'
import AppSkeleton from '@/components/AppSkeleton.vue'
import {
  assignApartmentBed,
  createApartmentBuilding,
  createApartmentRoom,
  deleteApartmentBuilding,
  deleteApartmentRoom,
  downloadApartmentTemplate,
  exportApartmentAssignments,
  fetchApartmentBedOptions,
  fetchApartmentOverview,
  fetchApartmentStudentDetail,
  fetchApartmentStudentOptions,
  importApartmentAssignments,
  relocateApartmentStudent,
  unassignApartmentBed,
  updateApartmentBuilding,
  updateApartmentRoom,
  type ApartmentBed,
  type ApartmentBedOption,
  type ApartmentBuilding,
  type ApartmentOverview,
  type ApartmentImportResult,
  type ApartmentRoom,
  type ApartmentStudentOption,
  type ApartmentStudentDetail,
} from '@/api/endpoints/apartment'
import { useConfirm } from '@/composables/useConfirm'
import { useToast } from '@/composables/useToast'
import { useUserStore } from '@/stores/user'
import { formatDate } from '@/utils/format'

const userStore = useUserStore()
const router = useRouter()
const toast = useToast()
const confirm = useConfirm()
const canManage = computed(() => userStore.hasPerm('apartment:manage'))
const canAssign = computed(() => userStore.hasPerm('apartment:assign'))
const canViewLateReturn = computed(() => userStore.hasPerm('apartment:late:list'))
const viewMode = ref<'rooms' | 'statistics'>('rooms')
const importInput = ref<HTMLInputElement | null>(null)
const importing = ref(false)
const importReport = ref<ApartmentImportResult | null>(null)

const loading = ref(false)
const error = ref<Error | null>(null)
const overview = ref<ApartmentOverview | null>(null)
const selectedBuildingId = ref<number | undefined>()
const keyword = ref('')
const floorNo = ref('')
const occupancy = ref<'all' | 'vacant' | 'partial' | 'full'>('all')

const selectedBuilding = computed(() => overview.value?.selectedBuilding ?? null)
const availableBeds = computed(() =>
  Math.max(0, (overview.value?.totalBedCount ?? 0) - (overview.value?.totalOccupiedCount ?? 0)),
)
const occupancyRate = computed(() => {
  const total = overview.value?.totalBedCount ?? 0
  return total > 0 ? Math.round(((overview.value?.totalOccupiedCount ?? 0) / total) * 100) : 0
})

async function load(): Promise<void> {
  loading.value = true
  error.value = null
  try {
    overview.value = await fetchApartmentOverview({
      buildingId: selectedBuildingId.value,
      keyword: keyword.value.trim() || undefined,
      floorNo: floorNo.value ? Number(floorNo.value) : undefined,
      occupancy: occupancy.value,
    })
    selectedBuildingId.value = overview.value.selectedBuilding?.id
  } catch (caught) {
    error.value = caught instanceof Error ? caught : new Error('公寓数据加载失败')
  } finally {
    loading.value = false
  }
}

function selectBuilding(id: number): void {
  if (id === selectedBuildingId.value) return
  selectedBuildingId.value = id
  keyword.value = ''
  floorNo.value = ''
  occupancy.value = 'all'
  void load()
}

function applyFilter(): void {
  void load()
}

function resetFilter(): void {
  keyword.value = ''
  floorNo.value = ''
  occupancy.value = 'all'
  void load()
}

function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}

async function downloadTemplate(): Promise<void> {
  try {
    saveBlob(await downloadApartmentTemplate(), '床位安排入住模板.xlsx')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '模板下载失败')
  }
}

async function exportAssignments(): Promise<void> {
  try {
    saveBlob(await exportApartmentAssignments(selectedBuildingId.value), '床位安排.xlsx')
    toast.success('床位安排已导出')
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '导出失败')
  }
}

async function onImportSelected(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (!/\.xlsx?$/i.test(file.name)) {
    toast.warning('请选择 .xlsx 或 .xls 文件')
    return
  }
  importing.value = true
  try {
    importReport.value = await importApartmentAssignments(file)
    const message = `导入完成：成功 ${importReport.value.success} 条，失败 ${importReport.value.fail} 条`
    if (importReport.value.fail) toast.warning(message)
    else toast.success(message)
    await load()
  } catch (caught) {
    toast.error(caught instanceof Error ? caught.message : '导入失败')
  } finally {
    importing.value = false
  }
}

// ---------------------------------------------------------------------------
// 楼栋维护
// ---------------------------------------------------------------------------
const buildingDialog = ref<HTMLDialogElement | null>(null)
const editingBuildingId = ref<number | null>(null)
const savingBuilding = ref(false)
const buildingError = ref('')
const buildingForm = reactive({
  buildingCode: '', buildingName: '', genderLimit: '0', floorCount: '6',
  managerName: '', managerPhone: '', status: '0', sort: '0',
})

function openBuildingDialog(building?: ApartmentBuilding): void {
  editingBuildingId.value = building?.id ?? null
  Object.assign(buildingForm, building ? {
    buildingCode: building.buildingCode,
    buildingName: building.buildingName,
    genderLimit: String(building.genderLimit),
    floorCount: String(building.floorCount),
    managerName: building.managerName ?? '',
    managerPhone: building.managerPhone ?? '',
    status: String(building.status),
    sort: String(building.sort ?? 0),
  } : {
    buildingCode: '', buildingName: '', genderLimit: '0', floorCount: '6',
    managerName: '', managerPhone: '', status: '0', sort: '0',
  })
  buildingError.value = ''
  buildingDialog.value?.showModal()
}

async function saveBuilding(): Promise<void> {
  if (!buildingForm.buildingCode.trim() || !buildingForm.buildingName.trim()) {
    buildingError.value = '请填写楼栋编码和名称'
    return
  }
  savingBuilding.value = true
  buildingError.value = ''
  const payload = {
    buildingCode: buildingForm.buildingCode.trim(),
    buildingName: buildingForm.buildingName.trim(),
    genderLimit: Number(buildingForm.genderLimit),
    floorCount: Number(buildingForm.floorCount),
    managerName: buildingForm.managerName.trim(),
    managerPhone: buildingForm.managerPhone.trim(),
    status: Number(buildingForm.status),
    sort: Number(buildingForm.sort),
  }
  try {
    if (editingBuildingId.value) {
      await updateApartmentBuilding(editingBuildingId.value, payload)
      toast.success('楼栋信息已更新')
    } else {
      selectedBuildingId.value = await createApartmentBuilding(payload)
      toast.success('楼栋已新增')
    }
    buildingDialog.value?.close()
    await load()
  } catch (caught) {
    buildingError.value = caught instanceof Error ? caught.message : '保存失败'
  } finally {
    savingBuilding.value = false
  }
}

async function removeBuilding(): Promise<void> {
  const building = selectedBuilding.value
  if (!building) return
  const accepted = await confirm.ask({
    title: '删除楼栋',
    message: `确定删除“${building.buildingName}”吗？楼栋下存在房间时不能删除。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!accepted) return
  try {
    await deleteApartmentBuilding(building.id)
    selectedBuildingId.value = undefined
    toast.success('楼栋已删除')
    await load()
  } catch {
    // 统一请求层已展示后端错误。
  }
}

// ---------------------------------------------------------------------------
// 房间维护
// ---------------------------------------------------------------------------
const roomDialog = ref<HTMLDialogElement | null>(null)
const editingRoomId = ref<number | null>(null)
const savingRoom = ref(false)
const roomError = ref('')
const roomForm = reactive({
  roomNo: '', floorNo: '1', capacity: '4', roomType: '标准间', status: '0', remark: '',
})

function openRoomDialog(room?: ApartmentRoom): void {
  if (!selectedBuilding.value) return
  editingRoomId.value = room?.id ?? null
  Object.assign(roomForm, room ? {
    roomNo: room.roomNo,
    floorNo: String(room.floorNo),
    capacity: String(room.capacity),
    roomType: room.roomType,
    status: String(room.status),
    remark: room.remark ?? '',
  } : { roomNo: '', floorNo: '1', capacity: '4', roomType: '标准间', status: '0', remark: '' })
  roomError.value = ''
  roomDialog.value?.showModal()
}

async function saveRoom(): Promise<void> {
  const building = selectedBuilding.value
  if (!building || !roomForm.roomNo.trim()) {
    roomError.value = '请填写房间号'
    return
  }
  savingRoom.value = true
  roomError.value = ''
  const payload = {
    buildingId: building.id,
    roomNo: roomForm.roomNo.trim(),
    floorNo: Number(roomForm.floorNo),
    capacity: Number(roomForm.capacity),
    roomType: roomForm.roomType.trim(),
    status: Number(roomForm.status),
    remark: roomForm.remark.trim(),
  }
  try {
    if (editingRoomId.value) {
      await updateApartmentRoom(editingRoomId.value, payload)
      toast.success('房间信息已更新')
    } else {
      await createApartmentRoom(payload)
      toast.success('房间与床位已创建')
    }
    roomDialog.value?.close()
    await load()
  } catch (caught) {
    roomError.value = caught instanceof Error ? caught.message : '保存失败'
  } finally {
    savingRoom.value = false
  }
}

async function removeRoom(room: ApartmentRoom): Promise<void> {
  const accepted = await confirm.ask({
    title: '删除房间',
    message: `确定删除房间 ${room.roomNo} 吗？仍有学生入住时不能删除。`,
    confirmText: '删除',
    tone: 'danger',
  })
  if (!accepted) return
  try {
    await deleteApartmentRoom(room.id)
    toast.success('房间已删除')
    await load()
  } catch {
    // 统一请求层已展示后端错误。
  }
}

// ---------------------------------------------------------------------------
// 入住与退宿
// ---------------------------------------------------------------------------
const assignDialog = ref<HTMLDialogElement | null>(null)
const selectedBed = ref<ApartmentBed | null>(null)
const studentKeyword = ref('')
const studentOptions = ref<ApartmentStudentOption[]>([])
const selectedStudentId = ref('')
const loadingStudents = ref(false)
const assigning = ref(false)
const assignError = ref('')

async function openAssignDialog(bed: ApartmentBed): Promise<void> {
  selectedBed.value = bed
  studentKeyword.value = ''
  selectedStudentId.value = ''
  assignError.value = ''
  assignDialog.value?.showModal()
  await searchStudents()
}

async function searchStudents(): Promise<void> {
  loadingStudents.value = true
  try {
    studentOptions.value = await fetchApartmentStudentOptions(studentKeyword.value.trim() || undefined)
  } catch {
    studentOptions.value = []
  } finally {
    loadingStudents.value = false
  }
}

async function assignBed(): Promise<void> {
  if (!selectedBed.value || !selectedStudentId.value) {
    assignError.value = '请选择入住学生'
    return
  }
  assigning.value = true
  assignError.value = ''
  try {
    await assignApartmentBed(selectedBed.value.id, Number(selectedStudentId.value))
    toast.success('入住办理成功')
    assignDialog.value?.close()
    await load()
  } catch (caught) {
    assignError.value = caught instanceof Error ? caught.message : '入住办理失败'
  } finally {
    assigning.value = false
  }
}

async function unassignBed(bed: ApartmentBed): Promise<void> {
  if (!bed.resident) return
  const accepted = await confirm.ask({
    title: '办理退宿',
    message: `确定为“${bed.resident.studentName}”办理退宿并释放 ${bed.bedNo} 号床吗？`,
    confirmText: '确认退宿',
    tone: 'danger',
  })
  if (!accepted) return
  try {
    await unassignApartmentBed(bed.id)
    toast.success('退宿办理成功')
    await load()
  } catch {
    // 统一请求层已展示后端错误。
  }
}

// ---------------------------------------------------------------------------
// 学生详情、更换寝室与床位互换
// ---------------------------------------------------------------------------
const studentDialog = ref<HTMLDialogElement | null>(null)
const studentDetail = ref<ApartmentStudentDetail | null>(null)
const loadingStudentDetail = ref(false)
const relocateDialog = ref<HTMLDialogElement | null>(null)
const relocateKeyword = ref('')
const bedOptions = ref<ApartmentBedOption[]>([])
const selectedTargetBedId = ref('')
const loadingBedOptions = ref(false)
const relocating = ref(false)
const relocateError = ref('')

async function openStudentDetail(studentId: number): Promise<void> {
  loadingStudentDetail.value = true
  studentDetail.value = null
  studentDialog.value?.showModal()
  try {
    studentDetail.value = await fetchApartmentStudentDetail(studentId)
  } catch {
    studentDialog.value?.close()
  } finally {
    loadingStudentDetail.value = false
  }
}

async function openRelocateDialog(): Promise<void> {
  if (!studentDetail.value?.bedId) return
  relocateKeyword.value = ''
  selectedTargetBedId.value = ''
  relocateError.value = ''
  relocateDialog.value?.showModal()
  await searchBedOptions()
}

async function searchBedOptions(): Promise<void> {
  if (!studentDetail.value) return
  loadingBedOptions.value = true
  try {
    bedOptions.value = await fetchApartmentBedOptions(
      studentDetail.value.id,
      relocateKeyword.value.trim() || undefined,
    )
  } catch {
    bedOptions.value = []
  } finally {
    loadingBedOptions.value = false
  }
}

const selectedBedOption = computed(() =>
  bedOptions.value.find((item) => item.bedId === Number(selectedTargetBedId.value)) ?? null,
)

async function relocateStudent(): Promise<void> {
  if (!studentDetail.value || !selectedTargetBedId.value) {
    relocateError.value = '请选择目标床位'
    return
  }
  relocating.value = true
  relocateError.value = ''
  try {
    await relocateApartmentStudent(studentDetail.value.id, Number(selectedTargetBedId.value))
    toast.success(selectedBedOption.value?.occupiedStudentId ? '床位互换成功' : '寝室更换成功')
    relocateDialog.value?.close()
    studentDialog.value?.close()
    await load()
  } catch (caught) {
    relocateError.value = caught instanceof Error ? caught.message : '更换寝室失败'
  } finally {
    relocating.value = false
  }
}

function roomTone(room: ApartmentRoom): string {
  if (room.status === 1) return 'off'
  if (room.occupiedCount === 0) return 'vacant'
  if (room.occupiedCount >= room.capacity) return 'full'
  return 'partial'
}

onMounted(load)
</script>

<template>
  <div class="apartment-page people-page">
    <PeopleHeader current="apartment" :count="overview?.totalBuildingCount" count-label="栋楼宇" :loading="loading" title="公寓管理" description="按楼栋、楼层和房间统一管理床位与学生入住信息。">
      <template #actions>
        <div class="view-switch" aria-label="公寓管理视图">
          <button type="button" :class="{ 'is-active': viewMode === 'rooms' }" @click="viewMode = 'rooms'">床位管理</button>
          <button type="button" :class="{ 'is-active': viewMode === 'statistics' }" @click="viewMode = 'statistics'">统计信息</button>
        </div>
        <AppButton v-if="canViewLateReturn" icon="clock" variant="ghost" @click="router.push('/apartment/late-return')">晚归登记</AppButton>
        <AppActionMenu label="文件操作">
          <AppButton variant="ghost" @click="downloadTemplate">下载入住模板</AppButton>
          <AppButton v-if="canManage" variant="ghost" :loading="importing" @click="importInput?.click()">导入床位安排</AppButton>
          <AppButton variant="ghost" @click="exportAssignments">导出床位安排</AppButton>
        </AppActionMenu>
        <AppButton v-if="canManage && viewMode === 'rooms'" icon="plus" variant="primary" @click="openBuildingDialog()">新增楼栋</AppButton>
        <input ref="importInput" class="visually-hidden" type="file" accept=".xlsx,.xls" @change="onImportSelected">
      </template>
    </PeopleHeader>

    <aside class="people-guidance"><strong>入住与调宿</strong><span>按楼栋定位房间与床位；空床可安排入住，换宿前请核对是否需要与原住学生互换。导入逐行处理，失败行不影响已成功的行。</span></aside>
    <div v-if="viewMode === 'rooms' && overview" class="people-metrics" aria-label="公寓实时数据概览">
      <article><small>楼栋总数</small><strong>{{ overview.totalBuildingCount }} 栋</strong></article>
      <article><small>房间总数</small><strong>{{ overview.totalRoomCount }} 间</strong></article>
      <article><small>空余床位</small><strong>{{ availableBeds }} 个</strong></article>
      <article><small>总体入住率</small><strong>{{ occupancyRate }}%</strong><div class="people-meter" role="img" :aria-label="'总体入住率 ' + occupancyRate + '%'"><span :style="{ width: occupancyRate + '%' }" /></div></article>
    </div>

    <section v-if="importReport" class="import-report" aria-live="polite">
      <div><strong>{{ importReport.fail ? '导入部分完成' : '最近一次导入' }}</strong><span>共 {{ importReport.total }} 条，成功 {{ importReport.success }} 条，失败 {{ importReport.fail }} 条</span><small>导入逐行处理；合法行遇到不存在的楼栋、房间或床位时会自动创建。失败 {{ importReport.fail }} 条不会撤销已成功的行。</small></div>
      <button type="button" aria-label="关闭导入结果" @click="importReport = null">×</button>
      <ul v-if="importReport.errors.length"><li v-for="item in importReport.errors.slice(0, 8)" :key="`${item.rowNum}-${item.studentNo}`">第 {{ item.rowNum }} 行 · {{ item.studentNo || '无学工号' }}：{{ item.reason }}</li></ul>
    </section>

    <section v-if="viewMode === 'statistics'" class="statistics-view" aria-labelledby="statistics-title">
      <div class="statistics-view__head"><div><h2 id="statistics-title">公寓统计</h2><p>汇总全部楼栋的房间、床位与入住率。</p></div><span>实时数据</span></div>
      <div class="overview-stats" aria-label="公寓数据概览">
        <AppCard compact><span>楼栋</span><strong>{{ overview?.totalBuildingCount ?? 0 }}</strong><small>栋</small></AppCard>
        <AppCard compact><span>房间</span><strong>{{ overview?.totalRoomCount ?? 0 }}</strong><small>间</small></AppCard>
        <AppCard compact><span>空余床位</span><strong>{{ availableBeds }}</strong><small>个</small></AppCard>
        <AppCard compact><span>入住率</span><strong>{{ occupancyRate }}</strong><small>%</small></AppCard>
      </div>
      <AppCard divided>
        <template #title>楼栋入住对比</template>
        <template #description>按入住率从各楼栋的实时床位数据汇总</template>
        <AppEmptyState v-if="!overview?.buildings.length" compact icon="apartment" title="暂无统计数据" description="新增楼栋和房间后即可查看统计。" />
        <ul v-else class="building-stat-list">
          <li v-for="building in overview?.buildings ?? []" :key="building.id">
            <div class="building-stat-list__name"><span class="building-item__mark"><AppIcon name="apartment" :size="18" /></span><div><strong>{{ building.buildingName }}</strong><small>{{ building.genderLimitText }} · {{ building.roomCount }} 间房</small></div></div>
            <div class="building-stat-list__bar"><span :style="{ width: `${building.bedCount ? building.occupiedCount / building.bedCount * 100 : 0}%` }" /></div>
            <div class="building-stat-list__value"><strong>{{ building.bedCount ? Math.round(building.occupiedCount / building.bedCount * 100) : 0 }}%</strong><small>{{ building.occupiedCount }}/{{ building.bedCount }} 人</small></div>
          </li>
        </ul>
      </AppCard>
    </section>

    <div v-else class="apartment-workspace">
      <AppCard class="building-panel" compact>
        <div class="building-panel__head">
          <div><h2>楼栋</h2><p>{{ overview?.buildings.length ?? 0 }} 栋公寓</p></div>
          <AppIcon name="apartment" :size="22" />
        </div>
        <div v-if="loading && !overview" class="building-panel__loading"><AppSkeleton :lines="6" height="2.5rem" /></div>
        <ul v-else class="building-list">
          <li v-for="building in overview?.buildings ?? []" :key="building.id">
            <button
              type="button"
              class="building-item"
              :class="{ 'is-active': building.id === selectedBuilding?.id }"
              :aria-pressed="building.id === selectedBuilding?.id"
              @click="selectBuilding(building.id)"
            >
              <span class="building-item__mark"><AppIcon name="apartment" :size="18" /></span>
              <span class="building-item__text"><strong>{{ building.buildingName }}</strong><small>{{ building.genderLimitText }} · {{ building.occupiedCount }}/{{ building.bedCount }} 人</small></span>
              <AppIcon name="chevronRight" :size="16" />
            </button>
          </li>
        </ul>
        <AppEmptyState v-if="!loading && !overview?.buildings.length" compact icon="apartment" title="暂无楼栋" description="新增楼栋后即可创建房间和床位。" />
      </AppCard>

      <main class="apartment-content" :aria-busy="loading">
        <AppErrorState v-if="error" :error="error" title="公寓数据加载失败" @retry="load" />
        <AppSkeleton v-else-if="loading && !overview" :lines="6" height="5rem" />
        <template v-else-if="selectedBuilding">
          <AppCard class="building-summary" compact>
            <div class="building-summary__main">
              <span class="building-summary__icon"><AppIcon name="apartment" :size="24" /></span>
              <div><div class="building-summary__title"><h2>{{ selectedBuilding.buildingName }}</h2><span :class="selectedBuilding.status === 0 ? 'tag tag--success' : 'tag'">{{ selectedBuilding.statusText }}</span></div><p>{{ selectedBuilding.buildingCode }} · {{ selectedBuilding.genderLimitText }} · {{ selectedBuilding.floorCount }} 层</p></div>
            </div>
            <dl class="building-summary__facts">
              <div><dt>房间</dt><dd>{{ selectedBuilding.roomCount }} 间</dd></div>
              <div><dt>床位</dt><dd>{{ selectedBuilding.occupiedCount }}/{{ selectedBuilding.bedCount }}</dd></div>
              <div><dt>楼管</dt><dd>{{ selectedBuilding.managerName || '未设置' }}</dd></div>
            </dl>
            <div v-if="canManage" class="building-summary__actions"><AppButton size="s" :disabled="loading" @click="openBuildingDialog(selectedBuilding)">编辑楼栋</AppButton><AppButton size="s" variant="danger" :disabled="loading" @click="removeBuilding">删除</AppButton></div>
          </AppCard>

          <AppCard class="room-toolbar" compact>
            <form class="room-toolbar__form filter-bar" role="search" :inert="loading" @submit.prevent="applyFilter">
              <AppInput v-model="keyword" label="搜索房间" label-hidden type="search" icon="search" placeholder="房间号或房型" />
              <label class="select-field"><span>楼层</span><select v-model="floorNo"><option value="">全部楼层</option><option v-for="floor in selectedBuilding.floorCount" :key="floor" :value="String(floor)">{{ floor }} 层</option></select></label>
              <label class="select-field"><span>入住状态</span><select v-model="occupancy"><option value="all">全部状态</option><option value="vacant">空房</option><option value="partial">有空床</option><option value="full">已住满</option></select></label>
              <div class="room-toolbar__actions"><AppButton type="submit" variant="primary">筛选</AppButton><AppButton @click="resetFilter">重置</AppButton><AppButton v-if="canManage" icon="plus" @click="openRoomDialog()">新增房间</AppButton></div>
            </form>
          </AppCard>

          <AppEmptyState v-if="!overview?.floors.length" icon="inbox" title="没有匹配的房间" description="可以调整筛选条件，或在当前楼栋新增房间。" />
          <section v-for="floor in overview?.floors ?? []" v-else :key="floor.floorNo" class="floor-section" :inert="loading">
            <header class="floor-section__head">
              <div class="floor-section__number"><span>{{ floor.floorNo }}</span><small>F</small></div>
              <div><h2>{{ floor.floorNo }} 层</h2><p>{{ floor.roomCount }} 间房 · {{ floor.occupiedCount }}/{{ floor.bedCount }} 个床位已入住</p></div>
              <div class="floor-section__line" />
            </header>
            <div class="room-grid">
              <article v-for="room in floor.rooms" :key="room.id" class="room-card" :class="`room-card--${roomTone(room)}`">
                <header class="room-card__head">
                  <div><h3>{{ room.roomNo }}</h3><p>{{ room.roomType }}</p></div>
                  <div class="room-card__meta"><span>{{ room.occupiedCount }}/{{ room.capacity }}</span><small>已入住</small></div>
                </header>
                <div class="room-card__progress" aria-hidden="true"><span :style="{ width: `${room.capacity ? room.occupiedCount / room.capacity * 100 : 0}%` }" /></div>
                <ul class="bed-list">
                  <li v-for="bed in room.beds" :key="bed.id" class="bed-item" :class="{ 'bed-item--occupied': bed.resident, 'bed-item--disabled': bed.status === 1 }">
                    <span class="bed-item__number">{{ bed.bedNo }}号床</span>
                    <template v-if="bed.resident"><button type="button" class="bed-item__student" @click="openStudentDetail(bed.resident.studentId)"><strong>{{ bed.resident.studentName }}</strong><small>{{ bed.resident.studentNo }} · {{ bed.resident.className || '未分班' }}</small></button><button v-if="canAssign" type="button" class="bed-item__action" @click="unassignBed(bed)">退宿</button></template>
                    <template v-else><span class="bed-item__empty">{{ bed.status === 1 ? '已停用' : '空闲' }}</span><button v-if="canAssign && bed.status === 0 && room.status === 0 && selectedBuilding.status === 0" type="button" class="bed-item__action" @click="openAssignDialog(bed)">安排</button></template>
                  </li>
                </ul>
                <footer v-if="canManage" class="room-card__actions"><AppButton size="s" variant="ghost" @click="openRoomDialog(room)">编辑</AppButton><AppButton size="s" variant="ghost" @click="removeRoom(room)">删除</AppButton></footer>
              </article>
            </div>
          </section>
        </template>
      </main>
    </div>

    <dialog ref="buildingDialog" class="manage-dialog">
      <form class="manage-dialog__shell" @submit.prevent="saveBuilding">
        <header><div><h2>{{ editingBuildingId ? '编辑楼栋' : '新增楼栋' }}</h2><p>配置楼栋基本信息与入住限制。</p></div><button type="button" aria-label="关闭" @click="buildingDialog?.close()">×</button></header>
        <div class="manage-dialog__body"><p v-if="buildingError" class="form-error" role="alert">{{ buildingError }}</p><div class="form-grid"><AppInput v-model="buildingForm.buildingCode" label="楼栋编码" required :disabled="!!editingBuildingId" :maxlength="20" /><AppInput v-model="buildingForm.buildingName" label="楼栋名称" required :maxlength="50" /><label class="select-field"><span>入住性别</span><select v-model="buildingForm.genderLimit"><option value="0">不限性别</option><option value="1">男生公寓</option><option value="2">女生公寓</option></select></label><label class="select-field"><span>楼层数</span><select v-model="buildingForm.floorCount"><option v-for="floor in 30" :key="floor" :value="String(floor)">{{ floor }} 层</option></select></label><AppInput v-model="buildingForm.managerName" label="楼管姓名" :maxlength="50" /><AppInput v-model="buildingForm.managerPhone" label="楼管电话" type="tel" :maxlength="20" /><label class="select-field"><span>状态</span><select v-model="buildingForm.status"><option value="0">正常</option><option value="1">停用</option></select></label><AppInput v-model="buildingForm.sort" label="显示排序" inputmode="numeric" /></div></div>
        <footer><AppButton @click="buildingDialog?.close()">取消</AppButton><AppButton type="submit" variant="primary" :loading="savingBuilding">保存</AppButton></footer>
      </form>
    </dialog>

    <dialog ref="roomDialog" class="manage-dialog">
      <form class="manage-dialog__shell" @submit.prevent="saveRoom">
        <header><div><h2>{{ editingRoomId ? '编辑房间' : '新增房间' }}</h2><p>新增房间后会自动生成对应数量的床位。</p></div><button type="button" aria-label="关闭" @click="roomDialog?.close()">×</button></header>
        <div class="manage-dialog__body"><p v-if="roomError" class="form-error" role="alert">{{ roomError }}</p><div class="form-grid"><AppInput v-model="roomForm.roomNo" label="房间号" required :maxlength="20" /><label class="select-field"><span>楼层</span><select v-model="roomForm.floorNo"><option v-for="floor in selectedBuilding?.floorCount ?? 1" :key="floor" :value="String(floor)">{{ floor }} 层</option></select></label><label class="select-field"><span>床位数</span><select v-model="roomForm.capacity" :disabled="!!editingRoomId"><option v-for="count in 12" :key="count" :value="String(count)">{{ count }} 个床位</option></select></label><AppInput v-model="roomForm.roomType" label="房间类型" required :maxlength="30" /><label class="select-field"><span>状态</span><select v-model="roomForm.status"><option value="0">正常</option><option value="1">停用</option></select></label><AppInput v-model="roomForm.remark" label="备注" :maxlength="200" /></div></div>
        <footer><AppButton @click="roomDialog?.close()">取消</AppButton><AppButton type="submit" variant="primary" :loading="savingRoom">保存</AppButton></footer>
      </form>
    </dialog>

    <dialog ref="assignDialog" class="manage-dialog manage-dialog--small">
      <form class="manage-dialog__shell" @submit.prevent="assignBed">
        <header><div><h2>办理入住</h2><p>{{ selectedBuilding?.buildingName }} · {{ selectedBed?.bedNo }}号床</p></div><button type="button" aria-label="关闭" @click="assignDialog?.close()">×</button></header>
        <div class="manage-dialog__body"><p v-if="assignError" class="form-error" role="alert">{{ assignError }}</p><div class="student-search"><AppInput v-model="studentKeyword" label="查找学生" type="search" icon="search" placeholder="输入姓名或学号" @enter="searchStudents" /><AppButton :loading="loadingStudents" @click="searchStudents">查找</AppButton></div><label class="select-field student-select"><span>选择学生</span><select v-model="selectedStudentId" size="6"><option v-for="student in studentOptions" :key="student.id" :value="String(student.id)">{{ student.name }} · {{ student.studentNo }} · {{ student.className || '未分班' }}</option></select></label><p v-if="!loadingStudents && !studentOptions.length" class="student-empty">未找到尚未分配床位的在读学生</p></div>
        <footer><AppButton @click="assignDialog?.close()">取消</AppButton><AppButton type="submit" variant="primary" :loading="assigning">确认入住</AppButton></footer>
      </form>
    </dialog>

    <dialog ref="studentDialog" class="manage-dialog manage-dialog--student">
      <div class="manage-dialog__shell">
        <header><div><h2>学生基本信息</h2><p>查看学籍与当前住宿信息。</p></div><button type="button" aria-label="关闭" @click="studentDialog?.close()">×</button></header>
        <div class="manage-dialog__body">
          <AppSkeleton v-if="loadingStudentDetail" :lines="6" height="2.5rem" />
          <template v-else-if="studentDetail">
            <div class="student-profile__hero"><span>{{ studentDetail.name.slice(0, 1) }}</span><div><h3>{{ studentDetail.name }}</h3><p>{{ studentDetail.studentNo }} · {{ studentDetail.statusText }}</p></div></div>
            <dl class="student-profile__grid">
              <div><dt>性别</dt><dd>{{ studentDetail.genderText }}</dd></div>
              <div><dt>出生日期</dt><dd>{{ formatDate(studentDetail.birthDate) }}</dd></div>
              <div><dt>学院</dt><dd>{{ studentDetail.collegeName || '—' }}</dd></div>
              <div><dt>专业</dt><dd>{{ studentDetail.majorName || '—' }}</dd></div>
              <div><dt>班级</dt><dd>{{ studentDetail.className || '未分班' }}</dd></div>
              <div><dt>入学年份</dt><dd>{{ studentDetail.enrollYear || '—' }}</dd></div>
              <div><dt>联系电话</dt><dd>{{ studentDetail.phone || '—' }}</dd></div>
              <div><dt>籍贯</dt><dd>{{ studentDetail.nativePlace || '—' }}</dd></div>
            </dl>
            <section class="student-profile__housing"><div><span class="student-profile__housing-icon"><AppIcon name="apartment" :size="20" /></span><div><small>当前寝室</small><strong v-if="studentDetail.bedId">{{ studentDetail.buildingName }} · {{ studentDetail.roomNo }} · {{ studentDetail.bedNo }}号床</strong><strong v-else>暂未安排床位</strong></div></div><AppButton v-if="canAssign && studentDetail.bedId" variant="primary" @click="openRelocateDialog">更换寝室</AppButton></section>
          </template>
        </div>
        <footer><AppButton @click="studentDialog?.close()">关闭</AppButton></footer>
      </div>
    </dialog>

    <dialog ref="relocateDialog" class="manage-dialog manage-dialog--small">
      <form class="manage-dialog__shell" @submit.prevent="relocateStudent">
        <header><div><h2>更换寝室</h2><p>选择空床位直接更换；选择已入住床位则与对方互换。</p></div><button type="button" aria-label="关闭" @click="relocateDialog?.close()">×</button></header>
        <div class="manage-dialog__body">
          <p v-if="relocateError" class="form-error" role="alert">{{ relocateError }}</p>
          <div class="student-search"><AppInput v-model="relocateKeyword" label="查找目标床位" type="search" icon="search" placeholder="楼栋、房间、姓名或学号" @enter="searchBedOptions" /><AppButton :loading="loadingBedOptions" @click="searchBedOptions">查找</AppButton></div>
          <label class="select-field relocate-select"><span>目标床位</span><select v-model="selectedTargetBedId" size="7"><option v-for="bed in bedOptions" :key="bed.bedId" :value="String(bed.bedId)">{{ bed.buildingName }} · {{ bed.roomNo }} · {{ bed.bedNo }}号床 — {{ bed.occupiedStudentId ? `与 ${bed.occupiedStudentName}（${bed.occupiedStudentNo}）互换` : '空床位' }}</option></select></label>
          <p v-if="!loadingBedOptions && !bedOptions.length" class="student-empty">没有符合性别与状态要求的目标床位</p>
          <p v-if="selectedBedOption" class="relocate-hint" :class="{ 'relocate-hint--swap': selectedBedOption.occupiedStudentId }">{{ selectedBedOption.occupiedStudentId ? `确认后，${studentDetail?.name} 将与 ${selectedBedOption.occupiedStudentName} 互换床位。` : `确认后，${studentDetail?.name} 将搬入该空床位，原床位自动释放。` }}</p>
        </div>
        <footer><AppButton @click="relocateDialog?.close()">取消</AppButton><AppButton type="submit" variant="primary" :loading="relocating">{{ selectedBedOption?.occupiedStudentId ? '确认互换' : '确认更换' }}</AppButton></footer>
      </form>
    </dialog>
  </div>
</template>

<style scoped>
.apartment-page { max-width: 1600px; }
.view-switch { display: inline-flex; padding: 2px; background: var(--color-bg-sunken); border-radius: var(--radius-s); }
.view-switch button { min-height: 36px; padding: var(--space-2) var(--space-3); color: var(--color-text-secondary); font-size: var(--font-size-s); border-radius: calc(var(--radius-s) - 2px); }
.view-switch button.is-active { color: var(--color-brand); font-weight: var(--font-weight-semibold); background: var(--color-bg-surface); box-shadow: var(--elevation-1); }
.import-report { position: relative; margin-bottom: var(--space-5); padding: var(--space-4); color: var(--color-success-text); background: var(--color-success-weak); border: 1px solid var(--color-success-border); border-radius: var(--radius-m); }
.import-report > div { display: flex; align-items: baseline; gap: var(--space-3); flex-wrap: wrap; }
.import-report > div small { color: var(--color-text-secondary); }
.import-report > button { position: absolute; top: var(--space-2); right: var(--space-3); color: inherit; background: transparent; border: 0; font-size: var(--font-size-xl); }
.import-report ul { margin: var(--space-2) 0 0; padding-left: var(--space-5); color: var(--color-danger-text); font-size: var(--font-size-s); }
.statistics-view__head { display: flex; align-items: flex-end; justify-content: space-between; gap: var(--space-4); margin-bottom: var(--space-4); }
.statistics-view__head h2, .statistics-view__head p { margin: 0; }
.statistics-view__head p { margin-top: var(--space-1); color: var(--color-text-tertiary); font-size: var(--font-size-s); }
.statistics-view__head > span { padding: var(--space-1) var(--space-3); color: var(--color-success-text); font-size: var(--font-size-xs); background: var(--color-success-weak); border: 1px solid var(--color-success-border); border-radius: var(--radius-pill); }
.overview-stats { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: var(--space-4); margin-bottom: var(--space-5); }
.overview-stats :deep(.card__body) { display: grid; grid-template-columns: 1fr auto auto; align-items: baseline; gap: var(--space-1); border-top: 3px solid var(--color-brand); }
.overview-stats span { color: var(--color-text-secondary); font-size: var(--font-size-s); }
.overview-stats strong { color: var(--color-text-primary); font-size: var(--font-size-3xl); font-variant-numeric: tabular-nums; }
.overview-stats small { color: var(--color-text-tertiary); }
.building-stat-list { display: flex; flex-direction: column; gap: var(--space-3); margin: 0; padding: 0; list-style: none; }
.building-stat-list li { display: grid; grid-template-columns: minmax(12rem, 1fr) minmax(10rem, 2fr) 6rem; align-items: center; gap: var(--space-4); padding: var(--space-3); background: var(--color-bg-canvas); border-radius: var(--radius-s); }
.building-stat-list__name { display: flex; align-items: center; gap: var(--space-3); min-width: 0; }
.building-stat-list__name strong, .building-stat-list__name small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.building-stat-list__name small, .building-stat-list__value small { color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.building-stat-list__bar { height: 8px; overflow: hidden; background: var(--color-bg-sunken); border-radius: var(--radius-pill); }
.building-stat-list__bar span { display: block; height: 100%; background: var(--color-brand); border-radius: inherit; }
.building-stat-list__value { text-align: right; font-variant-numeric: tabular-nums; }
.building-stat-list__value strong, .building-stat-list__value small { display: block; }
.apartment-workspace { display: grid; grid-template-columns: 15rem minmax(0, 1fr); gap: var(--space-5); align-items: start; }
.building-panel { position: sticky; top: 0; max-height: calc(100dvh - var(--topbar-height) - var(--space-8)); overflow-y: auto; }
.building-panel__head { display: flex; align-items: center; justify-content: space-between; gap: var(--space-3); padding: var(--space-2); color: var(--color-brand); }
.building-panel__head h2, .building-panel__head p { margin: 0; }
.building-panel__head h2 { color: var(--color-text-primary); font-size: var(--font-size-l); }
.building-panel__head p { margin-top: 2px; color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.building-panel__loading { margin-top: var(--space-3); }
.building-list { display: flex; flex-direction: column; gap: var(--space-1); margin: var(--space-3) 0 0; padding: 0; list-style: none; }
.building-item { display: flex; align-items: center; gap: var(--space-2); width: 100%; min-height: 54px; padding: var(--space-2); color: var(--color-text-secondary); text-align: left; border-radius: var(--radius-s); transition: background-color var(--duration-instant) var(--curve-standard), color var(--duration-instant) var(--curve-standard); }
.building-item__mark { display: flex; align-items: center; justify-content: center; width: 34px; height: 34px; flex: none; background: var(--color-bg-sunken); border-radius: var(--radius-s); }
.building-item__text { flex: 1 1 auto; min-width: 0; }
.building-item__text strong, .building-item__text small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.building-item__text strong { color: var(--color-text-primary); font-size: var(--font-size-s); }
.building-item__text small { margin-top: 2px; font-size: var(--font-size-xs); }
.building-item.is-active { color: var(--color-brand); background: var(--color-bg-selected); }
.building-item.is-active .building-item__mark { background: var(--color-brand); color: var(--color-text-inverse); }
@media (hover: hover) { .building-item:hover:not(.is-active) { background: var(--color-bg-hover); } }
.apartment-content { min-width: 0; }
.building-summary { margin-bottom: var(--space-4); }
.building-summary :deep(.card__body) { display: flex; align-items: center; gap: var(--space-5); flex-wrap: wrap; }
.building-summary__main { display: flex; align-items: center; gap: var(--space-3); flex: 1 1 18rem; }
.building-summary__icon { display: flex; align-items: center; justify-content: center; width: 48px; height: 48px; flex: none; color: var(--color-brand); background: var(--color-brand-weak); border-radius: var(--radius-m); }
.building-summary__title { display: flex; align-items: center; gap: var(--space-2); flex-wrap: wrap; }
.building-summary h2, .building-summary p { margin: 0; }
.building-summary h2 { font-size: var(--font-size-xl); }
.building-summary p { margin-top: var(--space-1); color: var(--color-text-tertiary); font-size: var(--font-size-s); }
.building-summary__facts { display: flex; gap: var(--space-5); margin: 0; }
.building-summary__facts div { min-width: 5rem; }
.building-summary__facts dt { color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.building-summary__facts dd { margin: var(--space-1) 0 0; font-weight: var(--font-weight-semibold); }
.building-summary__actions { display: flex; gap: var(--space-2); margin-left: auto; }
.tag { display: inline-flex; padding: 2px var(--space-2); color: var(--color-text-tertiary); font-size: var(--font-size-xs); background: var(--color-bg-sunken); border-radius: var(--radius-pill); }
.tag--success { color: var(--color-success-text); background: var(--color-success-weak); }
.room-toolbar { margin-bottom: var(--space-5); }
.room-toolbar__form { display: grid; grid-template-columns: minmax(12rem, 2fr) minmax(8rem, 1fr) minmax(9rem, 1fr) auto; gap: var(--space-3); align-items: end; }
.room-toolbar__actions { display: flex; gap: var(--space-2); }
.select-field { display: flex; flex-direction: column; gap: var(--space-2); min-width: 0; color: var(--color-text-secondary); font-size: var(--font-size-s); font-weight: var(--font-weight-medium); }
.select-field select { min-height: 40px; padding: var(--space-2) var(--space-3); color: var(--color-text-primary); background: var(--color-bg-surface); border: 1px solid var(--color-border-control); border-radius: var(--radius-s); }
.floor-section + .floor-section { margin-top: var(--space-7); }
.floor-section__head { display: flex; align-items: center; gap: var(--space-3); margin-bottom: var(--space-3); }
.floor-section__number { display: flex; align-items: baseline; justify-content: center; width: 48px; height: 48px; padding-top: var(--space-2); color: var(--color-text-inverse); background: var(--color-brand); border-radius: var(--radius-m); }
.floor-section__number span { font-size: var(--font-size-xl); font-weight: var(--font-weight-semibold); }
.floor-section__number small { font-size: var(--font-size-xs); }
.floor-section__head h2, .floor-section__head p { margin: 0; }
.floor-section__head h2 { font-size: var(--font-size-l); }
.floor-section__head p { margin-top: 2px; color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.floor-section__line { height: 1px; flex: 1 1 auto; background: var(--color-border-subtle); }
.room-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 19rem), 1fr)); gap: var(--space-4); }
.room-card { min-width: 0; overflow: hidden; background: var(--color-bg-surface); border: 1px solid var(--color-border-subtle); border-top: 3px solid var(--color-success); border-radius: var(--radius-m); box-shadow: var(--elevation-1); }
.room-card--partial { border-top-color: var(--color-warning); }
.room-card--full { border-top-color: var(--color-brand); }
.room-card--off { border-top-color: var(--color-border-control); }
.room-card__head { display: flex; align-items: flex-start; justify-content: space-between; gap: var(--space-3); padding: var(--space-4); }
.room-card__head h3, .room-card__head p { margin: 0; }
.room-card__head h3 { font-size: var(--font-size-xl); }
.room-card__head p { margin-top: 2px; color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.room-card__meta { text-align: right; }
.room-card__meta span, .room-card__meta small { display: block; }
.room-card__meta span { font-weight: var(--font-weight-semibold); font-variant-numeric: tabular-nums; }
.room-card__meta small { color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.room-card__progress { height: 3px; margin: 0 var(--space-4); overflow: hidden; background: var(--color-bg-sunken); border-radius: var(--radius-pill); }
.room-card__progress span { display: block; height: 100%; background: var(--color-brand); border-radius: inherit; }
.bed-list { display: flex; flex-direction: column; gap: var(--space-1); margin: 0; padding: var(--space-3) var(--space-4); list-style: none; }
.bed-item { display: flex; align-items: center; gap: var(--space-2); min-height: 44px; padding: var(--space-2); background: var(--color-bg-canvas); border: 1px solid transparent; border-radius: var(--radius-s); }
.bed-item--occupied { background: var(--color-brand-weak); border-color: var(--color-bg-selected); }
.bed-item--disabled { color: var(--color-text-disabled); background: var(--color-bg-sunken); }
.bed-item__number { width: 3.5rem; flex: none; color: var(--color-text-secondary); font-size: var(--font-size-xs); }
.bed-item__student { flex: 1 1 auto; min-width: 0; padding: 0; color: var(--color-text-primary); text-align: left; background: transparent; border-radius: var(--radius-xs); }
.bed-item__student strong, .bed-item__student small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.bed-item__student strong { font-size: var(--font-size-s); }
.bed-item__student small { color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
@media (hover: hover) { .bed-item__student:hover strong { color: var(--color-brand); text-decoration: underline; } }
.bed-item__empty { flex: 1 1 auto; color: var(--color-success-text); font-size: var(--font-size-s); }
.bed-item__action { flex: none; padding: var(--space-1) var(--space-2); color: var(--color-brand); font-size: var(--font-size-xs); background: transparent; border-radius: var(--radius-xs); }
@media (hover: hover) { .bed-item__action:hover { background: var(--color-bg-hover); } }
.room-card__actions { display: flex; justify-content: flex-end; gap: var(--space-1); padding: var(--space-2) var(--space-3); border-top: 1px solid var(--color-border-subtle); }
.manage-dialog { width: min(44rem, calc(100vw - var(--space-6))); max-height: calc(100dvh - var(--space-6)); padding: 0; color: var(--color-text-primary); background: var(--color-bg-surface); border: 1px solid var(--color-border-subtle); border-radius: var(--radius-l); box-shadow: var(--elevation-3); }
.manage-dialog--small { width: min(34rem, calc(100vw - var(--space-6))); }
.manage-dialog::backdrop { background: var(--color-bg-overlay); }
.manage-dialog__shell { display: flex; flex-direction: column; max-height: inherit; }
.manage-dialog header, .manage-dialog footer { display: flex; align-items: center; justify-content: space-between; gap: var(--space-4); padding: var(--space-4) var(--space-5); border-bottom: 1px solid var(--color-border-subtle); }
.manage-dialog header h2, .manage-dialog header p { margin: 0; }
.manage-dialog header p { margin-top: var(--space-1); color: var(--color-text-tertiary); font-size: var(--font-size-s); }
.manage-dialog header > button { color: var(--color-text-secondary); background: transparent; border: 0; font-size: var(--font-size-2xl); }
.manage-dialog__body { overflow-y: auto; padding: var(--space-5); }
.manage-dialog footer { justify-content: flex-end; border-top: 1px solid var(--color-border-subtle); border-bottom: 0; }
.form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--space-4); }
.form-error { margin: 0 0 var(--space-4); padding: var(--space-3); color: var(--color-danger-text); background: var(--color-danger-weak); border-radius: var(--radius-s); }
.student-search { display: grid; grid-template-columns: 1fr auto; gap: var(--space-2); align-items: end; margin-bottom: var(--space-4); }
.student-select select { min-height: 11rem; }
.student-empty { margin: var(--space-3) 0 0; color: var(--color-text-tertiary); font-size: var(--font-size-s); text-align: center; }
.student-profile__hero { display: flex; align-items: center; gap: var(--space-3); margin-bottom: var(--space-5); }
.student-profile__hero > span { display: flex; align-items: center; justify-content: center; width: 52px; height: 52px; flex: none; color: var(--color-text-inverse); font-size: var(--font-size-xl); font-weight: var(--font-weight-semibold); background: var(--color-brand); border-radius: var(--radius-pill); }
.student-profile__hero h3, .student-profile__hero p { margin: 0; }
.student-profile__hero p { margin-top: var(--space-1); color: var(--color-text-tertiary); font-size: var(--font-size-s); }
.student-profile__grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--space-3); margin: 0; }
.student-profile__grid div { padding: var(--space-3); background: var(--color-bg-canvas); border-radius: var(--radius-s); }
.student-profile__grid dt { color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.student-profile__grid dd { margin: var(--space-1) 0 0; font-weight: var(--font-weight-medium); }
.student-profile__housing { display: flex; align-items: center; justify-content: space-between; gap: var(--space-4); margin-top: var(--space-5); padding: var(--space-4); background: var(--color-brand-weak); border: 1px solid var(--color-bg-selected); border-radius: var(--radius-m); }
.student-profile__housing > div { display: flex; align-items: center; gap: var(--space-3); min-width: 0; }
.student-profile__housing-icon { display: flex; align-items: center; justify-content: center; width: 40px; height: 40px; flex: none; color: var(--color-brand); background: var(--color-bg-surface); border-radius: var(--radius-s); }
.student-profile__housing small, .student-profile__housing strong { display: block; }
.student-profile__housing small { color: var(--color-text-tertiary); font-size: var(--font-size-xs); }
.relocate-select select { min-height: 13rem; }
.relocate-hint { margin: var(--space-3) 0 0; padding: var(--space-3); color: var(--color-success-text); font-size: var(--font-size-s); background: var(--color-success-weak); border-radius: var(--radius-s); }
.relocate-hint--swap { color: var(--color-warning-text); background: var(--color-warning-weak); }
@media (max-width: 1100px) { .apartment-workspace { grid-template-columns: 1fr; } .building-panel { position: static; max-height: none; } .building-list { display: grid; grid-template-columns: repeat(auto-fit, minmax(13rem, 1fr)); } .room-toolbar__form { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 767px) { .overview-stats { grid-template-columns: repeat(2, minmax(0, 1fr)); } .building-stat-list li { grid-template-columns: 1fr; } .building-stat-list__value { text-align: left; } .building-summary__facts { width: 100%; justify-content: space-between; } .building-summary__actions { width: 100%; margin-left: 0; } .room-toolbar__form, .form-grid, .student-profile__grid { grid-template-columns: 1fr; } .room-toolbar__actions { flex-wrap: wrap; } .student-profile__housing { align-items: stretch; flex-direction: column; } }
</style>
