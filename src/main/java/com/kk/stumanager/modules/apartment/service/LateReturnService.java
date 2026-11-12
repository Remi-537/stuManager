package com.kk.stumanager.modules.apartment.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.apartment.dto.LateReturnQuery;
import com.kk.stumanager.modules.apartment.dto.LateReturnSubmit;
import com.kk.stumanager.modules.apartment.vo.LateReturnClassVO;
import com.kk.stumanager.modules.apartment.vo.LateReturnRecordVO;
import com.kk.stumanager.modules.apartment.vo.LateReturnStudentVO;

import java.util.List;

/** 晚归登记业务接口。 */
public interface LateReturnService {

    /** 小程序班级下拉：仅返回有在读学生的班级。 */
    List<LateReturnClassVO> classOptions();

    /** 小程序按班级 + 姓名 + 学号查询在读学生及宿舍信息（公开接口），三者需同时命中。 */
    LateReturnStudentVO findStudentByClassAndNameAndNo(Long classId, String name, String studentNo);

    /** 提交时按学号回查学生快照。 */
    LateReturnStudentVO findStudentByNo(String studentNo);

    /** 小程序提交晚归登记（公开接口），返回记录 ID。 */
    Long submit(LateReturnSubmit dto, String clientIp);

    /** Web 管理端晚归记录分页（需 apartment:late:list）。 */
    PageResult<LateReturnRecordVO> page(LateReturnQuery query);
}
