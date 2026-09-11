package com.kk.stumanager.modules.media.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.media.dto.MediaInfoCreate;
import com.kk.stumanager.modules.media.dto.MediaInfoQuery;
import com.kk.stumanager.modules.media.dto.MediaInfoUpdate;
import com.kk.stumanager.modules.media.entity.MediaInfo;
import com.kk.stumanager.modules.media.entity.MediaPlatform;
import com.kk.stumanager.modules.media.entity.MediaStatus;
import com.kk.stumanager.modules.media.mapper.MediaInfoMapper;
import com.kk.stumanager.modules.media.service.MediaService;
import com.kk.stumanager.modules.media.vo.MediaInfoVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 媒体信息业务实现（第 39 课 · 教师登记型模块）。
 *
 * 【本课核心一：教师登记 + 学生只读】
 *   教师为学生登记社交媒体账号信息，学生仅可查看本人记录——
 *   与重点建档（教师建档）同族，但无状态机（标签型 status 自由切换）。
 *
 * 【本课核心二：数据范围三角色】
 *   辅导员本班、书记/院长本院、admin 全量；写操作（create/update）须校验
 *   目标学生是否在操作者范围内（与重点建档 create 同款）。
 *
 * 【本课核心三：关联学生不可改】
 *   编辑时 studentId 不可修改（与重点建档同款），避免范围脱钩。
 */
@Slf4j
@Service
public class MediaServiceImpl implements MediaService {

    private final MediaInfoMapper mediaInfoMapper;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysUserService sysUserService;

    public MediaServiceImpl(MediaInfoMapper mediaInfoMapper,
                            StuStudentService stuStudentService,
                            EduClassService eduClassService,
                            SysUserService sysUserService) {
        this.mediaInfoMapper = mediaInfoMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
    }

    // ============================================================
    // 方法 1：page —— 管理列表（辅导员本班、书记/院长本院）
    // ============================================================
    @Override
    public PageResult<MediaInfoVO> page(MediaInfoQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "媒体信息由辅导员/书记/院长查看");
        applyScope(query);
        return doPage(query);
    }

    // ============================================================
    // 方法 2：myPage —— 我的媒体信息（学生本人）
    // ============================================================
    @Override
    public PageResult<MediaInfoVO> myPage(MediaInfoQuery query) {
        query.setUserId(StpUtil.getLoginIdAsLong());
        return doPage(query);
    }

    // ============================================================
    // 方法 3：detail —— 详情（教师范围内可查）
    // ============================================================
    @Override
    public MediaInfoVO detail(Long id) {
        Long userId = StpUtil.getLoginIdAsLong();
        MediaInfo info = findInScope(id, userId);
        return toVO(info);
    }

    // ============================================================
    // 方法 4：create —— 登记（教师为学生登记）
    // ============================================================
    @Override
    @Transactional
    public Long create(MediaInfoCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "媒体信息由辅导员/书记/院长登记");

        StuStudent student = stuStudentService.findByIdAny(dto.getStudentId());
        if (student == null || student.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "学生不存在");
        }
        assertStudentInScope(userId, student);

        MediaInfo info = new MediaInfo();
        info.setStudentId(student.getId());
        // 第 41 课：不拦未分班学生会写出 class_id=NULL 的行，被列表的 class_id IN / college_id= 条件永久挡在教师视野外（孤儿记录）——入口即拒
        if (student.getClassId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该学生尚未分班，请先完成分班再登记媒体信息");
        }
        info.setClassId(student.getClassId());
        if (student.getClassId() != null) {
            var clazz = eduClassService.findById(student.getClassId());
            info.setCollegeId(clazz != null ? clazz.getCollegeId() : null);
        }
        info.setPlatform(dto.getPlatform());
        info.setAccountName(dto.getAccountName());
        info.setAccountUrl(dto.getAccountUrl());
        info.setContentType(dto.getContentType());
        info.setFollowerCount(dto.getFollowerCount());
        info.setStatus(dto.getStatus() != null ? dto.getStatus() : 0);
        info.setRemark(dto.getRemark());
        info.setCreatorId(userId);
        info.setCreateTime(LocalDateTime.now());
        mediaInfoMapper.insert(info);
        log.info("用户[{}] 登记媒体信息 studentId={} platform={} id={}", userId, student.getId(),
                platformText(dto.getPlatform()), info.getId());
        return info.getId();
    }

    // ============================================================
    // 方法 5：update —— 编辑（关联学生不可改）
    // ============================================================
    @Override
    @Transactional
    public void update(Long id, MediaInfoUpdate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "媒体信息由辅导员/书记/院长编辑");
        findInScope(id, userId);

        MediaInfo patch = new MediaInfo();
        patch.setId(id);
        patch.setPlatform(dto.getPlatform());
        patch.setAccountName(dto.getAccountName());
        patch.setAccountUrl(dto.getAccountUrl());
        patch.setContentType(dto.getContentType());
        patch.setFollowerCount(dto.getFollowerCount());
        patch.setStatus(dto.getStatus());
        patch.setRemark(dto.getRemark());
        mediaInfoMapper.update(patch);
        log.info("用户[{}] 编辑媒体信息 id={}", userId, id);
    }

    // ============================================================
    // 方法 6：delete —— 软删除（书记/院长/admin）
    // ============================================================
    @Override
    @Transactional
    public void delete(Long id) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("secretary"), "媒体信息删除由书记/院长操作");
        findInScope(id, userId);
        mediaInfoMapper.softDelete(id);
        log.info("用户[{}] 删除媒体信息 id={}", userId, id);
    }

    // ============================================================
    // 私有助手
    // ============================================================

    /** 分页公共段：兜底 + 计数 + 文案翻译 */
    private PageResult<MediaInfoVO> doPage(MediaInfoQuery query) {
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

        long total = mediaInfoMapper.findCountByQuery(query);
        List<MediaInfoVO> records = mediaInfoMapper.findByQuery(query).stream()
                .map(vo -> {
                    vo.setPlatformText(platformText(vo.getPlatform()));
                    vo.setStatusText(statusText(vo.getStatus()));
                    return vo;
                }).toList();
        return new PageResult<>(total, records);
    }

    /** 存在性 + 数据范围复核 */
    private MediaInfo findInScope(Long id, Long userId) {
        MediaInfo info = mediaInfoMapper.findById(id);
        if (info == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "媒体信息不存在: id=" + id);
        }
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return info;
        if (roles.contains("dean") || roles.contains("secretary")) {
            var me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && me.getCollegeId().equals(info.getCollegeId())) return info;
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作其他学院的媒体信息");
        }
        if (roles.contains("counselor")) {
            if (info.getClassId() != null
                    && eduClassService.findClassIdsOrNone(userId).contains(info.getClassId())) return info;
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作其他班级的媒体信息");
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作媒体信息");
    }

    /** 校验目标学生在操作者范围内（create 时用） */
    private void assertStudentInScope(Long userId, StuStudent student) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;
        if (roles.contains("dean") || roles.contains("secretary")) {
            var me = sysUserService.findById(userId);
            Long studentCollegeId = null;
            if (student.getClassId() != null) {
                var clazz = eduClassService.findById(student.getClassId());
                studentCollegeId = clazz != null ? clazz.getCollegeId() : null;
            }
            if (me.getCollegeId() != null && me.getCollegeId().equals(studentCollegeId)) return;
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权为本院外学生登记媒体信息");
        }
        if (roles.contains("counselor")) {
            if (student.getClassId() != null
                    && eduClassService.findClassIdsOrNone(userId).contains(student.getClassId())) return;
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权为本班外学生登记媒体信息");
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, "无权登记媒体信息");
    }

    /** 读路径数据范围（管理列表） */
    private void applyScope(MediaInfoQuery query) {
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

    private MediaInfoVO toVO(MediaInfo info) {
        MediaInfoVO vo = new MediaInfoVO();
        vo.setId(info.getId());
        vo.setStudentId(info.getStudentId());
        vo.setPlatform(info.getPlatform());
        vo.setPlatformText(platformText(info.getPlatform()));
        vo.setAccountName(info.getAccountName());
        vo.setAccountUrl(info.getAccountUrl());
        vo.setContentType(info.getContentType());
        vo.setFollowerCount(info.getFollowerCount());
        vo.setStatus(info.getStatus());
        vo.setStatusText(statusText(info.getStatus()));
        vo.setRemark(info.getRemark());
        vo.setCreateTime(info.getCreateTime());
        vo.setUpdateTime(info.getUpdateTime());
        return vo;
    }

    private String platformText(Integer code) {
        return MediaPlatform.textOf(code);   // 四件套口径统一在枚举里（第 41 课：原来私有 switch 且兜底不一致）
    }

    private String statusText(Integer code) {
        return MediaStatus.textOf(code);   // 四件套口径统一在枚举里（第 41 课：原来私有 switch 且兜底不一致）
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