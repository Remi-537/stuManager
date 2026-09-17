package com.kk.stumanager.modules.media.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.media.dto.MediaArticleCreate;
import com.kk.stumanager.modules.media.dto.MediaArticleQuery;
import com.kk.stumanager.modules.media.dto.MediaArticleUpdate;
import com.kk.stumanager.modules.media.entity.MediaArticle;
import com.kk.stumanager.modules.media.entity.MediaPlatform;
import com.kk.stumanager.modules.media.mapper.MediaArticleMapper;
import com.kk.stumanager.modules.media.mapper.MediaPlatformMapper;
import com.kk.stumanager.modules.media.service.MediaArticleService;
import com.kk.stumanager.modules.media.vo.MediaArticleVO;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 宣传作品业务层实现（第 48 课）。
 *
 * 【三条口径】
 * ① 平台名快照：create/update 时按 platformId 查字典写入 platform_name，
 *    之后字典改名/停用都不回头改历史行——统计要的是"当时发布在哪个平台"；
 * ② 学院范围：college_id 取登记人学院（admin 登记的也落自己学院），
 *    page/detail/statistics 同用 filterCollegeId（admin=null 全量；无学院=-1 恒不匹配）；
 * ③ 越权=404 同文案（防探测，全项目惯例）。
 */
@Service
@RequiredArgsConstructor
public class MediaArticleServiceImpl implements MediaArticleService {

    private final MediaArticleMapper mediaArticleMapper;
    private final MediaPlatformMapper mediaPlatformMapper;
    private final SysUserService sysUserService;

    @Override
    public PageResult<MediaArticleVO> page(MediaArticleQuery query) {
        applyPaging(query);
        query.setFilterCollegeId(collegeScope());
        long total = mediaArticleMapper.findCountByQuery(query);
        List<MediaArticleVO> records = mediaArticleMapper.findByQuery(query);
        return new PageResult<>(total, records);
    }

    @Override
    public MediaArticleVO detail(Long id) {
        MediaArticleVO vo = mediaArticleMapper.findByIdVO(id);
        Long scope = collegeScope();
        if (vo == null || (scope != null && !scope.equals(vo.getCollegeId()))) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "宣传作品不存在: id=" + id);
        }
        return vo;
    }

    @Override
    @Transactional
    public Long create(MediaArticleCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        MediaPlatform platform = requireActivePlatform(dto.getPlatformId());
        Long collegeId = requireMyCollege(userId);

        MediaArticle article = new MediaArticle();
        article.setPlatformId(platform.getId());
        article.setPlatformName(platform.getName());     // 快照，服务端推导
        article.setCollegeId(collegeId);                 // 登记人学院，不信任前端
        article.setTitle(dto.getTitle().trim());
        article.setLevel(trimToNull(dto.getLevel()));
        article.setPublishTime(dto.getPublishTime());
        article.setUrl(trimToNull(dto.getUrl()));
        article.setAuthor(trimToNull(dto.getAuthor()));
        article.setContent(trimToNull(dto.getContent()));
        article.setCoverImage(trimToNull(dto.getCoverImage()));
        article.setReadCount(nz(dto.getReadCount()));
        article.setLikeCount(nz(dto.getLikeCount()));
        article.setWatchCount(nz(dto.getWatchCount()));
        article.setCommentCount(nz(dto.getCommentCount()));
        article.setScore(dto.getScore() == null ? BigDecimal.ZERO : dto.getScore());
        article.setRemark(trimToNull(dto.getRemark()));
        article.setCreatorId(userId);
        mediaArticleMapper.insert(article);
        return article.getId();
    }

    @Override
    @Transactional
    public void update(Long id, MediaArticleUpdate dto) {
        requireVisibleArticle(id);
        // 换平台：重新校验启用状态并刷新快照（platformName 仅在 platformId 非空时进 SET）
        String newPlatformName = null;
        if (dto.getPlatformId() != null) {
            MediaPlatform platform = requireActivePlatform(dto.getPlatformId());
            newPlatformName = platform.getName();
        }
        MediaArticle patch = new MediaArticle();
        patch.setId(id);
        patch.setPlatformId(dto.getPlatformId());
        patch.setPlatformName(newPlatformName);
        patch.setTitle(trimToNull(dto.getTitle()));
        patch.setLevel(dto.getLevel() == null ? null : trimToNull(dto.getLevel()));
        patch.setPublishTime(dto.getPublishTime());
        patch.setUrl(dto.getUrl());
        patch.setAuthor(dto.getAuthor());
        patch.setContent(dto.getContent());
        patch.setCoverImage(dto.getCoverImage());
        patch.setReadCount(dto.getReadCount());
        patch.setLikeCount(dto.getLikeCount());
        patch.setWatchCount(dto.getWatchCount());
        patch.setCommentCount(dto.getCommentCount());
        patch.setScore(dto.getScore());
        patch.setRemark(dto.getRemark());
        mediaArticleMapper.update(patch);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        requireVisibleArticle(id);
        mediaArticleMapper.softDelete(id);
    }

    @Override
    public Map<String, Object> statistics() {
        Long scope = collegeScope();
        Map<String, Object> result = new HashMap<>(4);
        result.put("byPlatform", mediaArticleMapper.statisticsByPlatform(scope));
        result.put("byLevel", mediaArticleMapper.statisticsByLevel(scope));
        return result;
    }

    // ============================================================
    // 私有助手
    // ============================================================

    /** 数据范围：admin=null 全量；其余=本人学院，无学院落 -1（恒不匹配） */
    private Long collegeScope() {
        if (isAdmin()) {
            return null;
        }
        Long college = sysUserService.findById(StpUtil.getLoginIdAsLong()).getCollegeId();
        return college == null ? -1L : college;
    }

    private boolean isAdmin() {
        return sysUserService.findRoleCodes(StpUtil.getLoginIdAsLong()).contains("admin");
    }

    /** 登记资格学院：教师账号必须已归属学院（admin 也按本人学院登记） */
    private Long requireMyCollege(Long userId) {
        Long college = sysUserService.findById(userId).getCollegeId();
        if (college == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号未归属学院，无法登记宣传作品");
        }
        return college;
    }

    private MediaPlatform requireActivePlatform(Long platformId) {
        MediaPlatform platform = mediaPlatformMapper.findById(platformId);
        if (platform == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "平台不存在: id=" + platformId);
        }
        if (platform.getStatus() == null || platform.getStatus() != 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "平台【" + platform.getName() + "】已停用，不能登记");
        }
        return platform;
    }

    /** 取出作品并复核学院范围（admin 放行；跨院=同 404 文案） */
    private MediaArticle requireVisibleArticle(Long id) {
        MediaArticle article = mediaArticleMapper.findById(id);
        if (article == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "宣传作品不存在: id=" + id);
        }
        Long scope = collegeScope();
        if (scope != null && !scope.equals(article.getCollegeId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "宣传作品不存在: id=" + id);
        }
        return article;
    }

    private void applyPaging(MediaArticleQuery query) {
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

    private static int nz(Integer value) {
        return value == null ? 0 : value;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<MediaArticle> recycleMediaArticlePage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = mediaArticleMapper.countRecycle();
        List<MediaArticle> records = mediaArticleMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreMediaArticle(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        if (mediaArticleMapper.restoreById(id) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
    }

}