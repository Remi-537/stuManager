package com.kk.stumanager.modules.student.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.student.entity.StudentPoliticalStatus;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.utils.MaskUtils;
import com.kk.stumanager.modules.student.dto.StuProfileChangeSubmit;
import com.kk.stumanager.modules.student.dto.StuProfileReview;
import com.kk.stumanager.modules.student.entity.StuProfileChange;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.mapper.StuProfileChangeMapper;
import com.kk.stumanager.modules.student.service.StuProfileService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.StuProfileChangeVO;
import com.kk.stumanager.modules.system.dto.SysConfigCreate;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.entity.SysConfig;
import com.kk.stumanager.modules.system.service.SysConfigService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 学生个人信息变更实现。 */
@Service
@RequiredArgsConstructor
public class StuProfileServiceImpl implements StuProfileService {
    private static final String CONFIG_KEY = "student.profile.edit.enabled";

    private final StuProfileChangeMapper changeMapper;
    private final StuStudentService studentService;
    private final SysUserService userService;
    private final SysConfigService configService;

    @Override
    public boolean editEnabled() {
        SysConfig config = configService.findByKey(CONFIG_KEY);
        return config != null && Boolean.parseBoolean(config.getConfigValue());
    }

    @Override
    public void setEditEnabled(boolean enabled) {
        requireAdmin();
        SysConfig config = configService.findByKey(CONFIG_KEY);
        SysConfigCreate dto = new SysConfigCreate();
        dto.setConfigKey(CONFIG_KEY);
        dto.setConfigValue(String.valueOf(enabled));
        dto.setRemark("是否允许学生提交个人信息变更申请");
        if (config == null) configService.create(dto);
        else configService.update(config.getId(), dto);
    }

    @Override
    public StuProfileChangeVO myLatest() {
        StuStudent student = requireCurrentStudent();
        return fillText(changeMapper.findLatestByStudent(student.getId()));
    }

    @Override
    @Transactional
    public Long submit(StuProfileChangeSubmit dto) {
        if (!editEnabled()) throw new BusinessException(ErrorCode.FORBIDDEN, "管理员暂未开放个人信息编辑");
        StuStudent student = requireCurrentStudent();
        if (changeMapper.countPendingByStudent(student.getId()) > 0) {
            throw new BusinessException("已有个人信息处于待审核状态，请勿重复提交");
        }
        StuProfileChange change = new StuProfileChange();
        change.setStudentId(student.getId());
        change.setName(dto.getName().trim());
        change.setGender(dto.getGender());
        change.setBirthDate(dto.getBirthDate());
        change.setIdCard(MaskUtils.isMasked(dto.getIdCard()) ? student.getIdCard() : blankToNull(dto.getIdCard()));
        change.setPhone(MaskUtils.isMasked(dto.getPhone()) ? student.getPhone() : blankToNull(dto.getPhone()));
        change.setEmail(blankToNull(dto.getEmail()));
        change.setNativePlace(blankToNull(dto.getNativePlace()));
        change.setFormerName(blankToNull(dto.getFormerName()));
        change.setEnglishName(blankToNull(dto.getEnglishName()));
        change.setNationality(blankToNull(dto.getNationality()));
        change.setPoliticalStatus(StudentPoliticalStatus.normalize(dto.getPoliticalStatus()));
        change.setPoliticalJoinDate(dto.getPoliticalJoinDate());
        change.setHouseholdAddress(blankToNull(dto.getHouseholdAddress()));
        change.setBloodType(blankToNull(dto.getBloodType()));
        change.setStudentCategory(blankToNull(dto.getStudentCategory()));
        change.setEnrollmentDate(dto.getEnrollmentDate());
        change.setEducationLevel(blankToNull(dto.getEducationLevel()));
        change.setStudyLength(blankToNull(dto.getStudyLength()));
        change.setEnrollmentType(blankToNull(dto.getEnrollmentType()));
        change.setContactAddress(blankToNull(dto.getContactAddress()));
        change.setHomePhone(blankToNull(dto.getHomePhone()));
        change.setPostalCode(blankToNull(dto.getPostalCode()));
        change.setQq(blankToNull(dto.getQq()));
        change.setMaritalStatus(blankToNull(dto.getMaritalStatus()));
        change.setHeightCm(dto.getHeightCm());
        change.setWeightKg(dto.getWeightKg());
        change.setHealthStatus(blankToNull(dto.getHealthStatus()));
        change.setReligion(blankToNull(dto.getReligion()));
        change.setSourceProvince(blankToNull(dto.getSourceProvince()));
        change.setHighSchool(blankToNull(dto.getHighSchool()));
        change.setCandidateNo(blankToNull(dto.getCandidateNo()));
        changeMapper.insert(change);
        return change.getId();
    }

    @Override
    public List<StuProfileChangeVO> pendingReviews() {
        requireCounselor();
        return changeMapper.findPendingByCounselor(StpUtil.getLoginIdAsLong()).stream().map(this::fillText).toList();
    }

    @Override
    @Transactional
    public void review(Long id, StuProfileReview dto) {
        requireCounselor();
        StuProfileChange change = changeMapper.findById(id);
        if (change == null || !Integer.valueOf(0).equals(change.getStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "待审核申请不存在");
        }
        boolean inScope = changeMapper.findPendingByCounselor(StpUtil.getLoginIdAsLong()).stream()
                .anyMatch(item -> item.getId().equals(id));
        if (!inScope) throw new BusinessException(ErrorCode.FORBIDDEN, "只能审核本人所带班级的学生申请");
        if (dto.getDecision() == 2 && (dto.getRemark() == null || dto.getRemark().isBlank())) {
            throw new BusinessException("驳回时必须填写审核意见");
        }
        if (changeMapper.review(id, dto.getDecision(), StpUtil.getLoginIdAsLong(), blankToNull(dto.getRemark())) == 0) {
            throw new BusinessException("申请已被处理，请刷新后重试");
        }
        if (dto.getDecision() == 1) {
            changeMapper.applyToStudent(change);
            StuStudent student = studentService.findByIdAny(change.getStudentId());
            SysUserUpdate user = new SysUserUpdate();
            user.setRealName(change.getName());
            user.setPhone(change.getPhone());
            user.setEmail(change.getEmail());
            userService.update(student.getUserId(), user);
        }
    }

    private StuStudent requireCurrentStudent() {
        StuStudent student = studentService.findByUserId(StpUtil.getLoginIdAsLong());
        if (student == null || Integer.valueOf(1).equals(student.getDeleted())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在");
        }
        return student;
    }

    private void requireAdmin() {
        if (!userService.findRoleCodes(StpUtil.getLoginIdAsLong()).contains("admin")) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅管理员可配置学生编辑权限");
        }
    }

    private void requireCounselor() {
        if (!userService.findRoleCodes(StpUtil.getLoginIdAsLong()).contains("counselor")) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅辅导员可审核学生个人信息");
        }
    }

    private StuProfileChangeVO fillText(StuProfileChangeVO vo) {
        if (vo != null) {
            vo.setIdCard(MaskUtils.maskIdCard(vo.getIdCard()));
            vo.setPhone(vo.getPhone());
            vo.setStatusText(switch (vo.getStatus()) { case 1 -> "已通过"; case 2 -> "已驳回"; default -> "待审核"; });
        }
        return vo;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
