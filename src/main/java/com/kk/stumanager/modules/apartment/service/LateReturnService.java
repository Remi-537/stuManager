package com.kk.stumanager.modules.apartment.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.apartment.dto.LateReturnQuery;
import com.kk.stumanager.modules.apartment.dto.LateReturnSubmit;
import com.kk.stumanager.modules.apartment.vo.LateReturnRecordVO;
import com.kk.stumanager.modules.apartment.vo.LateReturnStudentVO;

/** 晚归登记业务接口。 */
public interface LateReturnService {

    /** 小程序按学号查询在读学生及宿舍信息（公开接口）。 */
    LateReturnStudentVO findStudentByNo(String studentNo);

    /** 小程序提交晚归登记（公开接口），返回记录 ID。 */
    Long submit(LateReturnSubmit dto, String clientIp);

    /** Web 管理端晚归记录分页（需 apartment:late:list）。 */
    PageResult<LateReturnRecordVO> page(LateReturnQuery query);
}
