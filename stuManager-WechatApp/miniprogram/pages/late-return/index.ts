import {
  ALLOWED_FILE_EXTENSIONS,
  MAX_ATTACHMENTS,
  MAX_FILE_SIZE,
} from '../../config'
import { request } from '../../utils/request'
import { uploadLateReturnFile } from '../../utils/upload'
import type { UploadedFile } from '../../utils/upload'

interface ClassOption {
  id: number
  className: string
  collegeName: string | null
}

interface StudentInfo {
  studentId: number
  studentNo: string
  name: string
  collegeName: string | null
  className: string | null
  buildingName: string | null
  roomNo: string | null
  bedNo: string | null
  dormText: string | null
}

interface Attachment {
  key: string
  path: string
  name: string
  size: number
  sizeText: string
  kind: 'image' | 'file'
}

let lookupSeq = 0

function pad2(value: number): string {
  return value < 10 ? `0${value}` : String(value)
}

function dateOf(date: Date): string {
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`
}

function timeOf(date: Date): string {
  return `${pad2(date.getHours())}:${pad2(date.getMinutes())}`
}

function formatSize(size: number): string {
  if (!Number.isFinite(size) || size <= 0) return '0 B'
  if (size < 1024) return `${Math.round(size)} B`
  const units = ['KB', 'MB', 'GB']
  let scaled = size / 1024
  let index = 0
  while (scaled >= 1024 && index < units.length - 1) {
    scaled /= 1024
    index += 1
  }
  return `${scaled >= 10 ? Math.round(scaled) : scaled.toFixed(1)} ${units[index]}`
}

function fileExtension(name: string): string {
  const dot = name.lastIndexOf('.')
  return dot > 0 ? name.slice(dot + 1).toLowerCase() : ''
}

function attachmentKey(): string {
  return `${Date.now()}-${Math.floor(Math.random() * 100000)}`
}

function showMessage(message: string): void {
  wx.showModal({ title: '提示', content: message, showCancel: false })
}

Page({
  data: {
    classes: [] as ClassOption[],
    classNames: [] as string[],
    classIndex: -1,
    classError: '',
    name: '',
    studentNo: '',
    student: null as StudentInfo | null,
    dormText: '',
    lookupLoading: false,
    lookupError: '',
    matchedKey: '',
    today: '',
    lateDate: '',
    lateTime: '',
    reason: '',
    images: [] as Attachment[],
    files: [] as Attachment[],
    maxAttachments: MAX_ATTACHMENTS,
    submitting: false,
    submitProgress: '',
  },

  onLoad() {
    const now = new Date()
    this.setData({
      today: dateOf(now),
      lateDate: dateOf(now),
      lateTime: timeOf(now),
    })
    void this.loadClasses()
  },

  async loadClasses(): Promise<void> {
    this.setData({ classError: '' })
    try {
      const classes = await request<ClassOption[]>({ url: '/apartment/late-return/classes' })
      this.setData({
        classes,
        classNames: classes.map((item) => item.className),
        classIndex: -1,
      })
    } catch (cause) {
      this.setData({
        classes: [],
        classNames: [],
        classError: cause instanceof Error ? cause.message : '班级加载失败',
      })
    }
  },

  onClassChange(e: WechatMiniprogram.CustomEvent<{ value: string }>) {
    const index = Number(e.detail.value)
    const selected = this.data.classes[index]
    if (!selected) {
      this.setData({ classIndex: -1 })
      return
    }
    lookupSeq += 1
    this.setData({
      classIndex: index,
      student: null,
      dormText: '',
      lookupError: '',
      matchedKey: '',
      lookupLoading: false,
    })
    void this.tryLookup(index, this.data.name, this.data.studentNo)
  },

  onNameInput(e: WechatMiniprogram.CustomEvent<{ value: string }>) {
    lookupSeq += 1
    this.setData({
      name: e.detail.value,
      student: null,
      dormText: '',
      lookupError: '',
      matchedKey: '',
      lookupLoading: false,
    })
  },

  onNameBlur() {
    void this.tryLookup(this.data.classIndex, this.data.name, this.data.studentNo)
  },

  onStudentNoInput(e: WechatMiniprogram.CustomEvent<{ value: string }>) {
    lookupSeq += 1
    this.setData({
      studentNo: e.detail.value,
      student: null,
      dormText: '',
      lookupError: '',
      matchedKey: '',
      lookupLoading: false,
    })
  },

  onStudentNoBlur() {
    void this.tryLookup(this.data.classIndex, this.data.name, this.data.studentNo)
  },

  async tryLookup(classIndex: number, rawName: string, rawStudentNo: string): Promise<void> {
    const selected = this.data.classes[classIndex]
    const name = rawName.trim()
    const studentNo = rawStudentNo.trim()
    if (!selected || !name || !studentNo) return
    const key = `${selected.id}:${name}:${studentNo}`
    if (this.data.matchedKey === key) return
    const seq = ++lookupSeq
    this.setData({ lookupLoading: true, lookupError: '' })
    try {
      const student = await request<StudentInfo>({
        url: `/apartment/late-return/student?classId=${selected.id}&name=${encodeURIComponent(name)}&studentNo=${encodeURIComponent(studentNo)}`,
      })
      if (seq !== lookupSeq) return
      this.setData({
        student,
        dormText: student.dormText || '未分配宿舍',
        matchedKey: key,
      })
    } catch (cause) {
      if (seq !== lookupSeq) return
      this.setData({
        student: null,
        dormText: '',
        matchedKey: '',
        lookupError: cause instanceof Error ? cause.message : '学生信息查询失败，请重试',
      })
    } finally {
      if (seq === lookupSeq) this.setData({ lookupLoading: false })
    }
  },

  onDateChange(e: WechatMiniprogram.CustomEvent<{ value: string }>) {
    this.setData({ lateDate: e.detail.value })
  },

  onTimeChange(e: WechatMiniprogram.CustomEvent<{ value: string }>) {
    this.setData({ lateTime: e.detail.value })
  },

  onReasonInput(e: WechatMiniprogram.CustomEvent<{ value: string }>) {
    this.setData({ reason: e.detail.value })
  },

  chooseImages() {
    const remaining = MAX_ATTACHMENTS - this.data.images.length - this.data.files.length
    if (remaining <= 0) {
      wx.showToast({ title: `最多 ${MAX_ATTACHMENTS} 个附件`, icon: 'none' })
      return
    }
    wx.chooseMedia({
      count: remaining,
      mediaType: ['image'],
      sourceType: ['album', 'camera'],
      sizeType: ['compressed'],
      success: (res) => {
        const added: Attachment[] = []
        let skipped = 0
        res.tempFiles.forEach((file) => {
          if (file.size > MAX_FILE_SIZE) {
            skipped += 1
            return
          }
          const ext = fileExtension(file.tempFilePath) || 'jpg'
          added.push({
            key: attachmentKey(),
            path: file.tempFilePath,
            name: `晚归照片-${this.data.images.length + added.length + 1}.${ext}`,
            size: file.size,
            sizeText: formatSize(file.size),
            kind: 'image',
          })
        })
        if (added.length) this.setData({ images: this.data.images.concat(added) })
        if (skipped) wx.showToast({ title: `${skipped} 张图片超过 10MB，已跳过`, icon: 'none' })
      },
      fail: (err) => {
        if (!err.errMsg.includes('cancel')) showMessage('选择图片失败，请重试')
      },
    })
  },

  chooseFiles() {
    const remaining = MAX_ATTACHMENTS - this.data.images.length - this.data.files.length
    if (remaining <= 0) {
      wx.showToast({ title: `最多 ${MAX_ATTACHMENTS} 个附件`, icon: 'none' })
      return
    }
    wx.chooseMessageFile({
      count: remaining,
      type: 'all',
      success: (res) => {
        const added: Attachment[] = []
        const rejected: string[] = []
        res.tempFiles.forEach((file) => {
          const ext = fileExtension(file.name)
          if (!ALLOWED_FILE_EXTENSIONS.includes(ext) || file.size > MAX_FILE_SIZE) {
            rejected.push(file.name)
            return
          }
          added.push({
            key: attachmentKey(),
            path: file.path,
            name: file.name,
            size: file.size,
            sizeText: formatSize(file.size),
            kind: 'file',
          })
        })
        if (added.length) this.setData({ files: this.data.files.concat(added) })
        if (rejected.length) {
          showMessage(
            `以下文件已跳过（仅支持 ${ALLOWED_FILE_EXTENSIONS.join(' / ')}，单个不超过 10MB）：\n${rejected.join('、')}`,
          )
        }
      },
      fail: (err) => {
        if (!err.errMsg.includes('cancel')) showMessage('选择文件失败，请重试')
      },
    })
  },

  previewImage(e: WechatMiniprogram.TouchEvent) {
    const index = Number(e.currentTarget.dataset.index)
    const current = this.data.images[index]
    if (!current) return
    wx.previewImage({ current: current.path, urls: this.data.images.map((item) => item.path) })
  },

  removeImage(e: WechatMiniprogram.TouchEvent) {
    const index = Number(e.currentTarget.dataset.index)
    this.setData({ images: this.data.images.filter((_, itemIndex) => itemIndex !== index) })
  },

  removeFile(e: WechatMiniprogram.TouchEvent) {
    const index = Number(e.currentTarget.dataset.index)
    this.setData({ files: this.data.files.filter((_, itemIndex) => itemIndex !== index) })
  },

  async submit(): Promise<void> {
    if (this.data.submitting) return
    if (this.data.classIndex < 0) {
      showMessage('请选择班级')
      return
    }
    if (!this.data.name.trim()) {
      showMessage('请输入姓名')
      return
    }
    if (!this.data.studentNo.trim()) {
      showMessage('请输入学号')
      return
    }
    const student = this.data.student
    if (!student) {
      showMessage('未匹配到学生信息，请核对班级、姓名和学号')
      return
    }
    const reason = this.data.reason.trim()
    if (!reason) {
      showMessage('请填写晚归原因')
      return
    }
    const attachments = this.data.images.concat(this.data.files)
    if (attachments.length > MAX_ATTACHMENTS) {
      showMessage(`附件最多 ${MAX_ATTACHMENTS} 个`)
      return
    }

    this.setData({ submitting: true, submitProgress: '正在提交' })
    wx.showLoading({ title: '提交中…', mask: true })
    try {
      const uploaded: UploadedFile[] = []
      for (let index = 0; index < attachments.length; index += 1) {
        this.setData({ submitProgress: `上传附件 ${index + 1}/${attachments.length}` })
        const result = await uploadLateReturnFile(attachments[index].path)
        uploaded.push({
          name: attachments[index].name,
          url: result.url,
          size: result.size > 0 ? result.size : attachments[index].size,
        })
      }
      this.setData({ submitProgress: '正在保存登记' })
      await request<number>({
        url: '/apartment/late-return',
        method: 'POST',
        data: {
          studentNo: student.studentNo,
          lateTime: `${this.data.lateDate} ${this.data.lateTime}:00`,
          reason,
          attachments: uploaded,
        },
      })
      wx.hideLoading()
      wx.showModal({
        title: '提交成功',
        content: '请求已提交',
        showCancel: false,
      })
      this.resetForm()
    } catch (cause) {
      wx.hideLoading()
      showMessage(cause instanceof Error ? cause.message : '提交失败，请稍后重试')
    } finally {
      this.setData({ submitting: false, submitProgress: '' })
    }
  },

  resetForm() {
    lookupSeq += 1
    const now = new Date()
    this.setData({
      classIndex: -1,
      name: '',
      studentNo: '',
      student: null,
      dormText: '',
      lookupLoading: false,
      lookupError: '',
      matchedKey: '',
      today: dateOf(now),
      lateDate: dateOf(now),
      lateTime: timeOf(now),
      reason: '',
      images: [],
      files: [],
    })
  },
})
