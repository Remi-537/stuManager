package com.kk.stumanager.modules.employment.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.employment.dto.EmploymentConfirmCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentFillCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentRecordQuery;
import com.kk.stumanager.modules.employment.entity.EmploymentInfo;
import com.kk.stumanager.modules.employment.entity.EmploymentStatus;
import com.kk.stumanager.modules.employment.entity.EmploymentType;
import com.kk.stumanager.modules.employment.mapper.EmploymentInfoMapper;
import com.kk.stumanager.modules.employment.service.EmploymentService;
import com.kk.stumanager.modules.employment.vo.EmploymentRecordVO;
import com.kk.stumanager.modules.employment.vo.EmploymentStatsVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 就业升学业务实现（第 40 课 · 学生填报型模块）。
 *
 * 【本课核心一：学生填报 → 辅导员确认】
 *   学生填报毕业去向（一人一年一条）→ 辅导员本班确认/驳回 → 书记/院长本院查看统计。
 *
 * 【本课核心二：统计接口】
 *   按去向类型汇总已确认记录，含占比——学院就业率分析的基础。
 */
@Slf4j
@Service
public class EmploymentServiceImpl implements EmploymentService {

    private final EmploymentInfoMapper employmentInfoMapper;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysUserService sysUserService;
    private final SysMessageService sysMessageService;

    public EmploymentServiceImpl(EmploymentInfoMapper employmentInfoMapper,
                                 StuStudentService stuStudentService,
                                 EduClassService eduClassService,
                                 SysUserService sysUserService,
                                 SysMessageService sysMessageService) {
        this.employmentInfoMapper = employmentInfoMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
        this.sysMessageService = sysMessageService;
    }

    @Override
    @Transactional
    public Long fill(EmploymentFillCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = stuStudentService.findByUserId(userId);
        if (student == null || student.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号没有学生档案，无法填报");
        }

        EmploymentInfo exist = employmentInfoMapper.findActiveByStudentAndYear(student.getId(), dto.getGraduateYear());
        if (exist != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    dto.getGraduateYear() + " 年已有就业填报记录（当前状态：" + statusText(exist.getStatus()) + "）");
        }

        EmploymentInfo info = new EmploymentInfo();
        info.setStudentId(student.getId());
        // 第 41 课：不拦未分班学生会写出 class_id=NULL 的行，被列表的 class_id IN / college_id= 条件永久挡在教师视野外（孤儿记录）——入口即拒
        if (student.getClassId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "你尚未分班，请先联系辅导员完成分班后再填报");
        }
        info.setClassId(student.getClassId());
        if (student.getClassId() != null) {
            var clazz = eduClassService.findById(student.getClassId());
            info.setCollegeId(clazz != null ? clazz.getCollegeId() : null);
        }
        info.setGraduateYear(dto.getGraduateYear());
        info.setDestinationType(dto.getDestinationType());
        info.setCompanyName(dto.getCompanyName());
        info.setPosition(dto.getPosition());
        info.setSchoolName(dto.getSchoolName());
        info.setMajor(dto.getMajor());
        info.setSalary(dto.getSalary());
        info.setRemark(dto.getRemark());
        info.setCreateTime(LocalDateTime.now());
        employmentInfoMapper.insert(info);
        log.info("学生[{}] 填报就业 year={} type={} id={}", userId, dto.getGraduateYear(),
                typeText(dto.getDestinationType()), info.getId());
        return info.getId();
    }

    @Override
    public PageResult<EmploymentRecordVO> myPage(EmploymentRecordQuery query) {
        query.setUserId(StpUtil.getLoginIdAsLong());
        return doPage(query);
    }

    @Override
    public PageResult<EmploymentRecordVO> page(EmploymentRecordQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "就业信息由辅导员/书记/院长查看");
        applyScope(query);
        return doPage(query);
    }

    @Override
    @Transactional
    public void confirm(Long id, EmploymentConfirmCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor"), "确认由辅导员操作");
        EmploymentInfo info = findInScope(id, userId);
        assertCanTransit(info, dto.getApproved());

        if (dto.getApproved()) {
            if (employmentInfoMapper.updateConfirmed(id, userId) == 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录状态已变化，请刷新后重试");
            }
            // 站内通知学生（与业务同事务：业务回滚则消息不落库）
            notifyStudent(info.getStudentId(), "【就业升学】填报已确认",
                    "您的 " + info.getGraduateYear() + " 年就业升学填报已确认通过。");
            log.info("用户[{}] 确认就业记录 id={}", userId, id);
        } else {
            if (dto.getRejectReason() == null || dto.getRejectReason().isBlank()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "驳回原因不能为空");
            }
            if (employmentInfoMapper.updateRejected(id, userId, dto.getRejectReason()) == 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录状态已变化，请刷新后重试");
            }
            // 驳回原因随通知带出（发送前按列长截断，防撑爆 sys_message.content）
            notifyStudent(info.getStudentId(), "【就业升学】填报被驳回",
                    "您的 " + info.getGraduateYear() + " 年就业升学填报被驳回，原因：" + dto.getRejectReason());
            log.info("用户[{}] 驳回就业记录 id={}", userId, id);
        }
    }

    @Override
    public List<EmploymentStatsVO> stats(String graduateYear) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "统计由辅导员/书记/院长查看");

        Long collegeId = null;
        List<Long> classIds = null;
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (!roles.contains("admin") && !roles.contains("dean")) {
            if (roles.contains("secretary")) {
                var me = sysUserService.findById(userId);
                collegeId = me.getCollegeId() != null ? me.getCollegeId() : -1L;
            } else if (roles.contains("counselor")) {
                classIds = eduClassService.findClassIdsOrNone(userId);
            }
        }

        List<EmploymentStatsVO> raw = employmentInfoMapper.statsByDestinationType(graduateYear, collegeId, classIds);
        long total = raw.stream().mapToLong(EmploymentStatsVO::getCount).sum();
        for (EmploymentStatsVO s : raw) {
            s.setDestinationTypeText(typeText(s.getDestinationType()));
            s.setRatio(total > 0 ? (double) s.getCount() / total : 0.0);
        }
        return raw;
    }

    // ============================================================
    // 私有助手
    // ============================================================

    private PageResult<EmploymentRecordVO> doPage(EmploymentRecordQuery query) {
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        if (query.getPageSize() > 100) {
            query.setPageSize(100);
        }
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());

        long total = employmentInfoMapper.findCountByQuery(query);
        List<EmploymentRecordVO> records = employmentInfoMapper.findByQuery(query).stream()
                .map(vo -> {
                    vo.setDestinationTypeText(typeText(vo.getDestinationType()));
                    vo.setStatusText(statusText(vo.getStatus()));
                    return vo;
                }).toList();
        return new PageResult<>(total, records);
    }

    private EmploymentInfo findInScope(Long id, Long userId) {
        EmploymentInfo info = employmentInfoMapper.findById(id);
        if (info == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "就业记录不存在: id=" + id);
        }
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return info;
        if (roles.contains("dean") || roles.contains("secretary")) {
            var me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && me.getCollegeId().equals(info.getCollegeId())) return info;
            // 跨院与"不存在"同口径 404（防探测）；角色不足才是 403（requireAnyRole 层）
            throw new BusinessException(ErrorCode.NOT_FOUND, "就业记录不存在: id=" + info.getId());
        }
        if (roles.contains("counselor")) {
            if (info.getClassId() != null
                    && eduClassService.findClassIdsOrNone(userId).contains(info.getClassId())) return info;
            // 跨班与"不存在"同口径 404
            throw new BusinessException(ErrorCode.NOT_FOUND, "就业记录不存在: id=" + info.getId());
        }
        // 其他无权限角色：与"不存在"同口径 404（角色闸在 requireAnyRole，那里才 403）
        throw new BusinessException(ErrorCode.NOT_FOUND, "就业记录不存在: id=" + info.getId());
    }

    private void assertCanTransit(EmploymentInfo info, boolean approved) {
        EmploymentStatus current = EmploymentStatus.of(info.getStatus());
        EmploymentStatus target = approved ? EmploymentStatus.CONFIRMED : EmploymentStatus.REJECTED;
        if (!current.canTransitTo(target)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "当前状态（" + current.getText() + "）不允许此操作");
        }
    }

    private void applyScope(EmploymentRecordQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;
        if (roles.contains("dean") || roles.contains("secretary")) {
            var me = sysUserService.findById(userId);
            query.setCollegeId(me.getCollegeId() != null ? me.getCollegeId() : -1L);
            return;
        }
        if (roles.contains("counselor")) {
            query.setClassIds(eduClassService.findClassIdsOrNone(userId));
            return;
        }
        query.setCollegeId(-1L);
        query.setClassIds(List.of(-1L));
    }

    /** 站内通知学生（经档案反查登录账号；user_id 为空则跳过不阻断业务） */
    private void notifyStudent(Long studentId, String title, String content) {
        StuStudent student = stuStudentService.findByIdAny(studentId);
        if (student != null && student.getUserId() != null) {
            // 发送前按列长截断：sys_message.title VARCHAR(100)、content VARCHAR(500)，超长会 500 且整事务回滚
            sysMessageService.sendMessage(student.getUserId(), truncate(title, 100), truncate(content, 500));
        }
    }

    /** 列长截断：超长直接截到列上限（null 原样返回） */
    private String truncate(String text, int maxLen) {
        if (text == null) return null;
        return text.length() > maxLen ? text.substring(0, maxLen) : text;
    }

    private String typeText(Integer code) {
        return EmploymentType.textOf(code);   // 四件套口径统一在枚举里（第 41 课：原来私有 switch 且兜底不一致）
    }

    private String statusText(Integer code) {
        return EmploymentStatus.textOf(code);   // 四件套口径统一在枚举里（第 41 课：原来私有 switch 且兜底不一致）
    }

    private void requireAnyRole(Long userId, List<String> allowed, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin") || roles.contains("dean")) return;
        for (String roleCode : allowed) {
            if (roles.contains(roleCode)) return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, message);
    }
}