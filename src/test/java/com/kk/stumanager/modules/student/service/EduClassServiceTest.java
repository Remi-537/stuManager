package com.kk.stumanager.modules.student.service;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.student.dto.EduClassCreate;
import com.kk.stumanager.modules.student.dto.EduClassQuery;
import com.kk.stumanager.modules.student.dto.EduMajorCreate;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 班级服务测试（第 8 课之三）。
 *
 * 重点覆盖本课两个新知识点：
 * ① 三表 JOIN：分页/详情带 collegeName + majorName；
 * ② 一致性校验：专业必须属于所选学院（create/update 双重拦截）。
 */
@SpringBootTest
@Transactional
@DisplayName("班级服务测试")
class EduClassServiceTest {

    @Autowired
    private EduClassService eduClassService;
    @Autowired
    private EduMajorService eduMajorService;   // 软删专业回归用例用

    /** 快捷构造入参：collegeId=1（计算机学院，种子）、majorId=1（软件工程，种子，属于学院 1） */
    private EduClassCreate dto(String code) {
        EduClassCreate d = new EduClassCreate();
        d.setClassCode(code);
        d.setClassName("测试班级");
        d.setGrade("2025");
        d.setCollegeId(1L);
        d.setMajorId(1L);
        return d;
    }

    @Test
    @DisplayName("分页-种子 4 个班级且带学院/专业名称")
    void page_shouldReturnSeededClassesWithNames() {
        PageResult<EduClassVO> page = eduClassService.page(new EduClassQuery());
        assertThat(page.getTotal()).isEqualTo(4);   // lesson11 种子
        EduClassVO first = page.getRecords().get(0);
        assertThat(first.getCollegeName()).isNotNull();     // 三表 JOIN 带出
        assertThat(first.getMajorName()).isNotNull();
    }

    @Test
    @DisplayName("详情-带学院名与专业名")
    void findById_shouldReturnJoinedNames() {
        EduClassVO vo = eduClassService.findById(1L);
        assertThat(vo.getClassCode()).isEqualTo("SE2401");
        assertThat(vo.getCollegeName()).isEqualTo("计算机学院");
        assertThat(vo.getMajorName()).isEqualTo("软件工程");
    }

    @Test
    @DisplayName("详情-不存在抛 404")
    void findById_shouldThrow404ForMissing() {
        assertThrows(BusinessException.class, () -> eduClassService.findById(999999L));
    }

    @Test
    @DisplayName("新增-成功后可查回")
    void create_shouldPersist() {
        Long id = eduClassService.create(dto("UT" + System.currentTimeMillis()));
        EduClassVO vo = eduClassService.findById(id);
        assertThat(vo).isNotNull();
        assertThat(vo.getCollegeName()).isEqualTo("计算机学院");
    }

    @Test
    @DisplayName("新增-编码查重")
    void create_shouldRejectDuplicateCode() {
        EduClassCreate d = dto("UT" + System.currentTimeMillis());
        eduClassService.create(d);
        BusinessException ex = assertThrows(BusinessException.class, () -> eduClassService.create(d));
        assertThat(ex.getMessage()).contains(d.getClassCode(), d.getClassName(), "占用", "id=");
    }

    @Test
    @DisplayName("新增-学院不存在")
    void create_shouldRejectMissingCollege() {
        EduClassCreate d = dto("UT" + System.currentTimeMillis());
        d.setCollegeId(999999L);
        BusinessException ex = assertThrows(BusinessException.class, () -> eduClassService.create(d));
        assertThat(ex.getMessage()).contains("学院不存在");
    }

    @Test
    @DisplayName("新增-专业不存在")
    void create_shouldRejectMissingMajor() {
        EduClassCreate d = dto("UT" + System.currentTimeMillis());
        d.setMajorId(999999L);
        BusinessException ex = assertThrows(BusinessException.class, () -> eduClassService.create(d));
        assertThat(ex.getMessage()).contains("专业不存在");
    }

    @Test
    @DisplayName("新增-专业已软删拒绝（评审修复：软删状态不得作为有效引用）")
    void create_shouldRejectSoftDeletedMajor() {
        // 建一个测试专业并软删（该专业下无班级，允许软删）
        EduMajorCreate mc = new EduMajorCreate();
        mc.setMajorCode("UTM" + System.currentTimeMillis() % 100000000);
        mc.setMajorName("已软删测试专业");
        mc.setCollegeId(1L);
        Long majorId = eduMajorService.create(mc);
        eduMajorService.delete(majorId);

        EduClassCreate d = dto("UT" + System.currentTimeMillis());
        d.setMajorId(majorId);
        BusinessException ex = assertThrows(BusinessException.class, () -> eduClassService.create(d));
        assertThat(ex.getMessage()).contains("专业不存在");
    }

    @Test
    @DisplayName("新增-辅导员必须是辅导员角色（评审修复）")
    void create_shouldRejectNonCounselor() {
        EduClassCreate d = dto("UT" + System.currentTimeMillis());
        d.setCounselorId(1L);   // admin 没有 counselor 角色
        BusinessException ex = assertThrows(BusinessException.class, () -> eduClassService.create(d));
        assertThat(ex.getMessage()).contains("不是辅导员");
    }

    @Test
    @DisplayName("编辑-非辅导员角色不能设为辅导员（整改 #10：编辑与新增同一套规则）")
    void update_shouldRejectNonCounselor() {
        String code = "UT" + System.currentTimeMillis();
        Long id = eduClassService.create(dto(code));
        EduClassCreate upd = dto(code);
        upd.setCounselorId(1L);   // admin 没有 counselor 角色
        BusinessException ex = assertThrows(BusinessException.class, () -> eduClassService.update(id, upd));
        assertThat(ex.getMessage()).contains("不是辅导员");
    }

    @Test
    @DisplayName("专业跨院移动-班级学院联动（评审修复）")
    void majorMove_shouldSyncClassCollege() {
        // 建一个外国语学院(2)的专业 + 挂一个班
        EduMajorCreate mc = new EduMajorCreate();
        mc.setMajorCode("UTM" + System.currentTimeMillis() % 100000000);
        mc.setMajorName("联动测试专业");
        mc.setCollegeId(2L);
        Long majorId = eduMajorService.create(mc);
        EduClassCreate cc = dto("UTC" + System.currentTimeMillis() % 100000000);
        cc.setCollegeId(2L);
        cc.setMajorId(majorId);
        Long classId = eduClassService.create(cc);

        // 专业移到计算机学院(1)
        mc.setMajorName("联动测试专业");
        mc.setCollegeId(1L);
        eduMajorService.update(majorId, mc);

        // 班级的 college_id 必须跟着变
        assertThat(eduClassService.findById(classId).getCollegeId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("新增-一致性校验：专业不属于学院")
    void create_shouldRejectMajorFromOtherCollege() {
        EduClassCreate d = dto("UT" + System.currentTimeMillis());
        d.setCollegeId(2L);   // 外国语学院
        d.setMajorId(1L);     // 软件工程属于计算机学院 → 必须拒绝
        BusinessException ex = assertThrows(BusinessException.class, () -> eduClassService.create(d));
        assertThat(ex.getMessage()).contains("不属于");
    }

    @Test
    @DisplayName("编辑-可改字段生效、编码不可改")
    void update_shouldChangeFieldsButNotCode() {
        String code = "UT" + System.currentTimeMillis();
        Long id = eduClassService.create(dto(code));
        EduClassCreate upd = dto(code);
        upd.setClassName("改名后班级");
        upd.setGrade("2026");
        eduClassService.update(id, upd);
        EduClassVO vo = eduClassService.findById(id);
        assertThat(vo.getClassName()).isEqualTo("改名后班级");
        assertThat(vo.getGrade()).isEqualTo("2026");
        assertThat(vo.getClassCode()).isEqualTo(code);   // 引用键不可变
    }

    @Test
    @DisplayName("辅导员-支持显式解绑且重复解绑幂等")
    void unbindCounselor_shouldClearRelation() {
        Long id = 1L;
        assertThat(eduClassService.findById(id).getCounselorId()).isNotNull();

        eduClassService.unbindCounselor(id);
        eduClassService.unbindCounselor(id);

        assertThat(eduClassService.findById(id).getCounselorId()).isNull();
    }

    @Test
    @DisplayName("编辑-不存在抛 404")
    void update_shouldThrow404ForMissing() {
        assertThrows(BusinessException.class, () -> eduClassService.update(999999L, dto("UTX")));
    }

    @Test
    @DisplayName("软删-删除后详情 404")
    void delete_shouldSoftDelete() {
        Long id = eduClassService.create(dto("UT" + System.currentTimeMillis()));
        eduClassService.delete(id);
        assertThrows(BusinessException.class, () -> eduClassService.findById(id));
    }

    @Test
    @DisplayName("软删-重复删除抛 404")
    void delete_shouldThrow404ForAlreadyDeleted() {
        Long id = eduClassService.create(dto("UT" + System.currentTimeMillis()));
        eduClassService.delete(id);
        assertThrows(BusinessException.class, () -> eduClassService.delete(id));
    }

    @Test
    @DisplayName("彻底删除-不存在抛 404")
    void deleteHard_shouldThrow404ForMissing() {
        assertThrows(BusinessException.class, () -> eduClassService.deleteHard(999999L));
    }
}
