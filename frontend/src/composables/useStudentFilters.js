import { ref } from 'vue'
import { collegeOptions } from '../api/college'
import { classOptions } from '../api/class'

/**
 * 学生相关页面的「学院 / 班级」筛选（第 30 课整改 1）。
 *
 * 背景：几乎所有涉及学生的列表（请假审批/违纪/资助/党团/综测/评奖/危机）都需要按
 * 学院、班级筛选。为避免每个页面重复写一遍下拉加载与参数拼装，抽成组合式函数：
 *
 *   const { colleges, classes, loadStudentOptions, appendStudentFilters } = useStudentFilters()
 *   onMounted(() => { loadStudentOptions(); loadRows() })
 *   load 里： appendStudentFilters(params, query)
 *   模板： 两个 el-select 绑定 query.filterCollegeId / query.filterClassId
 *
 * 注意：后端筛选字段特意命名为 filterCollegeId/filterClassId，
 * 与数据权限范围字段（collegeId/classIds）分开——否则会被 applyScope 覆盖。
 */
export function useStudentFilters() {
  const colleges = ref([])
  const classes = ref([])

  /** 加载下拉（用 /options 登录即可接口；无权限时静默降级为空） */
  async function loadStudentOptions() {
    try {
      colleges.value = await collegeOptions()
    } catch (e) {
      colleges.value = []
    }
    try {
      classes.value = await classOptions()
    } catch (e) {
      classes.value = []
    }
  }

  /** 把已选中的学院/班级拼进查询参数（未选则不传） */
  function appendStudentFilters(params, query) {
    if (query?.filterCollegeId) params.filterCollegeId = query.filterCollegeId
    if (query?.filterClassId) params.filterClassId = query.filterClassId
    return params
  }

  /** 清空筛选（配合各页面的 resetQuery） */
  function clearStudentFilters(query) {
    if (query) {
      query.filterCollegeId = null
      query.filterClassId = null
    }
  }

  return { colleges, classes, loadStudentOptions, appendStudentFilters, clearStudentFilters }
}
