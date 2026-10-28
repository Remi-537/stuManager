package com.kk.stumanager.modules.keyed.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.keyed.dto.KeyedAttachmentInput;
import com.kk.stumanager.modules.keyed.dto.KeyedCaseCreate;
import com.kk.stumanager.modules.keyed.dto.KeyedCaseQuery;
import com.kk.stumanager.modules.keyed.dto.KeyedRecordCreate;
import com.kk.stumanager.modules.keyed.dto.KeyedResolveCreate;
import com.kk.stumanager.modules.keyed.entity.KeyedAttachment;
import com.kk.stumanager.modules.keyed.entity.KeyedCategory;
import com.kk.stumanager.modules.keyed.entity.KeyedLevel;
import com.kk.stumanager.modules.keyed.entity.KeyedRecord;
import com.kk.stumanager.modules.keyed.entity.KeyedStatus;
import com.kk.stumanager.modules.keyed.entity.KeyedStudent;
import com.kk.stumanager.modules.keyed.mapper.KeyedRecordMapper;
import com.kk.stumanager.modules.keyed.mapper.KeyedStudentMapper;
import com.kk.stumanager.modules.keyed.service.KeyedService;
import com.kk.stumanager.modules.keyed.vo.KeyedCaseDetailVO;
import com.kk.stumanager.modules.keyed.vo.KeyedCaseVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 重点关注业务实现（第 37 课 · 长期关注类模块）。
 *
 * 【本课核心一：与危机模块的分工】crisis 管"突发事件"（上报即存、分级即时通知），
 * keyed 管"长期关注"（建档 → 跟踪时间线 → 解除）。两者表结构相似但业务节奏完全不同。
 *
 * 【本课核心二：一行 = 一个完整关注周期】同一学生同类别在档不允许重复建档；
 * 解除后再次出现同类问题应新建档案，跟踪记录不跨周期混在一起。
 *
 * 【本课核心三：终态不可回退】已解除是终态（转移表 KeyedStatus），
 * 解除动作用 CAS（WHERE status=0）防并发双击——第 36 课口径的延续。
 */
@Slf4j
@Service
public class KeyedServiceImpl implements KeyedService {

    private static final int MAX_ATTACHMENTS = 10;
    private static final int MAX_FILE_URL_LENGTH = 500;
    private static final int MAX_FILE_NAME_LENGTH = 200;

    private final KeyedStudentMapper keyedStudentMapper;
    private final KeyedRecordMapper keyedRecordMapper;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysUserService sysUserService;

    public KeyedServiceImpl(KeyedStudentMapper keyedStudentMapper,
                            KeyedRecordMapper keyedRecordMapper,
                            StuStudentService stuStudentService,
                            EduClassService eduClassService,
                            SysUserService sysUserService) {
        this.keyedStudentMapper = keyedStudentMapper;
        this.keyedRecordMapper = keyedRecordMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
    }

    // ============================================================
    // 方法 1：page —— 档案分页（数据范围）
    // ============================================================
    @Override
    public PageResult<KeyedCaseVO> page(KeyedCaseQuery query) {

        // ── ① 分页兜底 + 偏移量 ────────────────────────────────────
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

        // ── ② 数据范围 ────────────────────────────────────────────
        applyScope(query);

        // ── ③ 总数 + 当前页 + 文案翻译 ─────────────────────────────
        long total = keyedStudentMapper.findCountByQuery(query);
        List<KeyedCaseVO> records = keyedStudentMapper.findByQuery(query).stream()
                .map(vo -> {
                    vo.setCategoryText(categoryText(vo.getCategory()));
                    vo.setLevelText(levelText(vo.getLevel()));
                    vo.setStatusText(statusText(vo.getStatus()));
                    return vo;
                }).toList();
        return new PageResult<>(total, records);
    }

    // ============================================================
    // 方法 2：detail —— 档案详情（含跟踪时间线）
    // ============================================================
    @Override
    public KeyedCaseDetailVO detail(Long id) {

        // ── ① 存在性 + 数据范围复核（详情也要过范围，不能只靠列表过滤）──
        KeyedStudent keyed = keyedStudentMapper.findById(id);
        if (keyed == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "重点档案不存在: id=" + id);
        }
        assertInScope(StpUtil.getLoginIdAsLong(), keyed);

        // ── ② 主表详情 + 文案翻译 + 跟踪时间线 ────────────────────
        KeyedCaseDetailVO vo = keyedStudentMapper.findDetailById(id);
        vo.setCategoryText(categoryText(vo.getCategory()));
        vo.setLevelText(levelText(vo.getLevel()));
        vo.setStatusText(statusText(vo.getStatus()));
        vo.setRecords(keyedRecordMapper.findByKeyedId(id));
        vo.setAttachments(keyedStudentMapper.findAttachmentsByKeyedId(id));
        return vo;
    }

    // ============================================================
    // 方法 3：create —— 建档（同周期查重 + 三列冗余同源）
    // ============================================================
    @Override
    @Transactional
    public Long create(KeyedCaseCreate dto) {

        // ── ① 角色闸：辅导员建档（dean 恒放行；secretary 菜单口径无建档）──
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor"), "建档由辅导员操作");

        // ── ② 学生存在性 + 写路径范围复核（辅导员只能为本班学生建档）──
        StuStudent student = stuStudentService.findByIdAny(dto.getStudentId());
        if (student == null || student.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + dto.getStudentId());
        }
        assertStudentInScope(userId, student);

        // ── ③ 同一学生同类别"在档"查重（一行 = 一个完整关注周期）────
        KeyedStudent exist = keyedStudentMapper.findActiveByStudentAndCategory(
                dto.getStudentId(), dto.getCategory());
        if (exist != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "该学生已有「" + categoryText(dto.getCategory()) + "」类在档档案，请先解除后再重新建档");
        }

        // ── ④ 组装落库（classId/collegeId 从学生档案冗余，同源保证一致）──
        KeyedStudent keyed = new KeyedStudent();
        keyed.setStudentId(dto.getStudentId());
        // 第 41 课：不拦未分班学生会写出 class_id=NULL 的行，被列表的 class_id IN / college_id= 条件永久挡在教师视野外（孤儿记录）——入口即拒
        if (student.getClassId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该学生尚未分班，请先完成分班再建档");
        }
        keyed.setClassId(student.getClassId());
        if (student.getClassId() != null) {
            var clazz = eduClassService.findById(student.getClassId());
            keyed.setCollegeId(clazz != null ? clazz.getCollegeId() : null);
        }
        keyed.setCategory(dto.getCategory());
        keyed.setLevel(dto.getLevel());
        keyed.setReason(dto.getReason());
        keyed.setCreatorId(userId);
        keyed.setCreateTime(LocalDateTime.now());
        keyedStudentMapper.insert(keyed);
        saveAttachments(keyed.getId(), dto.getAttachments());
        log.info("用户[{}] 为学生[{}] 建立重点档案[{}] id={}", userId, dto.getStudentId(),
                categoryText(dto.getCategory()), keyed.getId());
        return keyed.getId();
    }

    // ============================================================
    // 方法 4：update —— 编辑基础信息
    // ============================================================
    @Override
    @Transactional
    public void update(Long id, KeyedCaseCreate dto) {

        // ── ① 角色闸 + 存在性 + 范围复核 ───────────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "编辑由辅导员/书记操作");
        KeyedStudent keyed = keyedStudentMapper.findById(id);
        if (keyed == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "重点档案不存在: id=" + id);
        }
        assertInScope(userId, keyed);

        // ── ② studentId 不可改：DTO 里的 studentId 必须与库中一致 ────
        // 学生归属变了应解除旧档另建新档（一行 = 一个关注周期），不允许"改档换人"
        if (!keyed.getStudentId().equals(dto.getStudentId())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "档案关联学生不可修改，请解除后重新建档");
        }

        // ── ③ 换类别时的在档查重（排除自身）────────────────────────
        if (!keyed.getCategory().equals(dto.getCategory())) {
            KeyedStudent exist = keyedStudentMapper.findActiveByStudentAndCategory(
                    keyed.getStudentId(), dto.getCategory());
            if (exist != null && !exist.getId().equals(id)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST,
                        "该学生已有「" + categoryText(dto.getCategory()) + "」类在档档案");
            }
        }

        // 只盖提交字段（类别/等级/原因），基于查出的 id 精确更新——部分更新不碰其他列
        KeyedStudent patch = new KeyedStudent();
        patch.setId(id);
        patch.setCategory(dto.getCategory());
        patch.setLevel(dto.getLevel());
        patch.setReason(dto.getReason());
        keyedStudentMapper.update(patch);

        // 附件：null = 不改；数组（含空数组）= 整体替换
        if (dto.getAttachments() != null) {
            keyedStudentMapper.deleteAttachmentsByKeyedId(id);
            saveAttachments(id, dto.getAttachments());
        }
        log.info("用户[{}] 编辑重点档案 id={}", userId, id);
    }

    // ============================================================
    // 方法 5：resolve —— 解除（在档 → 已解除，CAS）
    // ============================================================
    @Override
    @Transactional
    public void resolve(Long id, KeyedResolveCreate dto) {

        // ── ① 角色闸 + 存在性 + 范围复核 ───────────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "解除由辅导员/书记操作");
        KeyedStudent keyed = keyedStudentMapper.findById(id);
        if (keyed == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "重点档案不存在: id=" + id);
        }
        assertInScope(userId, keyed);

        // ── ② 状态闸：只有"在档"可解除（已解除是终态，不可回退）────
        KeyedStatus current = KeyedStatus.of(keyed.getStatus());
        if (!current.canTransitTo(KeyedStatus.RESOLVED)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "档案已解除，无需重复操作（当前：" + current.getText() + "）");
        }

        // ── ③ CAS 解除：WHERE status=0，影响行数 0 = 并发下已被解除 ──
        if (keyedStudentMapper.updateResolved(id, dto.getResolveReason(), userId) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该档案已被解除，请刷新后重试");
        }
        log.info("用户[{}] 解除重点档案 id={}", userId, id);
    }

    // ============================================================
    // 方法 6：delete —— 逻辑删除
    // ============================================================
    @Override
    @Transactional
    public void delete(Long id) {

        // ── ① 角色闸 + 存在性 + 范围复核 ───────────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("dean"), "删除由院长/管理员操作（与菜单 98 授权口径一致：counselor/secretary 无删除）");
        KeyedStudent keyed = keyedStudentMapper.findById(id);
        if (keyed == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "重点档案不存在: id=" + id);
        }
        assertInScope(userId, keyed);

        keyedStudentMapper.updateDeleted(id);
        log.info("用户[{}] 删除重点档案 id={}", userId, id);
    }

    // ============================================================
    // 方法 7：addRecord —— 追加跟踪帮扶记录（append-only）
    // ============================================================
    @Override
    @Transactional
    public Long addRecord(KeyedRecordCreate dto) {

        // ── ① 角色闸：辅导员/书记（dean 恒放行）────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "跟踪记录由辅导员/书记录入");

        // ── ② 档案存在 + 范围复核 + 状态闸（FOR UPDATE 锁行，防校验后被并发解除）──
        KeyedStudent keyed = keyedStudentMapper.findByIdForUpdate(dto.getKeyedId());
        if (keyed == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "重点档案不存在: id=" + dto.getKeyedId());
        }
        assertInScope(userId, keyed);
        KeyedStatus current = KeyedStatus.of(keyed.getStatus());
        if (current.isFinal()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "档案已" + current.getText() + "，不能再追加跟踪记录");
        }

        // ── ③ 落库（帮扶人取登录人，不信前端；append-only 无 update）──
        KeyedRecord record = new KeyedRecord();
        record.setKeyedId(dto.getKeyedId());
        record.setRecordTime(dto.getRecordTime());
        record.setContent(dto.getContent());
        record.setHelperId(userId);
        record.setEffect(dto.getEffect());
        record.setCreateTime(LocalDateTime.now());
        keyedRecordMapper.insert(record);
        log.info("用户[{}] 为重点档案[{}] 追加跟踪记录 id={}", userId, dto.getKeyedId(), record.getId());
        return record.getId();
    }

    // ============================================================
    // 私有助手（与危机模块同构的零件）
    // ============================================================

    /** 多角色闸：admin/dean 恒放行；命中任一角色即放行 */
    private void requireAnyRole(Long userId, List<String> roleCodes, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin") || roles.contains("dean")) return;
        for (String roleCode : roleCodes) {
            if (roles.contains(roleCode)) return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, message);
    }

    /** 写路径数据范围复核：建档时校验目标学生在当前用户范围内 */
    private void assertStudentInScope(Long userId, StuStudent student) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && student.getClassId() != null) {
                var clazz = eduClassService.findById(student.getClassId());
                if (clazz != null && me.getCollegeId().equals(clazz.getCollegeId())) return;
            }
        }
        if (roles.contains("counselor")) {
            if (student.getClassId() != null
                    && eduClassService.findClassIdsOrNone(userId).contains(student.getClassId())) return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, "无权为该学生建档");
    }

    /** 读/写路径数据范围复核：某档案是否在当前用户范围内 */
    private void assertInScope(Long userId, KeyedStudent keyed) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && me.getCollegeId().equals(keyed.getCollegeId())) return;
            // 跨院与"不存在"同口径 404（防探测）；角色不足才是 403（requireAnyRole 层）
            throw new BusinessException(ErrorCode.NOT_FOUND, "重点档案不存在: id=" + keyed.getId());
        }
        if (roles.contains("counselor")) {
            if (keyed.getClassId() != null
                    && eduClassService.findClassIdsOrNone(userId).contains(keyed.getClassId())) return;
            // 跨班与"不存在"同口径 404
            throw new BusinessException(ErrorCode.NOT_FOUND, "重点档案不存在: id=" + keyed.getId());
        }
        // 其他无权限角色：与"不存在"同口径 404（角色闸在 requireAnyRole，那里才 403）
        throw new BusinessException(ErrorCode.NOT_FOUND, "重点档案不存在: id=" + keyed.getId());
    }

    /** 读路径数据范围：dean/书记本院、辅导员本班、其他角色空范围（恒查不到） */
    private void applyScope(KeyedCaseQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            query.setCollegeId(me.getCollegeId() != null ? me.getCollegeId() : -1L);
            return;
        }
        if (roles.contains("counselor")) {
            query.setClassIds(eduClassService.findClassIdsOrNone(userId));
            return;
        }
        // 学生等无权限角色：范围置不可能匹配的值（空范围 ≠ 全范围，踩坑 #22/#28）
        query.setCollegeId(-1L);
        query.setClassIds(List.of(-1L));
    }

    /** 保存建档附件：只存元数据，地址白名单与文件名消毒与危机/公告附件同口径。 */
    private void saveAttachments(Long keyedId, List<KeyedAttachmentInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            return;
        }
        if (inputs.size() > MAX_ATTACHMENTS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "最多上传 " + MAX_ATTACHMENTS + " 个附件");
        }
        List<KeyedAttachment> items = new ArrayList<>();
        Set<String> seenUrls = new HashSet<>();
        for (KeyedAttachmentInput input : inputs) {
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
            KeyedAttachment item = new KeyedAttachment();
            item.setFileName(attachmentName(input.getName(), url));
            item.setFileUrl(url);
            item.setFileSize(input.getSize() == null || input.getSize() < 0 ? 0L : input.getSize());
            item.setSortNo(items.size());
            items.add(item);
        }
        if (!items.isEmpty()) {
            keyedStudentMapper.batchInsertAttachments(keyedId, items);
        }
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

    /** 类别文案（未知码兜底，列表展示不能因为脏数据整体 500） */
    private String categoryText(Integer code) {
        return KeyedCategory.textOf(code);   // 四件套口径统一在枚举里（第 41 课：原来私有 switch 且兜底不一致）
    }

    /** 等级文案 */
    private String levelText(Integer code) {
        return KeyedLevel.textOf(code);   // 四件套口径统一在枚举里（第 41 课：原来私有 switch 且兜底不一致）
    }

    /** 状态文案 */
    private String statusText(Integer code) {
        return KeyedStatus.textOf(code);   // 四件套口径统一在枚举里（第 41 课：原来私有 switch 且兜底不一致）
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<KeyedStudent> recycleKeyedStudentPage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = keyedStudentMapper.countRecycle();
        List<KeyedStudent> records = keyedStudentMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreKeyedStudent(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        if (keyedStudentMapper.restoreById(id) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
    }

}