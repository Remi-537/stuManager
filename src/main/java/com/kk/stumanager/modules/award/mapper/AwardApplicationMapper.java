package com.kk.stumanager.modules.award.mapper;

import com.kk.stumanager.modules.award.dto.AwardApplicationQuery;
import com.kk.stumanager.modules.award.entity.AwardApplication;
import com.kk.stumanager.modules.award.vo.AwardApplicationVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 评奖报名数据访问。 */
@Mapper
public interface AwardApplicationMapper {

    int insert(AwardApplication application);

    AwardApplication findByItemAndStudent(@Param("itemId") Long itemId,
                                          @Param("studentId") Long studentId);

    AwardApplication findByIdAny(@Param("id") Long id);

    AwardApplicationVO findVOById(@Param("id") Long id);

    List<AwardApplicationVO> findPage(AwardApplicationQuery query);

    long countPage(AwardApplicationQuery query);

    int updateStatusIf(@Param("id") Long id,
                       @Param("fromStatus") Integer fromStatus,
                       @Param("toStatus") Integer toStatus,
                       @Param("reviewRemark") String reviewRemark);

    /** 已通过（二审通过）人数：名额扣减口径。 */
    int countApproved(@Param("itemId") Long itemId);

    /** 驳回后重新提交：刷新理由/快照/报名时间，状态回到待一审。 */
    int resubmit(AwardApplication application);
}
