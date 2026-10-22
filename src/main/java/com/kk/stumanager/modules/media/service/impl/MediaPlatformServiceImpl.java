package com.kk.stumanager.modules.media.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.media.dto.MediaPlatformCreate;
import com.kk.stumanager.modules.media.dto.MediaPlatformQuery;
import com.kk.stumanager.modules.media.dto.MediaPlatformUpdate;
import com.kk.stumanager.modules.media.entity.MediaPlatform;
import com.kk.stumanager.modules.media.mapper.MediaPlatformMapper;
import com.kk.stumanager.modules.media.service.MediaPlatformService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 媒体平台字典业务层实现（第 48 课）。
 *
 * 字典是全局资产（不分学院）：平台被所有学院的登记共用，所以无 college 过滤；
 * 删除走"引用校验 + 软删"——被作品引用的平台只能停用不能删（快照虽不丢，
 * 但统计按 platform_id 聚合时会出现字典里查不到的"幽灵平台"）。
 */
@Service
@RequiredArgsConstructor
public class MediaPlatformServiceImpl implements MediaPlatformService {

    private final MediaPlatformMapper mediaPlatformMapper;

    @Override
    public List<MediaPlatform> listEnabled() {
        return mediaPlatformMapper.findAllActive();
    }

    @Override
    public PageResult<MediaPlatform> page(MediaPlatformQuery query) {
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
        long total = mediaPlatformMapper.findCountByQuery(query);
        List<MediaPlatform> records = mediaPlatformMapper.findByQuery(query);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public Long create(MediaPlatformCreate dto) {
        String name = dto.getName().trim();
        MediaPlatform conflict = mediaPlatformMapper.findActiveByName(name);
        if (conflict != null) {
            throw platformConflict(name, conflict);
        }
        MediaPlatform platform = new MediaPlatform();
        platform.setName(name);
        platform.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        platform.setStatus(1);   // 新平台默认启用
        try {
            mediaPlatformMapper.insert(platform);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "平台名称 " + name + " 已被占用，请刷新后重试");
        }
        return platform.getId();
    }

    @Override
    @Transactional
    public void update(Long id, MediaPlatformUpdate dto) {
        MediaPlatform platform = requireExists(id);
        String name = dto.getName().trim();
        // 改名撞了别的平台同样要拦（同名校验排除自己）
        MediaPlatform owner = mediaPlatformMapper.findActiveByName(name);
        if (owner != null && !owner.getId().equals(id)) {
            throw platformConflict(name, owner);
        }
        platform.setName(name);
        platform.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        platform.setStatus(dto.getStatus());
        try {
            mediaPlatformMapper.update(platform);
        } catch (DuplicateKeyException e) {
            throw platformConflict(name, mediaPlatformMapper.findActiveByNameForShare(name));
        }
    }

    @Override
    @Transactional
    public void delete(Long id) {
        requireExists(id);
        long referenced = mediaPlatformMapper.countArticlesByPlatformId(id);
        if (referenced > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "该平台下还有 " + referenced + " 条宣传作品，不能删除；如不再使用请改为停用");
        }
        mediaPlatformMapper.softDelete(id);
    }

    private MediaPlatform requireExists(Long id) {
        MediaPlatform platform = mediaPlatformMapper.findById(id);
        if (platform == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "平台不存在: id=" + id);
        }
        return platform;
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<MediaPlatform> recycleMediaPlatformPage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = mediaPlatformMapper.countRecycle();
        List<MediaPlatform> records = mediaPlatformMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreMediaPlatform(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        MediaPlatform deleted = mediaPlatformMapper.findByIdAny(id);
        if (deleted == null || deleted.getDeleted() != 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
        MediaPlatform conflict = mediaPlatformMapper.findActiveByName(deleted.getName());
        if (conflict != null) throw new BusinessException(ErrorCode.BAD_REQUEST, "平台名称已被平台「" + conflict.getName() + "」(id=" + conflict.getId() + ")占用");
        try {
            if (mediaPlatformMapper.restoreById(id) == 0) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
            }
        } catch (DuplicateKeyException e) {
            throw platformConflict(deleted.getName(), mediaPlatformMapper.findActiveByNameForShare(deleted.getName()));
        }
    }

    private BusinessException platformConflict(String name, MediaPlatform owner) {
        String target = owner == null ? "其他平台" : "平台「" + owner.getName() + "」(id=" + owner.getId() + ")";
        return new BusinessException(ErrorCode.BAD_REQUEST, "平台名称已存在：" + name + "，已被" + target + "占用，请更换名称或先删除占用记录再恢复");
    }

}
