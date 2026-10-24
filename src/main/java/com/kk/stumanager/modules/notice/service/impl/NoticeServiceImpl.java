package com.kk.stumanager.modules.notice.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.notice.dto.NoticeAttachmentInput;
import com.kk.stumanager.modules.notice.dto.NoticeCreate;
import com.kk.stumanager.modules.notice.dto.NoticeQuery;
import com.kk.stumanager.modules.notice.entity.Notice;
import com.kk.stumanager.modules.notice.entity.NoticeAttachment;
import com.kk.stumanager.modules.notice.entity.NoticeStatus;
import com.kk.stumanager.modules.notice.entity.NoticeType;
import com.kk.stumanager.modules.notice.mapper.NoticeMapper;
import com.kk.stumanager.modules.notice.service.NoticeService;
import com.kk.stumanager.modules.notice.vo.NoticeAttachmentVO;
import com.kk.stumanager.modules.notice.vo.NoticeVO;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysUserService;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 公告通知业务层实现（第 44 课⑥）。
 *
 * 【可见性模型】college_id=本院 的教师公告本院可见；college_id=NULL 是 admin 发的"全校公告"。
 * 非管理角色强制只看已发布——草稿是内部状态，不该出现在学生视野里。
 * 发布/撤回/删除全部走"带期望状态的 CAS UPDATE"（第 36 课口径），并发双击只会生效一次。
 */
@Service
@RequiredArgsConstructor
public class NoticeServiceImpl implements NoticeService {

    /** 单条公告附件上限（与前端提示保持一致） */
    private static final int MAX_ATTACHMENTS = 10;

    private static final int MAX_FILE_NAME_LENGTH = 200;

    private static final int MAX_FILE_URL_LENGTH = 500;

    private final NoticeMapper noticeMapper;
    private final SysUserService sysUserService;

    // ============================================================
    // 分页：三段范围（admin 全量 / 管理角色本院+全校 / 其他=本院已发布）
    // ============================================================
    @Override
    public PageResult<NoticeVO> page(NoticeQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        applyPaging(query);

        Long filterCollege = null;
        if (!isAdmin(userId)) {
            filterCollege = userCollegeOrNone(userId);
            if (!hasManage(userId)) {
                // 学生/辅导员：只能看已发布（草稿对其隐藏）
                query.setStatus(NoticeStatus.PUBLISHED.getCode());
            }
        }
        query.setFilterCollegeId(filterCollege);
        query.setIncludeGlobal(true);

        long total = noticeMapper.findCountByQuery(query);
        List<NoticeVO> records = noticeMapper.findByQuery(query);
        records.forEach(this::fillTexts);
        return new PageResult<>(total, records);
    }

    @Override
    public NoticeVO detail(Long id) {
        Long userId = StpUtil.getLoginIdAsLong();
        NoticeVO vo = noticeMapper.findByIdVO(id);
        if (vo == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "公告不存在: id=" + id);
        }
        // 越权/不可见一律 404 同文案（防探测）；非管理角色看不到草稿
        if (!isAdmin(userId) && !canRead(userId, vo.getCollegeId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "公告不存在: id=" + id);
        }
        if (!hasManage(userId) && vo.getStatus() != null && vo.getStatus() != NoticeStatus.PUBLISHED.getCode()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "公告不存在: id=" + id);
        }
        fillTexts(vo);
        vo.setAttachments(loadAttachments(id));
        return vo;
    }

    // ============================================================
    // 写动作（controller 已用 notice:manage 拦住无权限角色，这里管"归属与状态"）
    // ============================================================
    @Override
    @Transactional
    public Long create(NoticeCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        NoticeType.of(dto.getNoticeType());   // 非法类型立刻暴露

        Notice notice = new Notice();
        notice.setTitle(dto.getTitle().trim());
        notice.setContent(dto.getContent());
        notice.setNoticeType(dto.getNoticeType());
        notice.setPublisherId(userId);
        if (isAdmin(userId)) {
            notice.setCollegeId(null);        // admin 默认发"全校公告"
        } else {
            Long college = sysUserService.findById(userId).getCollegeId();
            if (college == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号未归属学院，无法发布公告");
            }
            notice.setCollegeId(college);     // 教师恒本院：不能"替别的学院发文"
        }
        boolean publishNow = Boolean.TRUE.equals(dto.getPublishNow());
        notice.setStatus(publishNow ? NoticeStatus.PUBLISHED.getCode() : NoticeStatus.DRAFT.getCode());
        notice.setPublishTime(publishNow ? LocalDateTime.now() : null);
        notice.setCreateTime(LocalDateTime.now());
        noticeMapper.insert(notice);
        saveAttachments(notice.getId(), dto.getAttachments());
        return notice.getId();
    }

    @Override
    @Transactional
    public void update(Long id, NoticeCreate dto) {
        Notice notice = requireVisibleNotice(id);
        if (notice.getStatus() != null && notice.getStatus() != NoticeStatus.DRAFT.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "已发布的公告请先撤回再编辑");
        }
        NoticeType.of(dto.getNoticeType());
        notice.setTitle(dto.getTitle().trim());
        notice.setContent(dto.getContent());
        notice.setNoticeType(dto.getNoticeType());
        noticeMapper.update(notice);
        // null = 老客户端未提交该字段，保留原附件；空数组 = 明确清空
        if (dto.getAttachments() != null) {
            noticeMapper.deleteAttachmentsByNoticeId(id);
            saveAttachments(id, dto.getAttachments());
        }
    }

    @Override
    @Transactional
    public void publish(Long id) {
        requireVisibleNotice(id);
        if (noticeMapper.updateStatus(id, NoticeStatus.DRAFT.getCode(),
                NoticeStatus.PUBLISHED.getCode(), LocalDateTime.now()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该公告已发布或状态已变化，请刷新");
        }
    }

    @Override
    @Transactional
    public void revoke(Long id) {
        requireVisibleNotice(id);
        if (noticeMapper.updateStatus(id, NoticeStatus.PUBLISHED.getCode(),
                NoticeStatus.DRAFT.getCode(), null) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该公告未发布或已被撤回，请刷新");
        }
    }

    @Override
    @Transactional
    public void delete(Long id) {
        // 归属/范围复核后走 CAS 删除：WHERE status=0（草稿）——与"发布"并发竞争时只可能一方成功
        requireVisibleNotice(id);
        if (noticeMapper.softDeleteDraft(id) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "已发布的公告不能直接删除，请先撤回");
        }
    }

    // ============================================================
    // 私有助手
    // ============================================================

    /** 取出公告并按"归属学院"复核操作范围（admin 放行；本院可操作；跨院=不存在） */
    private Notice requireVisibleNotice(Long id) {
        Long userId = StpUtil.getLoginIdAsLong();
        Notice notice = noticeMapper.findById(id);
        if (notice == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "公告不存在: id=" + id);
        }
        if (!isAdmin(userId) && !canManage(userId, notice.getCollegeId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "公告不存在: id=" + id);
        }
        return notice;
    }

    /** 读可见性：全校公告(null) 人人可读；本院公告仅本院可读（跨院=不可见） */
    private boolean canRead(Long userId, Long noticeCollegeId) {
        if (noticeCollegeId == null) {
            return true;   // 全校公告面向所有登录用户（含学生）
        }
        Long mine = sysUserService.findById(userId).getCollegeId();
        return mine != null && mine.equals(noticeCollegeId);
    }

    /** 管理归属：全校公告(null) 仅 admin 可管理；本院公告本院可管理（跨院=不可管理） */
    private boolean canManage(Long userId, Long noticeCollegeId) {
        if (noticeCollegeId == null) {
            return isAdmin(userId);   // 全校公告只有 admin 拥有编辑/流转权
        }
        Long mine = sysUserService.findById(userId).getCollegeId();
        return mine != null && mine.equals(noticeCollegeId);
    }

    private boolean isAdmin(Long userId) {
        return sysUserService.findRoleCodes(userId).contains("admin");
    }

    private boolean hasManage(Long userId) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        return roles.contains("admin") || roles.contains("dean") || roles.contains("secretary");
    }

    /** 本院范围：拿不到学院落 -1（恒不匹配），绝不放行全量 */
    private Long userCollegeOrNone(Long userId) {
        Long college = sysUserService.findById(userId).getCollegeId();
        return college == null ? -1L : college;
    }

    private void applyPaging(NoticeQuery query) {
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
    }

    /** 编码→文案（四件套 textOf；collegeName 为 NULL 时显示"全校"） */
    private void fillTexts(NoticeVO vo) {
        vo.setNoticeTypeText(NoticeType.textOf(vo.getNoticeType()));
        vo.setStatusText(NoticeStatus.textOf(vo.getStatus()));
        if (vo.getCollegeId() == null) {
            vo.setCollegeName("全校");
        }
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<Notice> recycleNoticePage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = noticeMapper.countRecycle();
        List<Notice> records = noticeMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreNotice(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        if (noticeMapper.restoreById(id) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
    }

    @Override
    @Transactional
    public void hardDeleteNotice(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 彻底删除 = 带「必须仍处于已删」前置的 CAS DELETE：影响 0 行说明记录不存在或已被恢复
        if (noticeMapper.hardDeleteById(id) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
        noticeMapper.deleteAttachmentsByNoticeId(id);
    }

    // ============================================================
    // 附件：本表只存元数据，文件本体由 FileService 落盘/OSS
    // ============================================================

    private void saveAttachments(Long noticeId, List<NoticeAttachmentInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            return;
        }
        if (inputs.size() > MAX_ATTACHMENTS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "最多上传 " + MAX_ATTACHMENTS + " 个附件");
        }
        List<NoticeAttachment> items = new ArrayList<>();
        Set<String> seenUrls = new HashSet<>();
        for (NoticeAttachmentInput input : inputs) {
            if (input == null) {
                continue;
            }
            String url = input.getUrl() == null ? "" : input.getUrl().trim();
            if (!isAllowedFileUrl(url)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "附件地址不合法，请重新上传");
            }
            if (!seenUrls.add(url)) {
                continue;   // 同一文件重复提交只保留一份
            }
            NoticeAttachment item = new NoticeAttachment();
            item.setFileName(attachmentName(input.getName(), url));
            item.setFileUrl(url);
            item.setFileSize(input.getSize() == null || input.getSize() < 0 ? 0L : input.getSize());
            item.setSortNo(items.size());
            items.add(item);
        }
        if (!items.isEmpty()) {
            noticeMapper.batchInsertAttachments(noticeId, items);
        }
    }

    private List<NoticeAttachmentVO> loadAttachments(Long noticeId) {
        return noticeMapper.findAttachmentsByNoticeId(noticeId).stream().map(item -> {
            NoticeAttachmentVO vo = new NoticeAttachmentVO();
            vo.setId(item.getId());
            vo.setName(item.getFileName());
            vo.setUrl(item.getFileUrl());
            vo.setSize(item.getFileSize());
            return vo;
        }).toList();
    }

    /**
     * 只接受上传接口产出的地址：本地 /file/view/... 或 http(s) 绝对地址。
     * 这能挡掉 javascript:/data: 等会被渲染到页面的危险协议。
     */
    private boolean isAllowedFileUrl(String url) {
        if (url.isEmpty() || url.length() > MAX_FILE_URL_LENGTH
                || url.chars().anyMatch(Character::isWhitespace)) {
            return false;
        }
        if (url.startsWith("https://") || url.startsWith("http://")) {
            return true;
        }
        return url.startsWith("/") && url.contains("/file/view/") && !url.contains("..");
    }

    /** 文件名只用于展示与下载名：去掉目录部分、控制字符与 Windows 非法字符。 */
    private String attachmentName(String raw, String url) {
        String name = raw == null ? "" : raw.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1)
                .replaceAll("[\\u0000-\\u001F\\u007F:*?\"<>|]", "")
                .trim();
        if (name.isEmpty()) {
            name = url.substring(url.lastIndexOf('/') + 1);
        }
        if (name.isEmpty()) {
            name = "附件";
        }
        return name.length() > MAX_FILE_NAME_LENGTH
                ? name.substring(name.length() - MAX_FILE_NAME_LENGTH)
                : name;
    }

}