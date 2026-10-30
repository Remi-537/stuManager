# employment（就业升学 · 就业协议台账）

第 83 课已将本模块从「一人一年一条去向」改造为**就业协议台账**：一人一年可登记多份协议
（换单位/毁约重签），统计按学生最新一条未作废且已确认的记录去重。

## 数据模型（employment_info）

| 列 | 含义 |
| --- | --- |
| `agreement_type` | 1升学 2入伍 3已就业 4考公 5未就业 |
| `stage` | 仅「已就业」：1已申请纸质协议 2网签完成；由日期推导 |
| `employer_nature` | 1个体工商户 2企业 3机关事业单位 4其他（仅已就业） |
| `apply_date` | 纸质协议申请日期 |
| `stamp_date` | 盖章上传日期，有值即网签完成 |
| `teacher_name` | 校内指导老师 |
| `invalid` | 0正常 1已作废 |

阶段推导：`stamp_date` 有值 → 2；否则 `apply_date` 有值 → 1；校验 `stamp_date >= apply_date`。

## 统计口径

- **申请纸质就业协议数**：最新有效记录 `stage >= 1` 的学生数。
- **网签完成数**：最新有效记录 `stage = 2` 的学生数。
- **网签完成百分比** = 网签完成数 ÷ 班级人数（0～1，4 位小数，前端展示 2 位百分比）。
- **个体工商户数量**：网签完成中 `employer_nature = 1` 的学生数。
- **去向统计**：5 类去向按最新有效且已确认记录去重后汇总占比。
- **班主任**：取 `edu_class.counselor_id` 对应的 `sys_user.real_name`。

## 接口

| 方法 | 路径 | 权限 |
| --- | --- | --- |
| POST | `/employment/fill` | employment:fill |
| GET | `/employment/my/page` | employment:fill |
| GET | `/employment/page` | employment:list |
| GET | `/employment/class-overview` | employment:list |
| GET | `/employment/stats` | employment:list |
| PUT | `/employment/{id}/confirm` | employment:confirm |
| PUT | `/employment/{id}` | employment:edit |
| PUT | `/employment/{id}/invalid` | employment:edit |
| POST | `/employment/import` | employment:import |
| GET | `/employment/export` | employment:export |

## 导入 / 导出

导入按真实工作簿结构解析（`EmploymentSheetReader` + `EmploymentService.detectLayout`）：

- 跳过名称含「总览 / 汇总」的 Sheet；前 15 行内探测表头，必须含「学号 + 姓名」。
- 学号匹配 `stu_student`，模板空行（只预填班级/序号）与重复表头/示例行跳过。
- 日期兼容 `yyyy-M-d`、`yyyy/M/d`、`yyyy.M.d`、`yyyyMMdd`、`yyyy年M月d日` 与 Excel 序列值。
- 真实模板只有 9 列，没有「单位性质」「去向类型」——按字段取值，列缺失时按 null 处理。
- 文件内按 `学号|去向|单位|申请日期` 去重；逐行独立事务，失败不中断整表。
- upsert 键：学生 + 年度 + 去向 + 单位 + 申请日期（NULL 用 `<=>` 安全比较）。
- 导入的记录直接置为已确认。

导出单文件：`总览`（班级/班主任/人数/申请/完成/个体/百分比）+ 每班一张 11 列明细，
明细可直接回灌导入；空的「单位性质」导出为空单元格（"—" 仅是页面占位符）。

## 前端

- 学生端 `/employment`（`MyEmploymentView.vue`）：我的协议记录 + 填报；去向联动显示不同字段。
- 教师端 `/employment-admin`（`EmploymentAdminView.vue`）：班级总览 / 协议明细（编辑、作废、恢复、确认）/ 去向统计。
- 权限：admin 全部；counselor 维护/导入/导出；dean、secretary 仅导出。

## 测试

`EmploymentServiceTest` 35 个用例（填报、阶段校验、多条协议、确认/驳回、越权、统计去重、总览、导入 upsert、导出回灌）。
接口与浏览器全链路验证见 docs/03-开发进度.md 第 83 课条目。
