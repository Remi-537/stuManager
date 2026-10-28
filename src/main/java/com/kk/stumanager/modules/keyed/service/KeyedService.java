package com.kk.stumanager.modules.keyed.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.keyed.dto.KeyedCaseCreate;
import com.kk.stumanager.modules.keyed.dto.KeyedCaseQuery;
import com.kk.stumanager.modules.keyed.dto.KeyedRecordCreate;
import com.kk.stumanager.modules.keyed.dto.KeyedResolveCreate;
import com.kk.stumanager.modules.keyed.vo.KeyedCaseDetailVO;
import com.kk.stumanager.modules.keyed.vo.KeyedCaseVO;
import com.kk.stumanager.modules.keyed.entity.KeyedStudent;

/**
 * 重点关注业务接口（第 37 课：长期关注类模块）。
 *
 * 数据范围规则（与危机模块同口径）：dean/书记本院、辅导员本班；学生完全不可见。
 */
public interface KeyedService {

    /** 分页查询（按当前登录角色自动附加数据范围；含类别/等级/状态文案与记录条数） */
    PageResult<KeyedCaseVO> page(KeyedCaseQuery query);

    /** 详情（主体 + 跟踪记录时间线；越权 403） */
    KeyedCaseDetailVO detail(Long id);

    /** 建档（同学生同类别在档查重；班级/学院从学生档案冗余），返回档案 ID */
    Long create(KeyedCaseCreate dto);

    /** 编辑基础信息（类别/等级/原因；studentId 不可改） */
    void update(Long id, KeyedCaseCreate dto);

    /** 解除（在档 → 已解除，CAS 防并发双击），需写解除原因 */
    void resolve(Long id, KeyedResolveCreate dto);

    /** 逻辑删除 */
    void delete(Long id);

    /** 追加跟踪帮扶记录（append-only；仅"在档"可追加），返回记录 ID */
    Long addRecord(KeyedRecordCreate dto);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的重点关注记录 */
    PageResult<KeyedStudent> recycleKeyedStudentPage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restoreKeyedStudent(Long id);

}