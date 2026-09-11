package com.kk.stumanager.modules.disc.mapper;

import com.kk.stumanager.modules.disc.dto.DiscRemoveQuery;
import com.kk.stumanager.modules.disc.entity.DiscRemove;
import com.kk.stumanager.modules.disc.vo.DiscRemoveVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface DiscRemoveMapper {

    int insert(DiscRemove remove);

    DiscRemove findById(Long id);

    DiscRemove findByDecisionId(Long decisionId);

    int updateApprove(@Param("id") Long id,
                      @Param("status") Integer status,
                      @Param("approveBy") Long approveBy,
                      @Param("approveTime") LocalDateTime approveTime,
                      @Param("remark") String remark);

    /** 分页查询（JOIN 学生/班级/决定，含数据权限范围条件） */
    List<DiscRemoveVO> findByQuery(DiscRemoveQuery query);

    long findCountByQuery(DiscRemoveQuery query);

    /** 第 44 课：某违纪事件（经决定表中转）的全部解除申请记录，最新在前——详情弹窗用 */
    List<DiscRemoveVO> findVoListByCaseId(@Param("caseId") Long caseId);
}
