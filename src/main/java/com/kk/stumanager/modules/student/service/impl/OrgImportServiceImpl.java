package com.kk.stumanager.modules.student.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelReader;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.alibaba.excel.read.metadata.ReadSheet;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.utils.NameNormalizer;
import com.kk.stumanager.modules.student.dto.EduClassCreate;
import com.kk.stumanager.modules.student.dto.EduCollegeCreate;
import com.kk.stumanager.modules.student.dto.EduMajorCreate;
import com.kk.stumanager.modules.student.dto.OrgImportClassRow;
import com.kk.stumanager.modules.student.dto.OrgImportCollegeRow;
import com.kk.stumanager.modules.student.dto.OrgImportIssue;
import com.kk.stumanager.modules.student.dto.OrgImportMajorRow;
import com.kk.stumanager.modules.student.dto.OrgImportMode;
import com.kk.stumanager.modules.student.dto.OrgImportPreviewVO;
import com.kk.stumanager.modules.student.dto.OrgImportResultVO;
import com.kk.stumanager.modules.student.dto.OrgImportSheetSummary;
import com.kk.stumanager.modules.student.entity.EduClass;
import com.kk.stumanager.modules.student.entity.EduCollege;
import com.kk.stumanager.modules.student.entity.EduMajor;
import com.kk.stumanager.modules.student.mapper.EduClassMapper;
import com.kk.stumanager.modules.student.mapper.EduCollegeMapper;
import com.kk.stumanager.modules.student.mapper.EduMajorMapper;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.EduCollegeService;
import com.kk.stumanager.modules.student.service.EduMajorService;
import com.kk.stumanager.modules.student.service.OrgImportService;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 学院 / 专业 / 班级 三合一导入。
 *
 * <p>核心约束：</p>
 * <ul>
 *   <li>先解析、再校验、最后提交；预览不写库；</li>
 *   <li>提交时整批事务，任一行失败全部回滚；</li>
 *   <li>班级的专业必须属于班级的学院；</li>
 *   <li>编码被回收站记录占用时不允许静默复用。</li>
 * </ul>
 *
 * <p>性能：校验开始时一次性预加载全部未删除的学院/专业/班级，逐行只做 O(1) 查找；
 * 只有「编码在活跃数据里查不到」时才回查一次回收站，避免每行 2~3 次 SQL。</p>
 *
 * <p>容错：</p>
 * <ul>
 *   <li>专业编码为空或按编码查不到时，按归一化后的专业名称兜底匹配（同学院内）；</li>
 *   <li>专业引用的学院编码在库里和文件里都不存在时，不再只报错：
 *       收集到 missingColleges，前端确认后通过 collegeMappings 传入实际学院 ID。</li>
 * </ul>
 */
@Slf4j
@Service
public class OrgImportServiceImpl implements OrgImportService {

    private static final String SHEET_COLLEGE = "学院";
    private static final String SHEET_MAJOR = "专业";
    private static final String SHEET_CLASS = "班级";

    private final EduCollegeService eduCollegeService;
    private final EduMajorService eduMajorService;
    private final EduClassService eduClassService;
    private final EduCollegeMapper eduCollegeMapper;
    private final EduMajorMapper eduMajorMapper;
    private final EduClassMapper eduClassMapper;
    private final SysUserService sysUserService;

    public OrgImportServiceImpl(EduCollegeService eduCollegeService,
                                EduMajorService eduMajorService,
                                EduClassService eduClassService,
                                EduCollegeMapper eduCollegeMapper,
                                EduMajorMapper eduMajorMapper,
                                EduClassMapper eduClassMapper,
                                SysUserService sysUserService) {
        this.eduCollegeService = eduCollegeService;
        this.eduMajorService = eduMajorService;
        this.eduClassService = eduClassService;
        this.eduCollegeMapper = eduCollegeMapper;
        this.eduMajorMapper = eduMajorMapper;
        this.eduClassMapper = eduClassMapper;
        this.sysUserService = sysUserService;
    }

    @Override
    public OrgImportPreviewVO preview(InputStream inputStream, OrgImportMode mode) {
        return preview(inputStream, mode, Map.of());
    }

    @Override
    public OrgImportPreviewVO preview(InputStream inputStream, OrgImportMode mode,
                                      Map<String, Long> collegeMappings) {
        return validate(read(inputStream), mode, collegeMappings).preview;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrgImportResultVO commit(InputStream inputStream, OrgImportMode mode) {
        return commit(inputStream, mode, Map.of());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrgImportResultVO commit(InputStream inputStream, OrgImportMode mode,
                                    Map<String, Long> collegeMappings) {
        Validation validation = validate(read(inputStream), mode, collegeMappings);
        OrgImportResultVO result = new OrgImportResultVO();
        result.setIssues(validation.preview.getIssues());
        if (validation.preview.hasError()) {
            result.setCommitted(false);
            return result;
        }

        long start = System.currentTimeMillis();
        for (CollegePlan plan : validation.colleges) {
            if (plan.synthetic) continue;
            EduCollegeCreate dto = new EduCollegeCreate();
            dto.setCollegeCode(plan.code);
            dto.setCollegeName(plan.name);
            dto.setSort(plan.sort);
            dto.setStatus(plan.status);
            if (plan.action == Action.CREATE) {
                plan.id = eduCollegeService.create(dto);
                result.setCollegeCreated(result.getCollegeCreated() + 1);
            } else if (plan.action == Action.UPDATE) {
                eduCollegeService.update(plan.id, dto);
                result.setUpdated(result.getUpdated() + 1);
            } else {
                result.setSkipped(result.getSkipped() + 1);
            }
        }
        for (MajorPlan plan : validation.majors) {
            if (plan.synthetic) continue;
            EduMajorCreate dto = new EduMajorCreate();
            dto.setMajorCode(plan.code);
            dto.setMajorName(plan.name);
            dto.setCollegeId(plan.college.id);
            dto.setSort(plan.sort);
            dto.setStatus(plan.status);
            if (plan.action == Action.CREATE) {
                plan.id = eduMajorService.create(dto);
                result.setMajorCreated(result.getMajorCreated() + 1);
            } else if (plan.action == Action.UPDATE) {
                eduMajorService.update(plan.id, dto);
                result.setUpdated(result.getUpdated() + 1);
            } else {
                result.setSkipped(result.getSkipped() + 1);
            }
        }
        for (ClassPlan plan : validation.classes) {
            if (plan.synthetic) continue;
            EduClassCreate dto = new EduClassCreate();
            dto.setClassCode(plan.code);
            dto.setClassName(plan.name);
            dto.setGrade(plan.grade);
            dto.setCollegeId(plan.college.id);
            dto.setMajorId(plan.major.id);
            dto.setCounselorId(plan.counselorId);
            dto.setSort(plan.sort);
            dto.setStatus(plan.status);
            if (plan.action == Action.CREATE) {
                plan.id = eduClassService.create(dto);
                result.setClassCreated(result.getClassCreated() + 1);
            } else if (plan.action == Action.UPDATE) {
                eduClassService.update(plan.id, dto);
                result.setUpdated(result.getUpdated() + 1);
            } else {
                result.setSkipped(result.getSkipped() + 1);
            }
        }
        result.setCommitted(true);
        result.setDurationMs(System.currentTimeMillis() - start);
        log.info("架构导入完成：学院新增 {}，专业新增 {}，班级新增 {}，跳过 {}，更新 {}",
                result.getCollegeCreated(), result.getMajorCreated(), result.getClassCreated(),
                result.getSkipped(), result.getUpdated());
        return result;
    }

    // ---------------------------------------------------------------------
    // 读取 Excel
    // ---------------------------------------------------------------------

    private Rows read(InputStream inputStream) {
        RowCollector<OrgImportCollegeRow> collegeCollector = new RowCollector<>();
        RowCollector<OrgImportMajorRow> majorCollector = new RowCollector<>();
        RowCollector<OrgImportClassRow> classCollector = new RowCollector<>();
        try (ExcelReader reader = EasyExcel.read(inputStream).build()) {
            ReadSheet collegeSheet = EasyExcel.readSheet(SHEET_COLLEGE)
                    .head(OrgImportCollegeRow.class)
                    .headRowNumber(1)
                    .registerReadListener(collegeCollector)
                    .build();
            ReadSheet majorSheet = EasyExcel.readSheet(SHEET_MAJOR)
                    .head(OrgImportMajorRow.class)
                    .headRowNumber(1)
                    .registerReadListener(majorCollector)
                    .build();
            ReadSheet classSheet = EasyExcel.readSheet(SHEET_CLASS)
                    .head(OrgImportClassRow.class)
                    .headRowNumber(1)
                    .registerReadListener(classCollector)
                    .build();
            reader.read(collegeSheet, majorSheet, classSheet);
        } catch (Exception e) {
            log.error("架构导入 Excel 读取失败", e);
            throw new BusinessException("Excel 读取失败，请确认使用最新模板（学院/专业/班级）");
        }

        Rows rows = new Rows();
        rows.colleges = collegeCollector.rows;
        rows.majors = majorCollector.rows;
        rows.classes = classCollector.rows;
        if (rows.colleges.isEmpty() && rows.majors.isEmpty() && rows.classes.isEmpty()) {
            throw new BusinessException("Excel 中没有数据或文件格式不正确");
        }
        return rows;
    }

    // ---------------------------------------------------------------------
    // 校验
    // ---------------------------------------------------------------------

    private Validation validate(Rows rows, OrgImportMode mode, Map<String, Long> collegeMappings) {
        Validation v = new Validation(mode, collegeMappings);
        preload(v);

        for (RowRecord<OrgImportCollegeRow> record : rows.colleges) {
            OrgImportCollegeRow row = record.data;
            if (blankCollege(row)) continue;
            OrgImportSheetSummary summary = v.summary(SHEET_COLLEGE);
            summary.setTotal(summary.getTotal() + 1);

            String code = trim(row.getCollegeCode());
            String name = trim(row.getCollegeName());
            if (code == null || code.length() < 2 || code.length() > 20) {
                v.error(SHEET_COLLEGE, record.rowNum, code, name, "学院编码长度需在 2~20 位之间");
                continue;
            }
            if (name == null || name.length() > 50) {
                v.error(SHEET_COLLEGE, record.rowNum, code, name, "学院名称不能为空且最长 50 字");
                continue;
            }
            if (v.collegeByCode.containsKey(code)) {
                v.error(SHEET_COLLEGE, record.rowNum, code, name, "文件内学院编码重复");
                continue;
            }
            Integer sort = parseSort(row.getSort());
            Integer status = parseStatus(row.getStatusText());
            if (sort == null) {
                v.error(SHEET_COLLEGE, record.rowNum, code, name, "排序必须是不小于 0 的整数");
                continue;
            }
            if (status == null) {
                v.error(SHEET_COLLEGE, record.rowNum, code, name, "状态只能填 正常/停用 或 0/1");
                continue;
            }

            CollegePlan plan = new CollegePlan();
            plan.rowNum = record.rowNum;
            plan.code = code;
            plan.name = name;
            plan.sort = sort;
            plan.status = status;
            plan.action = Action.CREATE;

            EduCollege active = v.activeCollegeByCode.get(code);
            if (active != null) {
                plan.existing = active;
                plan.id = active.getId();
                if (mode == OrgImportMode.CREATE_ONLY) {
                    v.error(SHEET_COLLEGE, record.rowNum, code, name, "学院编码已存在: " + code);
                    plan.action = Action.ERROR;
                } else if (mode == OrgImportMode.SKIP_EXISTING) {
                    plan.action = Action.SKIP;
                } else {
                    plan.action = Action.UPDATE;
                }
            } else {
                EduCollege deleted = eduCollegeMapper.findByCode(code);
                if (deleted != null) {
                    v.error(SHEET_COLLEGE, record.rowNum, code, name,
                            "学院编码被回收站中的记录占用，请先恢复或更换编码: " + code);
                    plan.action = Action.ERROR;
                }
            }
            if (plan.action != Action.ERROR) {
                v.countAction(SHEET_COLLEGE, plan.action);
            }
            v.colleges.add(plan);
            v.collegeByCode.put(code, plan);
        }

        for (RowRecord<OrgImportMajorRow> record : rows.majors) {
            OrgImportMajorRow row = record.data;
            if (blankMajor(row)) continue;
            OrgImportSheetSummary summary = v.summary(SHEET_MAJOR);
            summary.setTotal(summary.getTotal() + 1);

            String fileCode = trim(row.getMajorCode());
            String name = trim(row.getMajorName());
            String collegeCode = trim(row.getCollegeCode());
            if (name == null || name.length() > 50) {
                v.error(SHEET_MAJOR, record.rowNum, fileCode, name, "专业名称不能为空且最长 50 字");
                continue;
            }
            if (collegeCode == null) {
                v.error(SHEET_MAJOR, record.rowNum, fileCode, name, "专业必须填写学院编码");
                continue;
            }
            Integer sort = parseSort(row.getSort());
            Integer status = parseStatus(row.getStatusText());
            if (sort == null || status == null) {
                v.error(SHEET_MAJOR, record.rowNum, fileCode, name, "排序或状态格式不正确");
                continue;
            }

            CollegePlan college = resolveCollege(v, collegeCode);
            if (college == null) {
                // 学院在库里和文件里都没有：记录缺失项，等前端确认新建/选择已有后带映射再来
                v.missingCollege(collegeCode, record.rowNum, name);
                v.error(SHEET_MAJOR, record.rowNum, fileCode, name,
                        "学院编码不存在，请在预览结果中确认新建或选择已有学院: " + collegeCode);
                continue;
            }
            if (college.action == Action.ERROR) {
                v.error(SHEET_MAJOR, record.rowNum, fileCode, name, "所属学院行存在错误，请先修正学院 Sheet");
                continue;
            }

            // 专业匹配：编码优先；编码为空或查不到时按名称兜底（仅在同一学院内匹配）
            EduMajor active = fileCode == null ? null : v.activeMajorByCode.get(fileCode);
            boolean matchedByName = false;
            if (active == null) {
                List<EduMajor> candidates = v.activeMajorByName.getOrDefault(
                        NameNormalizer.key(name), List.of());
                if (college.id != null) {
                    candidates = candidates.stream()
                            .filter(m -> college.id.equals(m.getCollegeId()))
                            .toList();
                } else {
                    // 本次新建的学院下不可能已有专业
                    candidates = List.of();
                }
                if (candidates.size() > 1) {
                    v.error(SHEET_MAJOR, record.rowNum, fileCode, name,
                            "专业名称不唯一，请填写专业编码: " + name);
                    continue;
                }
                if (candidates.size() == 1) {
                    active = candidates.get(0);
                    matchedByName = true;
                }
            }
            if (active == null && fileCode == null) {
                v.error(SHEET_MAJOR, record.rowNum, null, name,
                        "专业编码不能为空（按名称未匹配到已有专业）");
                continue;
            }
            // 名称兜底命中时，以库里的真实编码为准
            String code = active == null ? fileCode : active.getMajorCode();
            if (code == null || code.length() < 2 || code.length() > 20) {
                v.error(SHEET_MAJOR, record.rowNum, code, name, "专业编码长度需在 2~20 位之间");
                continue;
            }
            if (v.majorByCode.containsKey(code)) {
                v.error(SHEET_MAJOR, record.rowNum, code, name, "文件内专业编码重复");
                continue;
            }
            if (matchedByName && fileCode != null && !fileCode.equals(code)) {
                v.warning(SHEET_MAJOR, record.rowNum, fileCode, name,
                        "专业编码 " + fileCode + " 不存在，已按名称匹配到编码 " + code);
            }

            MajorPlan plan = new MajorPlan();
            plan.rowNum = record.rowNum;
            plan.code = code;
            plan.name = name;
            plan.collegeCode = collegeCode;
            plan.college = college;
            plan.sort = sort;
            plan.status = status;
            plan.action = Action.CREATE;

            if (active != null) {
                plan.existing = active;
                plan.id = active.getId();
                if (college.id == null) {
                    v.error(SHEET_MAJOR, record.rowNum, code, name,
                            "专业已存在，不能改挂到本次新建的学院: " + code);
                    plan.action = Action.ERROR;
                } else if (!college.id.equals(active.getCollegeId())) {
                    v.error(SHEET_MAJOR, record.rowNum, code, name,
                            "专业已存在且属于其他学院，不能在此学院下重复导入: " + code);
                    plan.action = Action.ERROR;
                } else if (mode == OrgImportMode.CREATE_ONLY) {
                    v.error(SHEET_MAJOR, record.rowNum, code, name, "专业编码已存在: " + code);
                    plan.action = Action.ERROR;
                } else if (mode == OrgImportMode.SKIP_EXISTING) {
                    plan.action = Action.SKIP;
                } else {
                    plan.action = Action.UPDATE;
                }
            } else {
                EduMajor deleted = eduMajorMapper.findByCode(code);
                if (deleted != null) {
                    v.error(SHEET_MAJOR, record.rowNum, code, name,
                            "专业编码被回收站中的记录占用，请先恢复或更换编码: " + code);
                    plan.action = Action.ERROR;
                }
            }
            if (plan.action != Action.ERROR) {
                v.countAction(SHEET_MAJOR, plan.action);
            }
            v.majors.add(plan);
            v.majorByCode.put(code, plan);
        }

        for (RowRecord<OrgImportClassRow> record : rows.classes) {
            OrgImportClassRow row = record.data;
            if (blankClass(row)) continue;
            OrgImportSheetSummary summary = v.summary(SHEET_CLASS);
            summary.setTotal(summary.getTotal() + 1);

            String code = trim(row.getClassCode());
            String name = trim(row.getClassName());
            String grade = trim(row.getGrade());
            String collegeCode = trim(row.getCollegeCode());
            String majorCode = trim(row.getMajorCode());
            if (code == null || code.length() < 2 || code.length() > 20) {
                v.error(SHEET_CLASS, record.rowNum, code, name, "班级编码长度需在 2~20 位之间");
                continue;
            }
            if (name == null || name.length() > 50) {
                v.error(SHEET_CLASS, record.rowNum, code, name, "班级名称不能为空且最长 50 字");
                continue;
            }
            if (grade == null || grade.length() < 4 || grade.length() > 10) {
                v.error(SHEET_CLASS, record.rowNum, code, name, "年级长度需在 4~10 位之间");
                continue;
            }
            if (collegeCode == null || majorCode == null) {
                v.error(SHEET_CLASS, record.rowNum, code, name, "班级必须填写学院编码和专业编码");
                continue;
            }
            if (v.classByCode.containsKey(code)) {
                v.error(SHEET_CLASS, record.rowNum, code, name, "文件内班级编码重复");
                continue;
            }
            Integer sort = parseSort(row.getSort());
            Integer status = parseStatus(row.getStatusText());
            if (sort == null || status == null) {
                v.error(SHEET_CLASS, record.rowNum, code, name, "排序或状态格式不正确");
                continue;
            }

            CollegePlan college = resolveCollege(v, collegeCode);
            if (college == null) {
                v.missingCollege(collegeCode, record.rowNum, null);
                v.error(SHEET_CLASS, record.rowNum, code, name,
                        "学院编码不存在，请在预览结果中确认新建或选择已有学院: " + collegeCode);
                continue;
            }
            if (college.action == Action.ERROR) {
                v.error(SHEET_CLASS, record.rowNum, code, name, "所属学院行存在错误，请先修正学院 Sheet");
                continue;
            }
            MajorPlan major = resolveMajor(v, majorCode, collegeCode);
            if (major == null) {
                v.error(SHEET_CLASS, record.rowNum, code, name, "专业不存在: " + majorCode);
                continue;
            }
            if (major.action == Action.ERROR) {
                v.error(SHEET_CLASS, record.rowNum, code, name, "所属专业行存在错误，请先修正专业 Sheet");
                continue;
            }
            if (major.college.id != null && college.id != null
                    && !major.college.id.equals(college.id)) {
                v.error(SHEET_CLASS, record.rowNum, code, name, "专业 " + majorCode + " 不属于学院 " + collegeCode);
                continue;
            }
            if (major.college.id != null && college.id == null) {
                v.error(SHEET_CLASS, record.rowNum, code, name, "专业 " + majorCode + " 不属于学院 " + collegeCode);
                continue;
            }
            if (major.college.id == null && !major.collegeCode.equals(collegeCode)) {
                v.error(SHEET_CLASS, record.rowNum, code, name, "专业 " + majorCode + " 不属于学院 " + collegeCode);
                continue;
            }

            Long counselorId = null;
            String counselorNo = trim(row.getCounselorNo());
            if (counselorNo != null) {
                SysUser counselor = sysUserService.findByUsername(counselorNo);
                if (counselor == null) {
                    v.error(SHEET_CLASS, record.rowNum, code, name, "辅导员工号不存在: " + counselorNo);
                    continue;
                }
                if (!sysUserService.findRoleCodes(counselor.getId()).contains("counselor")) {
                    v.error(SHEET_CLASS, record.rowNum, code, name, "该用户不是辅导员: " + counselorNo);
                    continue;
                }
                counselorId = counselor.getId();
            }

            ClassPlan plan = new ClassPlan();
            plan.rowNum = record.rowNum;
            plan.code = code;
            plan.name = name;
            plan.grade = grade;
            plan.collegeCode = collegeCode;
            plan.majorCode = majorCode;
            plan.college = college;
            plan.major = major;
            plan.counselorId = counselorId;
            plan.sort = sort;
            plan.status = status;
            plan.action = Action.CREATE;

            EduClass active = v.activeClassByCode.get(code);
            if (active != null) {
                plan.existing = active;
                plan.id = active.getId();
                if (mode == OrgImportMode.CREATE_ONLY) {
                    v.error(SHEET_CLASS, record.rowNum, code, name, "班级编码已存在: " + code);
                    plan.action = Action.ERROR;
                } else if (mode == OrgImportMode.SKIP_EXISTING) {
                    plan.action = Action.SKIP;
                } else {
                    plan.action = Action.UPDATE;
                }
            } else {
                EduClass deleted = eduClassMapper.findByCode(code);
                if (deleted != null) {
                    v.error(SHEET_CLASS, record.rowNum, code, name,
                            "班级编码被回收站中的记录占用，请先恢复或更换编码: " + code);
                    plan.action = Action.ERROR;
                }
            }
            if (plan.action != Action.ERROR) {
                v.countAction(SHEET_CLASS, plan.action);
            }
            v.classes.add(plan);
            v.classByCode.put(code, plan);
        }

        v.finish();
        return v;
    }

    /** 一次性预加载全部未删除的学院/专业/班级，逐行校验只查内存 */
    private void preload(Validation v) {
        long start = System.currentTimeMillis();
        for (EduCollege college : eduCollegeMapper.findAllActive()) {
            v.activeCollegeByCode.put(college.getCollegeCode(), college);
            v.activeCollegeById.put(college.getId(), college);
        }
        for (EduMajor major : eduMajorMapper.findAllActive()) {
            v.activeMajorByCode.put(major.getMajorCode(), major);
            v.activeMajorByName.computeIfAbsent(NameNormalizer.key(major.getMajorName()),
                    k -> new ArrayList<>()).add(major);
        }
        for (EduClass clazz : eduClassMapper.findAllActive()) {
            v.activeClassByCode.put(clazz.getClassCode(), clazz);
        }
        log.info("架构导入预加载完成：学院 {} 个、专业 {} 个、班级 {} 个，耗时 {} ms",
                v.activeCollegeByCode.size(), v.activeMajorByCode.size(), v.activeClassByCode.size(),
                System.currentTimeMillis() - start);
    }

    private CollegePlan resolveCollege(Validation v, String code) {
        CollegePlan plan = v.collegeByCode.get(code);
        if (plan != null) return plan;

        // 用户确认过的「缺失学院编码 → 实际学院 ID」映射优先
        Long mappedId = v.collegeMappings.get(code);
        if (mappedId != null) {
            EduCollege mapped = eduCollegeMapper.findByIdAny(mappedId);
            if (mapped == null || (mapped.getDeleted() != null && mapped.getDeleted() == 1)) {
                throw new BusinessException("所选学院不存在或已删除: id=" + mappedId);
            }
            plan = CollegePlan.synthetic(mapped);
            v.colleges.add(plan);
            v.collegeByCode.put(code, plan);
            return plan;
        }

        EduCollege active = v.activeCollegeByCode.get(code);
        if (active == null) return null;
        plan = CollegePlan.synthetic(active);
        v.colleges.add(plan);
        v.collegeByCode.put(code, plan);
        return plan;
    }

    private MajorPlan resolveMajor(Validation v, String code, String collegeCode) {
        MajorPlan plan = v.majorByCode.get(code);
        if (plan != null) return plan;
        EduMajor active = v.activeMajorByCode.get(code);
        if (active == null) return null;
        // 班级引用的是“库里已有、但本次 Sheet 没写”的专业时，必须按专业真实所属学院建父级，
        // 不能用班级行里的学院编码，否则会把“专业属于别院”的错误放过去。
        EduCollege actualCollege = v.activeCollegeById.get(active.getCollegeId());
        if (actualCollege == null) return null;
        CollegePlan college = resolveCollege(v, actualCollege.getCollegeCode());
        if (college == null) return null;
        plan = MajorPlan.synthetic(active, college);
        v.majors.add(plan);
        v.majorByCode.put(code, plan);
        return plan;
    }

    // ---------------------------------------------------------------------
    // 小工具
    // ---------------------------------------------------------------------

    private static Integer parseSort(String raw) {
        String text = trim(raw);
        if (text == null) return 0;
        try {
            int value = Integer.parseInt(text);
            return value < 0 ? null : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer parseStatus(String raw) {
        String text = trim(raw);
        if (text == null) return 0;
        return switch (text) {
            case "正常", "启用", "0" -> 0;
            case "停用", "1" -> 1;
            default -> null;
        };
    }

    private static String trim(String value) {
        if (value == null) return null;
        String text = value.trim();
        return text.isEmpty() ? null : text;
    }

    private static boolean blankCollege(OrgImportCollegeRow row) {
        return trim(row.getCollegeCode()) == null && trim(row.getCollegeName()) == null
                && trim(row.getSort()) == null && trim(row.getStatusText()) == null;
    }

    private static boolean blankMajor(OrgImportMajorRow row) {
        return trim(row.getMajorCode()) == null && trim(row.getMajorName()) == null
                && trim(row.getCollegeCode()) == null && trim(row.getSort()) == null
                && trim(row.getStatusText()) == null;
    }

    private static boolean blankClass(OrgImportClassRow row) {
        return trim(row.getClassCode()) == null && trim(row.getClassName()) == null
                && trim(row.getGrade()) == null && trim(row.getCollegeCode()) == null
                && trim(row.getMajorCode()) == null && trim(row.getCounselorNo()) == null
                && trim(row.getSort()) == null && trim(row.getStatusText()) == null;
    }

    // ---------------------------------------------------------------------
    // 内部模型
    // ---------------------------------------------------------------------

    private enum Action { CREATE, SKIP, UPDATE, ERROR }

    private static final class Rows {
        List<RowRecord<OrgImportCollegeRow>> colleges = new ArrayList<>();
        List<RowRecord<OrgImportMajorRow>> majors = new ArrayList<>();
        List<RowRecord<OrgImportClassRow>> classes = new ArrayList<>();
    }

    private static final class RowRecord<T> {
        final int rowNum;
        final T data;

        RowRecord(int rowNum, T data) {
            this.rowNum = rowNum;
            this.data = data;
        }
    }

    private static final class RowCollector<T> extends AnalysisEventListener<T> {
        final List<RowRecord<T>> rows = new ArrayList<>();

        @Override
        public void invoke(T data, AnalysisContext context) {
            if (data == null) return;
            rows.add(new RowRecord<>(context.readRowHolder().getRowIndex() + 1, data));
        }

        @Override
        public void doAfterAllAnalysed(AnalysisContext context) {
            // 收集完成后由 Service 统一校验
        }
    }

    private static final class CollegePlan {
        int rowNum;
        String code;
        String name;
        int sort;
        int status;
        EduCollege existing;
        Action action = Action.CREATE;
        Long id;
        boolean synthetic;

        static CollegePlan synthetic(EduCollege college) {
            CollegePlan plan = new CollegePlan();
            plan.code = college.getCollegeCode();
            plan.name = college.getCollegeName();
            plan.existing = college;
            plan.id = college.getId();
            plan.action = Action.SKIP;
            plan.synthetic = true;
            return plan;
        }
    }

    private static final class MajorPlan {
        int rowNum;
        String code;
        String name;
        String collegeCode;
        CollegePlan college;
        int sort;
        int status;
        EduMajor existing;
        Action action = Action.CREATE;
        Long id;
        boolean synthetic;

        static MajorPlan synthetic(EduMajor major, CollegePlan college) {
            MajorPlan plan = new MajorPlan();
            plan.code = major.getMajorCode();
            plan.name = major.getMajorName();
            plan.collegeCode = college.code;
            plan.college = college;
            plan.existing = major;
            plan.id = major.getId();
            plan.action = Action.SKIP;
            plan.synthetic = true;
            return plan;
        }
    }

    private static final class ClassPlan {
        int rowNum;
        String code;
        String name;
        String grade;
        String collegeCode;
        String majorCode;
        CollegePlan college;
        MajorPlan major;
        Long counselorId;
        int sort;
        int status;
        EduClass existing;
        Action action = Action.CREATE;
        Long id;
        boolean synthetic;
    }

    private static final class Validation {
        final OrgImportMode mode;
        final Map<String, Long> collegeMappings;
        final OrgImportPreviewVO preview = new OrgImportPreviewVO();
        final List<CollegePlan> colleges = new ArrayList<>();
        final List<MajorPlan> majors = new ArrayList<>();
        final List<ClassPlan> classes = new ArrayList<>();
        final Map<String, CollegePlan> collegeByCode = new LinkedHashMap<>();
        final Map<String, MajorPlan> majorByCode = new LinkedHashMap<>();
        final Map<String, ClassPlan> classByCode = new LinkedHashMap<>();
        final Map<String, OrgImportSheetSummary> summaries = new LinkedHashMap<>();

        // 预加载缓存：库里所有未删除数据，按编码/名称索引
        final Map<String, EduCollege> activeCollegeByCode = new HashMap<>();
        final Map<Long, EduCollege> activeCollegeById = new HashMap<>();
        final Map<String, EduMajor> activeMajorByCode = new HashMap<>();
        final Map<String, List<EduMajor>> activeMajorByName = new HashMap<>();
        final Map<String, EduClass> activeClassByCode = new HashMap<>();

        // 缺失学院聚合：编码 → 引用行号/专业名
        final Map<String, OrgImportPreviewVO.MissingCollege> missingCollegeByCode = new LinkedHashMap<>();

        Validation(OrgImportMode mode, Map<String, Long> collegeMappings) {
            this.mode = mode;
            this.collegeMappings = collegeMappings == null ? Map.of() : collegeMappings;
            preview.setMode(mode.name());
            for (String sheet : List.of(SHEET_COLLEGE, SHEET_MAJOR, SHEET_CLASS)) {
                OrgImportSheetSummary summary = new OrgImportSheetSummary();
                summary.setSheet(sheet);
                summaries.put(sheet, summary);
                preview.getSheets().add(summary);
            }
        }

        OrgImportSheetSummary summary(String sheet) {
            return summaries.get(sheet);
        }

        void countAction(String sheet, Action action) {
            OrgImportSheetSummary summary = summary(sheet);
            switch (action) {
                case CREATE -> summary.setCreate(summary.getCreate() + 1);
                case SKIP -> summary.setSkip(summary.getSkip() + 1);
                case UPDATE -> summary.setUpdate(summary.getUpdate() + 1);
                default -> {
                }
            }
        }

        void error(String sheet, int rowNum, String code, String name, String reason) {
            preview.getIssues().add(OrgImportIssue.error(sheet, rowNum, code, name, reason));
            preview.setErrorCount(preview.getErrorCount() + 1);
            summary(sheet).setError(summary(sheet).getError() + 1);
        }

        void warning(String sheet, int rowNum, String code, String name, String reason) {
            preview.getIssues().add(OrgImportIssue.warning(sheet, rowNum, code, name, reason));
            preview.setWarningCount(preview.getWarningCount() + 1);
        }

        void missingCollege(String collegeCode, int rowNum, String majorName) {
            OrgImportPreviewVO.MissingCollege item = missingCollegeByCode.computeIfAbsent(
                    collegeCode, code -> {
                        OrgImportPreviewVO.MissingCollege created = new OrgImportPreviewVO.MissingCollege();
                        created.setCollegeCode(code);
                        return created;
                    });
            if (!item.getRowNumbers().contains(rowNum)) {
                item.getRowNumbers().add(rowNum);
            }
            if (majorName != null && item.getMajorNames().size() < 5
                    && !item.getMajorNames().contains(majorName)) {
                item.getMajorNames().add(majorName);
            }
            item.setCount(item.getCount() + 1);
        }

        void finish() {
            int total = 0;
            for (OrgImportSheetSummary summary : preview.getSheets()) {
                total += summary.getTotal();
            }
            preview.setTotalRows(total);
            preview.setCanCommit(preview.getErrorCount() == 0);
            preview.setMissingColleges(new ArrayList<>(missingCollegeByCode.values()));
        }
    }
}
