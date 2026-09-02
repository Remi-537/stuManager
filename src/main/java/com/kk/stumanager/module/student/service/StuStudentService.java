package com.kk.stumanager.module.student.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.student.dto.StuStudentCreate;
import com.kk.stumanager.module.student.dto.StuStudentQuery;
import com.kk.stumanager.module.student.vo.StuStudentVO;

/**
 * 学生档案业务接口（第 9 课：数据权限第一版 + 跨模块事务建档）。
 *
 * 数据范围规则（架构文档 8.3 的渐进第一步，Service 层手工拼条件）：
 * admin 全部 / 书记本院 / 辅导员本班 / 学生本人。
 */
public interface StuStudentService {

    /** 分页查询（按当前登录角色自动附加数据范围；记录含账号+班级链信息，身份证脱敏） */
    PageResult<StuStudentVO> page(StuStudentQuery query);

    /** 按 ID 查询（不存在 404；越权 403——学生只能看自己） */
    StuStudentVO findById(Long id);

    /** 建档：跨模块事务双写（建登录账号+学生角色+档案），返回档案 ID */
    Long create(StuStudentCreate dto);

    /** 编辑（studentNo/userId 不可改；class_id 可改=转班） */
    void update(Long id, StuStudentCreate dto);

    /** 软删除 */
    void delete(Long id);

    /** 彻底删除（物理 DELETE） */
    void deleteHard(Long id);
}
