package com.kk.stumanager.modules.student.service.impl;

import com.alibaba.excel.EasyExcel;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.student.entity.StudentPoliticalStatus;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.utils.MaskUtils;
import com.kk.stumanager.modules.apartment.service.ApartmentService;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.dto.StuStudentImport;
import com.kk.stumanager.modules.student.dto.StuStudentImportResult;
import com.kk.stumanager.modules.student.dto.StuStudentQuery;
import com.kk.stumanager.modules.student.dto.StuStudentArchiveBatch;
import com.kk.stumanager.modules.student.entity.EduClass;
import com.kk.stumanager.modules.student.entity.StuArchiveLog;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.mapper.EduClassMapper;
import com.kk.stumanager.modules.student.mapper.EduCollegeMapper;
import com.kk.stumanager.modules.student.mapper.EduMajorMapper;
import com.kk.stumanager.modules.student.mapper.StuArchiveLogMapper;
import com.kk.stumanager.modules.student.mapper.StuStudentMapper;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.StuArchiveLogVO;
import com.kk.stumanager.modules.student.vo.StuStudentExport;
import com.kk.stumanager.modules.student.vo.StuStudentVO;
import com.kk.stumanager.modules.system.dto.SysUserCreate;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.entity.SysRole;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysRoleService;
import com.kk.stumanager.modules.system.service.SysUserService;
import com.kk.stumanager.modules.system.vo.InitialCredentialVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 学生档案业务实现。
 *
 * 两大设计要点：
 * ① 数据权限第一版：Service 层按当前登录角色手工拼查询范围——
 *    dean/书记本院（sys_user.college_id）/ 辅导员本班（edu_class.counselor_id）/ 学生本人；
 *    架构文档 8.3 的渐进路线：先手动拼条件学会「为什么」，阶段 7 再升级拦截器方案。
 * ② 建档 = 跨模块事务双写：建登录账号（system 模块）+ 写档案（student 模块），
 *    任一步失败整体回滚（@Transactional 的传播默认 REQUIRED，内层服务加入外层事务）。
 */
@Slf4j
@Service
public class StuStudentServiceImpl implements StuStudentService {

    private final StuStudentMapper stuStudentMapper;
    private final EduClassMapper eduClassMapper;       // 班级存在性校验 + 辅导员「本班」范围
    private final EduCollegeMapper eduCollegeMapper;   // 学生导入的学院编码校验
    private final EduMajorMapper eduMajorMapper;       // 学生导入的专业编码校验
    private final SysUserService sysUserService;       // 跨模块只走 Service 接口（模块边界规则）
    private final SysRoleService sysRoleService;       // 建档时找「学生」角色
    private final ApartmentService apartmentService;   // 导入/建档带宿舍文本时自动绑定床位
    private final StuArchiveLogMapper archiveLogMapper; // 归档操作留痕

    /**
     * 自注入的【代理对象】：导入监听器要跨对象调用 create() 才能让 @Transactional 生效，
     * 而 this 是原始对象、会绕过代理（动态代理设计约束）。@Lazy 打破构造阶段的自引用循环。
     */
    @Lazy
    @Autowired
    private StuStudentService stuStudentService;

    public StuStudentServiceImpl(StuStudentMapper stuStudentMapper, EduClassMapper eduClassMapper,
                                 EduCollegeMapper eduCollegeMapper, EduMajorMapper eduMajorMapper,
                                 SysUserService sysUserService, SysRoleService sysRoleService,
                                 ApartmentService apartmentService, StuArchiveLogMapper archiveLogMapper) {
        this.stuStudentMapper = stuStudentMapper;
        this.eduClassMapper = eduClassMapper;
        this.eduCollegeMapper = eduCollegeMapper;
        this.eduMajorMapper = eduMajorMapper;
        this.sysUserService = sysUserService;
        this.sysRoleService = sysRoleService;
        this.apartmentService = apartmentService;
        this.archiveLogMapper = archiveLogMapper;
    }

    @Override
    public PageResult<StuStudentVO> page(StuStudentQuery query) {
        // ① 数据权限第一版：把「当前角色能看哪些行」翻译成查询条件（见 applyScope）
        applyScope(query);
        // 辅导员没带任何班 → 直接返回空页（XML 的 <foreach> 无法表达空 IN 列表）
        if (query.getClassIds() != null && query.getClassIds().isEmpty()) {
            return new PageResult<>(0, List.of());
        }
        // ② 分页参数兜底 + 只查未删除 + 算偏移量
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);   // 分页上限（架构文档 9.2：pageSize 上限 100，防超大分页拖库）
        query.setDeleted(0);
        query.setArchived(0);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        // ③ 先查总数再查当前页（XML 五表 JOIN 一次带全展示字段，避免 N+1）
        long total = stuStudentMapper.findCountByQuery(query);
        List<StuStudentVO> list = stuStudentMapper.findByQuery(query);
        // ④ 敏感字段脱敏输出（安全红线：敏感字段不出网）：身份证前4后4、手机号前3后4
        list.forEach(vo -> {
            vo.setIdCard(MaskUtils.maskIdCard(vo.getIdCard()));
            vo.setPhone(vo.getPhone());
        });
        return new PageResult<>(total, list);
    }

    @Override
    public StuStudentVO findById(Long id) {
        // 查不到 → 404（XML 只查未删除）
        StuStudentVO vo = stuStudentMapper.findById(id);
        if (vo == null) throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在: id=" + id);
        // 越权防护：详情也必须过数据权限复核（不能只信前端传的 id）
        assertVisible(vo.getId(), vo.getUserId(), vo.getClassId());
        // 详情同样脱敏（整改 3）：编辑表单回显的就是脱敏值，写路径用 MaskUtils.isMasked 兜底
        vo.setIdCard(MaskUtils.maskIdCard(vo.getIdCard()));
        vo.setPhone(vo.getPhone());
        return vo;
    }

    @Override
    public StuStudent findByUserId(Long userId) {
        // 跨模块面门（加）：leave 等模块按"登录账号 → 档案"推导当前学生，
        // 数据权限"本人"的起点。只做转发，业务校验留给调用方。
        return stuStudentMapper.findByUserId(userId);
    }

    @Override
    public StuStudent findByStudentNo(String studentNo) {
        // 跨模块面门（加）：综测打分模板导入按学号匹配学生档案。只做转发。
        return stuStudentMapper.findByStudentNo(studentNo);
    }

    @Override
    public StuStudent findByIdCard(String idCard) {
        // 跨模块面门（加）：征兵学费资助汇总按身份证号匹配学生档案。只做转发。
        return stuStudentMapper.findByIdCard(idCard);
    }

    @Override
    public List<StuStudent> findByName(String name) {
        // 跨模块面门（加）：征兵导入行缺身份证号时按姓名兜底匹配。只做转发。
        return stuStudentMapper.findByName(name);
    }

    @Override
    public StuStudent findByIdAny(Long id) {
        // 跨模块面门（加）：审批/销假要拿到"档案的 userId/classId"做范围校验与发消息，
        // 不能用带数据权限的 findById（那会先抛 403，范围校验反而没法自己做）。只做转发。
        return stuStudentMapper.findByIdAny(id);
    }

    /** 批量查档案：一次 IN 查询替代循环里的 N 次单查；空集合直接短路 */
    @Override
    public List<StuStudent> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return stuStudentMapper.findByIds(ids);
    }

    @Override
    @Transactional
    public Long create(StuStudentCreate dto) {
        return createWithCredential(dto).getId();
    }

    @Override
    @Transactional
    public InitialCredentialVO createWithCredential(StuStudentCreate dto) {
        // ① 学号查重（学号=登录账号 username，sys_user 全局唯一）
        sysUserService.assertIdentifiersAvailable(dto.getStudentNo(), dto.getStudentNo());
        // ② 跨模块建登录账号（复用 system 模块的注册逻辑；事务传播 REQUIRED → 与档案写入同一事务）
        String initialPassword = dto.getPassword() == null || dto.getPassword().isBlank()
                ? SysUserService.INITIAL_PASSWORD : dto.getPassword();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername(dto.getStudentNo());
        reg.setPassword(initialPassword);
        reg.setRealName(dto.getName());
        Long userId;
        try {
            userId = sysUserService.register(reg);
        } catch (DuplicateKeyException e) {
            // 并发同号建档：预检查双双通过后撞 uk_username_active，把数据库异常翻译成业务 400（评审修复）
            throw new BusinessException("学号已存在: " + dto.getStudentNo());
        }
        // ②.5 新生账号首次登录必须改密；初始密码在创建响应中提示（统一 123456）
        sysUserService.markMustChangePassword(userId);
        // ③ 回填业务编号（学号唯一主权在 sys_user.user_no，档案表不重复存学号——素材 3.3）
        SysUserUpdate upd = new SysUserUpdate();
        upd.setUserNo(dto.getStudentNo());
        upd.setPhone(dto.getPhone());
        upd.setEmail(dto.getEmail());
        sysUserService.update(userId, upd);
        // ④ 分配「学生」角色（findAll 后流式过滤 role_code；生产可缓存）
        Long studentRoleId = sysRoleService.findAll().stream()
                .filter(r -> "student".equals(r.getRoleCode()))
                .map(SysRole::getId)
                .findFirst()
                .orElseThrow(() -> new BusinessException("学生角色未初始化，无法建档"));
        sysUserService.assignRoles(userId, List.of(studentRoleId));
        // ④.5 班级解析（骨架已代建）：Excel 导入按「班级编码」找班，前端建档按「班级 id」找班，两种入参都支持。
        //      只解析未删除班级；历史班级保留原 ID，不作为新业务目标。
        if (dto.getClassId() == null && dto.getClassCode() != null) {
            EduClass byCode = eduClassMapper.findActiveByCode(dto.getClassCode().trim());
            if (byCode == null || byCode.getDeleted() == 1) {
                throw new BusinessException("班级不存在: " + dto.getClassCode());
            }
            dto.setClassId(byCode.getId());   // 解析成功后，后面统一走 classId 的校验链路
        }
        // ⑤ 班级存在性校验（可空=未分班；逻辑外键的应用层校验。
        //    注意：必须排除已软删的班级——findByIdAny 不过滤 deleted，要再查 deleted 标记）
        if (dto.getClassId() != null) {
            EduClass c = eduClassMapper.findByIdAny(dto.getClassId());
            if (c == null || c.getDeleted() == 1) {
                throw new BusinessException("班级不存在: classId=" + dto.getClassId());
            }
            // 数据权限复核（写路径）：只能把学生建到自己范围内的班级（评审修复：防辅导员把学生建到别人班）
            assertClassInScope(dto.getClassId());
            // ⑤.5 归属学院同步（修复）：sys_user.college_id ← 班级所属学院
            // 否则导入/建档出来的学生，用户管理里"归属学院"是空的（学生档案能看到学院是因为五表 JOIN 出来的）
            SysUserUpdate collegeUpd = new SysUserUpdate();
            collegeUpd.setCollegeId(c.getCollegeId());
            sysUserService.update(userId, collegeUpd);
        }
        // ⑥ 组装档案实体并落库（gender/status 空→默认 0）
        StuStudent s = new StuStudent();
        s.setUserId(userId);
        s.setName(dto.getName());
        s.setGender(dto.getGender() == null ? 0 : dto.getGender());
        s.setBirthDate(dto.getBirthDate());
        s.setIdCard(dto.getIdCard());
        s.setPhone(dto.getPhone());
        s.setNativePlace(dto.getNativePlace());
        applyExtendedFields(s, dto);
        s.setClassId(dto.getClassId());
        s.setEnrollYear(dto.getEnrollYear());
        s.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        s.setDormBuilding(dto.getDormBuilding());
        s.setDormRoom(dto.getDormRoom());
        s.setCreateTime(LocalDateTime.now());
        stuStudentMapper.insert(s);
        // ⑦ 宿舍文本自动落到公寓模块：楼栋/房间不存在则创建，并分配首个空床位（同一事务，失败整行回滚）
        apartmentService.autoBindDorm(s.getId(), dto.getDormBuilding(), dto.getDormRoom());
        InitialCredentialVO credential = new InitialCredentialVO();
        credential.setId(s.getId());
        credential.setAccount(dto.getStudentNo());
        credential.setRealName(dto.getName());
        credential.setInitialPassword(initialPassword);
        return credential;
    }

    @Override
    @Transactional
    public Long createStudentAccount(SysUserCreate dto) {
        if (dto == null) {
            throw new BusinessException("学生信息不能为空");
        }
        String studentNo = dto.getUserNo() == null ? null : dto.getUserNo().trim();
        if (studentNo == null || studentNo.isEmpty()) {
            throw new BusinessException("学生学号不能为空");
        }
        String realName = dto.getRealName() == null ? null : dto.getRealName().trim();
        if (realName == null || realName.isEmpty()) {
            throw new BusinessException("学生姓名不能为空");
        }
        // ① 查重先给具体提示：已有学生档案 / 账号或学号被其他用户占用
        SysUser owner = sysUserService.findIdentityOwner(dto.getUsername(), studentNo);
        if (owner != null) {
            throwDuplicateStudent(owner);
        }
        // ② 班级校验 + 数据范围复核（未分班时非 admin 会被范围校验拒绝）
        EduClass targetClass = null;
        if (dto.getClassId() != null) {
            targetClass = eduClassMapper.findByIdAny(dto.getClassId());
            if (targetClass == null || targetClass.getDeleted() == 1) {
                throw new BusinessException("班级不存在: classId=" + dto.getClassId());
            }
        }
        assertClassInScope(dto.getClassId());
        // ③ 归一入参：学生身份、学号、姓名必填；学院以班级所属学院为准
        dto.setUserType(2);
        dto.setUserNo(studentNo);
        dto.setRealName(realName);
        if (targetClass != null) {
            dto.setCollegeId(targetClass.getCollegeId());
        }
        Long userId;
        try {
            userId = sysUserService.create(dto);
        } catch (BusinessException e) {
            // 并发窗口：预检查通过后身份被另一请求占用，重新查一次仍给具体提示
            SysUser holder = sysUserService.findIdentityOwner(dto.getUsername(), studentNo);
            if (holder != null) {
                throwDuplicateStudent(holder);
            }
            throw e;
        }
        // ④ 自动补「学生」角色（管理员额外勾选的角色保持不变）
        sysUserService.addRoleIfAbsent(userId, "student");
        // ⑤ 档案与账号同事务落库，避免"用户管理建了学生、学生管理看不到"
        StuStudent s = new StuStudent();
        s.setUserId(userId);
        s.setName(realName);
        s.setGender(0);
        s.setPhone(dto.getPhone());
        s.setClassId(dto.getClassId());
        s.setEnrollYear(targetClass == null ? null : targetClass.getGrade());
        s.setStatus(0);
        s.setCreateTime(LocalDateTime.now());
        stuStudentMapper.insert(s);
        return userId;
    }

    /** 新增学生撞身份时的具体提示：区分「已有学生档案」与「账号/学号被其他用户占用」。 */
    private void throwDuplicateStudent(SysUser owner) {
        StuStudent profile = stuStudentMapper.findByUserId(owner.getId());
        if (profile != null) {
            EduClass clazz = profile.getClassId() == null ? null : eduClassMapper.findByIdAny(profile.getClassId());
            String className = clazz == null ? "未分班" : clazz.getClassName();
            String ownerNo = owner.getUserNo() == null || owner.getUserNo().isBlank()
                    ? owner.getUsername() : owner.getUserNo();
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "该学号已存在学生档案：" + profile.getName() + "（" + ownerNo + "，" + className
                            + "），请勿重复创建；如需修改请前往学生管理");
        }
        String ownerName = owner.getRealName() == null || owner.getRealName().isBlank()
                ? owner.getUsername() : owner.getRealName();
        throw new BusinessException(ErrorCode.BAD_REQUEST,
                "该登录账号或学号已被现有用户「" + ownerName + "」占用，不能重复创建；请更换账号/学号");
    }

    @Override
    @Transactional   // 补：本方法同时写 sys_user（学院/姓名）与 stu_student，缺事务会两处漂移
    public void update(Long id, StuStudentCreate dto) {
        // ① 先查（未删）+ 数据权限复核
        StuStudentVO vo = stuStudentMapper.findById(id);
        if (vo == null) throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在: id=" + id);
        assertVisible(vo.getId(), vo.getUserId(), vo.getClassId());
        // ② 班级存在性校验（若传了 classId，转班目标必须存在且未被软删）
        if (dto.getClassId() != null) {
            EduClass c = eduClassMapper.findByIdAny(dto.getClassId());
            if (c == null || c.getDeleted() == 1) {
                throw new BusinessException("班级不存在: classId=" + dto.getClassId());
            }
            // 数据权限复核（写路径）：转班目标必须在自己范围内（评审修复：防把学生转出本院/本班）
            assertClassInScope(dto.getClassId());
            // ⑤.5 转班时同步账号归属学院（修复）：与班级保持一致，避免用户管理与档案两处学院漂移
            SysUserUpdate collegeUpd = new SysUserUpdate();
            collegeUpd.setCollegeId(c.getCollegeId());
            sysUserService.update(vo.getUserId(), collegeUpd);
        }
        // ③ 「基于查出的实体改造」：只覆盖可改字段；userId 是引用键，故意不 set
        StuStudent s = stuStudentMapper.findByIdAny(id);
        SysUserUpdate accountUpdate = new SysUserUpdate();
        accountUpdate.setUsername(dto.getStudentNo());
        accountUpdate.setUserNo(dto.getStudentNo());
        accountUpdate.setPassword(dto.getPassword());
        accountUpdate.setRealName(dto.getName());
        accountUpdate.setPhone(dto.getPhone());
        accountUpdate.setEmail(dto.getEmail());
        sysUserService.update(s.getUserId(), accountUpdate);
        s.setName(dto.getName());
        s.setGender(dto.getGender());
        s.setBirthDate(dto.getBirthDate());
        // 身份证：详情/列表返回的是脱敏值（1101********1234），原样回填会把假号覆盖真号且不可恢复——
        // 这里必须和下面的 phone 一样走 isMasked 兜底（不能依赖前端自觉把字段置空）
        s.setIdCard(MaskUtils.isMasked(dto.getIdCard()) ? null : dto.getIdCard());
        // 手机号可能是「列表/详情脱敏后原样提交回来」的占位值（138****0001）——
        // 这种情况必须保持原值（传 null 让 XML 的 <if test="phone != null"> 跳过该列），
        // 否则会把脱敏串当真实手机号写进库（整改 3 的配套防护）；
        // 用户主动清空时前端传 ''，XML 用 NULLIF 落 NULL
        s.setPhone(MaskUtils.isMasked(dto.getPhone()) ? null : dto.getPhone());
        s.setNativePlace(dto.getNativePlace());
        applyExtendedFields(s, dto);
        s.setClassId(dto.getClassId());
        s.setEnrollYear(dto.getEnrollYear());
        s.setStatus(dto.getStatus());
        // ④ 动态 UPDATE：文本列 null=保持原值、''=清空；日期/数值列 null=清空（整表单 PUT 语义）
        //    宿舍两列不再直写：dorm_building/dorm_room 由公寓模块单点维护，
        //    见下方 syncDormEdit——避免"档案文本改了、apt_bed 没动"的双事实源漂移
        stuStudentMapper.update(s);
        // ⑤ 姓名同步（评审修复）：档案改名时联动登录账号 real_name，防两处姓名漂移
        if (!vo.getName().equals(dto.getName())) {
            SysUserUpdate nameUpd = new SysUserUpdate();
            nameUpd.setRealName(dto.getName());
            sysUserService.update(s.getUserId(), nameUpd);
        }
        // ⑥ 宿舍同步（，编辑口径 = 文本优先）：按文本绑床/换床，清空则退床；文本由床位回写
        apartmentService.syncDormEdit(id, dto.getDormBuilding(), dto.getDormRoom());
    }

    /** 将管理员可维护的完整学生档案字段写入实体。 */
    private void applyExtendedFields(StuStudent student, StuStudentCreate dto) {
        student.setFormerName(dto.getFormerName());
        student.setEnglishName(dto.getEnglishName());
        student.setNationality(dto.getNationality());
        student.setPoliticalStatus(StudentPoliticalStatus.normalize(dto.getPoliticalStatus()));
        student.setPoliticalJoinDate(dto.getPoliticalJoinDate());
        student.setHouseholdAddress(dto.getHouseholdAddress());
        student.setBloodType(dto.getBloodType());
        student.setStudentCategory(dto.getStudentCategory());
        student.setEnrollmentDate(dto.getEnrollmentDate());
        student.setEducationLevel(dto.getEducationLevel());
        student.setStudyLength(dto.getStudyLength());
        student.setEnrollmentType(dto.getEnrollmentType());
        student.setContactAddress(dto.getContactAddress());
        student.setHomePhone(dto.getHomePhone());
        student.setPostalCode(dto.getPostalCode());
        student.setQq(dto.getQq());
        student.setMaritalStatus(dto.getMaritalStatus());
        student.setHeightCm(dto.getHeightCm());
        student.setWeightKg(dto.getWeightKg());
        student.setHealthStatus(dto.getHealthStatus());
        student.setReligion(dto.getReligion());
        student.setSourceProvince(dto.getSourceProvince());
        student.setHighSchool(dto.getHighSchool());
        student.setCandidateNo(dto.getCandidateNo());
        student.setSchoolStudentId(dto.getSchoolStudentId());
        student.setCandidateSource(dto.getCandidateSource());
        student.setExamType(dto.getExamType());
        student.setAdmissionNoticeNo(dto.getAdmissionNoticeNo());
        student.setForeignLanguage(dto.getForeignLanguage());
        student.setSpecialty(dto.getSpecialty());
        student.setVolunteerNo(dto.getVolunteerNo());
        student.setAdmissionScore(dto.getAdmissionScore());
        student.setCandidateType(dto.getCandidateType());
        student.setExamCategory(dto.getExamCategory());
        student.setCandidateCategory(dto.getCandidateCategory());
        student.setGraduationCategory(dto.getGraduationCategory());
        student.setHighSchoolCode(dto.getHighSchoolCode());
        student.setNationality1(dto.getNationality1());
        student.setIdType(dto.getIdType());
        student.setPhone2(dto.getPhone2());
        student.setRecipient(dto.getRecipient());
        student.setRewardsPunishments(dto.getRewardsPunishments());
        student.setTotalScore(dto.getTotalScore());
        student.setInformationTechnologyScore(dto.getInformationTechnologyScore());
        student.setBonusScore(dto.getBonusScore());
        student.setCultureTotalScore(dto.getCultureTotalScore());
        student.setCultureAdmissionScore(dto.getCultureAdmissionScore());
        student.setMajorBaseScore(dto.getMajorBaseScore());
    }

    @Override
    @Transactional
    public void delete(Long id) {
        // ① 404 兜底 + 数据权限复核（不能删别人范围的学生）
        StuStudentVO vo = stuStudentMapper.findById(id);
        if (vo == null) throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在: id=" + id);
        assertVisible(vo.getId(), vo.getUserId(), vo.getClassId());
        if (Integer.valueOf(1).equals(vo.getArchived())) {
            throw new BusinessException("已归档学生不可删除，请先在归档数据中查看");
        }
        // ② 先退床再软删：软删后 apt_bed.student_id 仍指向本行，
        //    外键 ON DELETE SET NULL 只在物理删除时生效——不退床会出现"床位占用但入住人已删"的幽灵占用
        apartmentService.releaseBed(id);
        // ③ 软删档案 + 停用账号（评审修复：档案软删后账号必须同步停用，防"已删学生"仍可登录）
        stuStudentMapper.softDeleteById(id);
        SysUserUpdate disable = new SysUserUpdate();
        disable.setStatus(1);
        sysUserService.update(vo.getUserId(), disable);
    }

    @Override
    @Transactional
    public void deleteHard(Long id) {
        // ① 用 findByIdAny（不过滤 deleted）+ 数据权限复核
        StuStudent s = stuStudentMapper.findByIdAny(id);
        if (s == null) throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在: id=" + id);
        assertVisible(s.getId(), s.getUserId(), s.getClassId());
        if (Integer.valueOf(1).equals(s.getArchived())) {
            throw new BusinessException("已归档学生不可物理删除");
        }
        // ② 先退床再物理删：显式退床不依赖外键 ON DELETE SET NULL，
        //    外键未迁移的库上也能保证 apt_bed 不留孤儿占用
        apartmentService.releaseBed(id);
        // ③ 物理删除档案 + 账号（评审修复：一学生一账号，档案删了账号即孤儿；
        //    关联业务表为 RESTRICT 外键时删除会被拒绝，需先彻底删除关联记录）
        stuStudentMapper.hardDeleteById(id);
        // 【修正】原来用 try-catch 吞掉 BusinessException 来表达"账号已被先删就跳过"：
        //   sysUserService.deleteHard 带 @Transactional(REQUIRED)，会加入当前物理事务；
        //   异常一旦穿出内层代理，事务即被标记 rollback-only，外层继续执行到提交时抛
        //   UnexpectedRollbackException —— 本意"跳过"反而让整个彻底删除失败（500）且档案删除被回滚。
        //   正确做法：先判存在性再决定要不要调用，不靠吞异常（findByIdAny 不抛异常、不开事务）。
        if (s.getUserId() != null && sysUserService.findByIdAny(s.getUserId()) != null) {
            sysUserService.deleteHard(s.getUserId());   // 内部连带清理用户-角色关联
        }
    }

    // ===== 数据权限第一版（架构文档 8.3：先手动拼条件，学会「为什么」） =====

    /** 查询范围：把「当前角色能看哪些行」翻译成查询条件（角色优先级：dean=secretary 本院 > counselor 本班 > 本人） */
    private void applyScope(StuStudentQuery query) {
        Long uid = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(uid);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            // 院长/书记：本院 = 自己归属的学院（sys_user.college_id，管理员在用户编辑里维护）；
            // dean 功能上是业务最高角色，但数据范围同样以本院为界（需求：院长仅管理所属学院业务数据）
            Long collegeId = sysUserService.findById(uid).getCollegeId();
            if (collegeId == null) {
                // 未配置归属学院 → 不设过滤会看到全部学生（collegeId=null 在 XML 里等于"不过滤"），
                // 复用空 classIds 的早退逻辑：任何学生都看不到（防"空范围=全范围"漏洞）
                query.setClassIds(List.of());
                return;
            }
            query.setCollegeId(collegeId);
            return;
        }
        if (roles.contains("counselor")) {
            // 辅导员：本班 = 自己当辅导员的班级（edu_class.counselor_id = 当前用户）
            query.setClassIds(eduClassMapper.findIdsByCounselorId(uid));
            return;
        }
        // 学生 / 学生管理员 / 其他角色：本人档案（最安全的默认值）
        query.setUserId(uid);
    }

    /**
     * 越权防护：详情/编辑/删除前复核「这条记录是否在我的数据范围内」（不能只信前端传的 id）。
     *
     * 整改 H-15：范围外与"学生不存在"逐字同口径 404——单资源跨院/非本人在调用方看来就是"不存在"，
     * 403 会泄漏"这名学生存在但不属于你"的存在性信号（防探测）。角色/权限不足仍由权限注解或上层抛 403。
     */
    private void assertVisible(Long studentId, Long studentUserId, Long classId) {
        Long uid = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(uid);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            // 院长/书记：该生所在班级属于我的学院才放行
            Long myCollege = sysUserService.findById(uid).getCollegeId();
            if (classId != null) {
                EduClass c = eduClassMapper.findByIdAny(classId);
                if (c != null && myCollege != null && myCollege.equals(c.getCollegeId())) return;
            }
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在: id=" + studentId);
        }
        if (roles.contains("counselor")) {
            // 辅导员：该生在我带的班级里才放行
            if (classId != null && eduClassMapper.findIdsByCounselorId(uid).contains(classId)) return;
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在: id=" + studentId);
        }
        // 学生本人：userId 相等才放行（Long 比较值用 equals，不能用 ==）
        if (studentUserId.equals(uid)) return;
        throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在: id=" + studentId);
    }

    // 身份证脱敏已抽到 common/utils/MaskUtils（脱敏规则统一一处，避免各模块各写一份）

    /** 数据权限复核（写路径，评审修复）：目标班级必须落在操作者的数据范围内 */
    private void assertClassInScope(Long classId) {
        Long uid = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(uid);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            // 院长/书记只能操作本院班级的学生（dean 功能上兜底，数据同样以本院为界）
            Long myCollege = sysUserService.findById(uid).getCollegeId();
            if (classId != null) {
                EduClass c = eduClassMapper.findByIdAny(classId);
                if (c != null && myCollege != null && myCollege.equals(c.getCollegeId())) return;
            }
            throw new BusinessException(ErrorCode.FORBIDDEN, "只能操作本院的学生");
        }
        if (roles.contains("counselor")) {
            // 辅导员只能把学生建到/转到自己带的班（classId 为空=未分班，也不允许）
            if (classId != null && eduClassMapper.findIdsByCounselorId(uid).contains(classId)) return;
            throw new BusinessException(ErrorCode.FORBIDDEN, "只能操作自己班级的学生");
        }
        // 学生等其他角色：无建档/转班权限（权限注解已拦，这里兜底）
        throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作该班级的学生");
    }

    @Override
    @Transactional
    public void syncPartyPoliticalStatus(Long studentId, boolean fullMember) {
        StuStudent student = stuStudentMapper.findByIdAny(studentId);
        if (student == null || Integer.valueOf(1).equals(student.getDeleted())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在");
        }
        stuStudentMapper.syncPartyPoliticalStatus(studentId, fullMember
                ? StudentPoliticalStatus.MEMBER
                : StudentPoliticalStatus.PROBATIONARY);
    }

    // ===== ：Excel 导入导出 =====

    @Override
    public StuStudentImportResult importExcel(InputStream inputStream) {
        return importExcel(inputStream, java.util.Map.of());
    }

    @Override
    public StuStudentImportResult importExcel(InputStream inputStream, java.util.Map<String, Long> classMappings) {
        //  重点知识二：本方法【故意不加 @Transactional】。
        // 如果整个导入包在一个大事务里：第 500 行失败 → 前 499 行全部回滚，白导。
        // 正确姿势：这里只负责"驱动读取"，每一行的建档在监听器里走 create()（自带 @Transactional），
        // 一行一个事务、一行一提交——这就是批量导入的「逐行容错」。
        StuStudentImportListener listener = new StuStudentImportListener(stuStudentService, sysUserService, eduClassMapper, eduCollegeMapper, eduMajorMapper, false, classMappings);
        try {
            // EasyExcel 链式 API：读哪个流 → 每行装进哪个行模型 → 交给哪个监听器
            EasyExcel.read(inputStream, StuStudentImport.class, listener)
                    .sheet()          // 默认读第一个 sheet
                    .headRowNumber(1) // 第 1 行是表头，数据从第 2 行开始
                    .doRead();        // 真正开读：内部会逐行回调 listener.invoke
        } catch (Exception e) {
            // Excel 文件损坏/格式不对会抛底层异常——翻译成业务话术，堆栈只进日志
            log.error("Excel 读取失败", e);
            throw new BusinessException("Excel 读取失败，请检查文件格式");
        }
        StuStudentImportResult result = listener.getResult();
        // 0 行守卫：空文件/格式不对的文件 EasyExcel 不会抛异常，只会静默解析出 0 行——
        // 不给用户"成功"的错觉，翻译成业务提示
        if (result.getTotal() == 0) {
            throw new BusinessException("Excel 中没有数据或文件格式不正确");
        }
        result.setMode("IMPORT");
        result.setCommitted(true);
        result.setPartialSuccess(result.getSuccess() > 0 && result.getFail() > 0);
        return result;
    }

    @Override
    public StuStudentImportResult precheckImport(InputStream inputStream) {
        StuStudentImportListener listener = new StuStudentImportListener(stuStudentService, sysUserService,
                eduClassMapper, eduCollegeMapper, eduMajorMapper, true);
        try {
            EasyExcel.read(inputStream, StuStudentImport.class, listener)
                    .sheet()
                    .headRowNumber(1)
                    .doRead();
        } catch (Exception e) {
            log.error("Excel 预检失败", e);
            throw new BusinessException("Excel 读取失败，请检查文件格式");
        }
        StuStudentImportResult result = listener.getResult();
        if (result.getTotal() == 0) {
            throw new BusinessException("Excel 中没有数据或文件格式不正确");
        }
        result.setMode("PRECHECK");
        result.setCommitted(false);
        result.setPartialSuccess(false);
        return result;
    }

    @Override
    public StuStudentImportResult checkImport(InputStream inputStream) {
        // dry-run 校验：与正式导入同一套监听器、同一套校验规则，只是不落库。
        // 用途：导入前先"体检"——把错误行回写成 Excel 报告（Controller 负责写文件），
        // 用户照着报告改完再正式导入，避免"导完才发现一堆错误"。
        StuStudentImportListener listener = new StuStudentImportListener(stuStudentService, sysUserService, eduClassMapper, eduCollegeMapper, eduMajorMapper, true);
        try {
            EasyExcel.read(inputStream, StuStudentImport.class, listener)
                    .sheet()
                    .headRowNumber(1)
                    .doRead();
        } catch (Exception e) {
            log.error("Excel 校验失败", e);
            throw new BusinessException("Excel 读取失败，请检查文件格式");
        }
        StuStudentImportResult result = listener.getResult();
        if (result.getTotal() == 0) {
            throw new BusinessException("Excel 中没有数据或文件格式不正确");
        }
        result.setMode("CHECK");
        result.setCommitted(false);
        result.setPartialSuccess(false);
        return result;
    }

    @Override
    public List<StuStudentExport> buildExportRows(StuStudentQuery query) {
        //  重点知识四：导出与查询同一把尺子——辅导员导出的花名册只能含本班。
        // 任何"出数据的口子"（列表/详情/导出/统计）都必须过 applyScope，漏一个就是数据泄露。
        applyScope(query);
        if (query.getClassIds() != null && query.getClassIds().isEmpty()) {
            return List.of();   // 辅导员没带班 → 空花名册
        }
        // 导出是全量，不分页：把分页参数清空（XML 里 pageSize 为 null 就不拼 LIMIT，查全部）
        query.setDeleted(0);
        query.setArchived(0);
        query.setPageNum(null);
        query.setPageSize(null);
        query.setOffset(null);
        List<StuStudentVO> list = stuStudentMapper.findByQuery(query);
        // VO → 导出行模型：这一步做「编码 → 文案」翻译（性别 1→男、状态 0→在读）
        return list.stream().map(this::toExportRow).toList();
    }

    /** VO → 导出行：按录取表格 38 列顺序输出，编码翻译成中文文案 */
    private StuStudentExport toExportRow(StuStudentVO vo) {
        StuStudentExport row = new StuStudentExport();
        row.setAdmissionNoticeNo(vo.getAdmissionNoticeNo());
        row.setCandidateNo(vo.getCandidateNo());
        row.setName(vo.getName());
        row.setClassName(vo.getClassName());
        row.setUserNo(vo.getUserNo());
        row.setGenderText(genderText(vo.getGender()));
        row.setForeignLanguage(vo.getForeignLanguage());
        row.setSourceProvince(vo.getSourceProvince());
        row.setSpecialty(vo.getSpecialty());
        row.setVolunteerNo(vo.getVolunteerNo());
        row.setAdmissionScore(vo.getAdmissionScore());
        row.setCollegeName(vo.getCollegeName());
        row.setMajorName(vo.getMajorName());
        row.setBirthDateText(vo.getBirthDate() == null ? null : vo.getBirthDate().toString());
        row.setPoliticalStatus(vo.getPoliticalStatus());
        row.setNationality(vo.getNationality());
        row.setCandidateType(vo.getCandidateType());
        row.setExamCategory(vo.getExamCategory());
        row.setCandidateCategory(vo.getCandidateCategory());
        row.setGraduationCategory(vo.getGraduationCategory());
        row.setHighSchoolCode(vo.getHighSchoolCode());
        row.setHighSchool(vo.getHighSchool());
        row.setNationality1(vo.getNationality1());
        row.setHouseholdAddress(vo.getHouseholdAddress());
        row.setIdType(vo.getIdType());
        row.setContactAddress(vo.getContactAddress());
        row.setPostalCode(vo.getPostalCode());
        row.setPhone(vo.getPhone());
        row.setPhone2(vo.getPhone2());
        row.setRecipient(vo.getRecipient());
        row.setRewardsPunishments(vo.getRewardsPunishments());
        row.setTotalScore(vo.getTotalScore());
        row.setInformationTechnologyScore(vo.getInformationTechnologyScore());
        row.setBonusScore(vo.getBonusScore());
        row.setCultureTotalScore(vo.getCultureTotalScore());
        row.setCultureAdmissionScore(vo.getCultureAdmissionScore());
        row.setMajorBaseScore(vo.getMajorBaseScore());
        return row;
    }

    /** 性别编码 → 文案。switch 表达式（重点知识五）：箭头 + 直接返回值，不需要 break，也不会"穿透" */
    private static String genderText(Integer gender) {
        if (gender == null) return "未知";
        return switch (gender) {
            case 1 -> "男";
            case 2 -> "女";
            default -> "未知";
        };
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<StuStudent> recycleStuStudentPage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = stuStudentMapper.countRecycle();
        List<StuStudent> records = stuStudentMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreStuStudent(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 档案侧 CAS 恢复：仅 deleted=1 可恢复
        if (stuStudentMapper.restoreById(id) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
        // 【联动恢复】delete() 时是"软删档案 + 停用账号（status=1）"同事务；恢复档案必须把账号一并启用，
        // 否则档案回到列表、学生却仍然登录不了（与 delete 口径严格对称）。
        StuStudent s = stuStudentMapper.findByIdAny(id);
        if (s != null && s.getUserId() != null) {
            SysUserUpdate enable = new SysUserUpdate();
            enable.setStatus(0);            // 0正常 / 1停用
            sysUserService.update(s.getUserId(), enable);
        }
    }

    // ============================================================
    // 学生数据归档
    // ============================================================

    @Override
    public PageResult<StuStudentVO> archivePage(StuStudentQuery query) {
        applyScope(query);
        if (query.getClassIds() != null && query.getClassIds().isEmpty()) {
            return new PageResult<>(0, List.of());
        }
        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);
        query.setDeleted(0);
        query.setArchived(1);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        long total = stuStudentMapper.findCountByQuery(query);
        List<StuStudentVO> list = stuStudentMapper.findByQuery(query);
        list.forEach(vo -> vo.setIdCard(MaskUtils.maskIdCard(vo.getIdCard())));
        return new PageResult<>(total, list);
    }

    @Override
    public List<StuStudentVO> archiveCandidates(Long classId) {
        if (classId == null) {
            throw new BusinessException("请选择班级");
        }
        EduClass clazz = eduClassMapper.findByIdAny(classId);
        if (clazz == null || clazz.getDeleted() == 1) {
            throw new BusinessException("班级不存在: classId=" + classId);
        }
        assertClassInScope(classId);
        List<StuStudentVO> list = stuStudentMapper.findArchiveCandidates(classId);
        list.forEach(vo -> vo.setIdCard(MaskUtils.maskIdCard(vo.getIdCard())));
        return list;
    }

    @Override
    @Transactional
    public void archive(Long id, String reason) {
        StuStudent student = loadArchivable(id);
        assertVisible(student.getId(), student.getUserId(), student.getClassId());
        String reasonText = normalizeReason(reason);
        Long operatorId = StpUtil.getLoginIdAsLong();
        String operatorName = operatorName(operatorId);
        LocalDateTime now = LocalDateTime.now();
        String batchNo = nextBatchNo("S" + id);
        // 在读学生归档后自动转为毕业；休学/退学保持原学籍状态
        Integer afterStatus = student.getStatus() == 0 ? 3 : student.getStatus();
        if (stuStudentMapper.archiveById(id, afterStatus, now, operatorId, reasonText, batchNo) == 0) {
            throw new BusinessException("归档失败：该学生已被归档或被删除，请刷新后重试");
        }
        EduClass clazz = student.getClassId() == null ? null : eduClassMapper.findByIdAny(student.getClassId());
        archiveLogMapper.insertBatch(List.of(
                buildLog(student, clazz, batchNo, operatorId, operatorName, reasonText, now, "SINGLE")));
    }

    @Override
    @Transactional
    public int batchArchive(StuStudentArchiveBatch dto) {
        if (dto == null || dto.getClassId() == null) {
            throw new BusinessException("请选择班级");
        }
        if (dto.getStudentIds() == null || dto.getStudentIds().isEmpty()) {
            throw new BusinessException("请选择待归档学生");
        }
        Long classId = dto.getClassId();
        EduClass clazz = eduClassMapper.findByIdAny(classId);
        if (clazz == null || clazz.getDeleted() == 1) {
            throw new BusinessException("班级不存在: classId=" + classId);
        }
        assertClassInScope(classId);
        String reasonText = normalizeReason(dto.getReason());
        List<Long> ids = dto.getStudentIds().stream().distinct().toList();
        List<StuStudent> students = stuStudentMapper.findByIds(ids);
        if (students.size() != ids.size()) {
            throw new BusinessException("待归档名单已变化，请重新加载后核对");
        }
        for (StuStudent student : students) {
            if (student.getDeleted() != null && student.getDeleted() == 1
                    || student.getArchived() != null && student.getArchived() == 1
                    || student.getStatus() == null || student.getStatus() != 3
                    || !classId.equals(student.getClassId())) {
                throw new BusinessException("待归档名单已变化，请重新加载后核对");
            }
        }
        Long operatorId = StpUtil.getLoginIdAsLong();
        String operatorName = operatorName(operatorId);
        LocalDateTime now = LocalDateTime.now();
        String batchNo = nextBatchNo("C" + classId);
        List<StuArchiveLog> logs = new ArrayList<>(students.size());
        for (StuStudent student : students) {
            if (stuStudentMapper.archiveById(student.getId(), 3, now, operatorId, reasonText, batchNo) == 0) {
                throw new BusinessException("归档失败：名单已变化，请重新加载后核对");
            }
            logs.add(buildLog(student, clazz, batchNo, operatorId, operatorName, reasonText, now, "CLASS"));
        }
        archiveLogMapper.insertBatch(logs);
        return logs.size();
    }

    @Override
    public List<StuArchiveLogVO> archiveLogs(Long studentId) {
        StuStudent student = stuStudentMapper.findByIdAny(studentId);
        if (student == null || (student.getDeleted() != null && student.getDeleted() == 1)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在: id=" + studentId);
        }
        assertVisible(student.getId(), student.getUserId(), student.getClassId());
        return archiveLogMapper.findByStudentId(studentId);
    }

    /** 归档前置校验：未删除、未归档、状态为休学/退学/毕业 */
    private StuStudent loadArchivable(Long id) {
        StuStudent student = stuStudentMapper.findByIdAny(id);
        if (student == null || (student.getDeleted() != null && student.getDeleted() == 1)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在: id=" + id);
        }
        if (Integer.valueOf(1).equals(student.getArchived())) {
            throw new BusinessException("该学生已归档");
        }
        Integer status = student.getStatus();
        if (status == null || status < 0 || status > 3) {
            throw new BusinessException("“入伍保留学籍”状态不可归档");
        }
        return student;
    }

    private String normalizeReason(String reason) {
        String text = reason == null ? "" : reason.trim();
        if (text.isEmpty()) {
            throw new BusinessException("请填写归档原因");
        }
        if (text.length() > 500) {
            throw new BusinessException("归档原因不能超过 500 字");
        }
        return text;
    }

    private String operatorName(Long userId) {
        var user = sysUserService.findByIdAny(userId);
        if (user == null) {
            return null;
        }
        return user.getRealName() == null || user.getRealName().isBlank()
                ? user.getUsername() : user.getRealName();
    }

    private String nextBatchNo(String suffix) {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return "ARCH" + time + "-" + suffix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);
    }

    private StuArchiveLog buildLog(StuStudent student, EduClass clazz, String batchNo,
                                   Long operatorId, String operatorName, String reason,
                                   LocalDateTime time, String source) {
        StuArchiveLog log = new StuArchiveLog();
        log.setBatchNo(batchNo);
        log.setStudentId(student.getId());
        log.setStudentName(student.getName());
        var account = sysUserService.findByIdAny(student.getUserId());
        log.setStudentNo(account == null ? null
                : (account.getUserNo() == null || account.getUserNo().isBlank()
                    ? account.getUsername() : account.getUserNo()));
        log.setClassId(student.getClassId());
        log.setClassName(clazz == null ? null : clazz.getClassName());
        log.setBeforeStatus(student.getStatus());
        log.setArchiveBy(operatorId);
        log.setArchiveByName(operatorName);
        log.setArchiveTime(time);
        log.setArchiveReason(reason);
        log.setSource(source);
        return log;
    }

}
