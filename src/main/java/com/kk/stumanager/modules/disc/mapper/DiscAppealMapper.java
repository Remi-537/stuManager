package com.kk.stumanager.modules.disc.mapper;

import com.kk.stumanager.modules.disc.dto.DiscAppealQuery;
import com.kk.stumanager.modules.disc.entity.DiscAppeal;
import com.kk.stumanager.modules.disc.vo.DiscAppealVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface DiscAppealMapper {

    int insert(DiscAppeal appeal);

    DiscAppeal findById(Long id);

    /** 该处分下最新一条申诉（单行映射；SQL 已 ORDER BY id DESC LIMIT 1，防 TooManyResults） */
    DiscAppeal findByDecisionId(Long decisionId);

    /** 处理申诉：状态 + 处理人/时间/意见回填 */
    int updateHandle(@Param("id") Long id,
                     @Param("status") Integer status,
                     @Param("handleBy") Long handleBy,
                     @Param("handleTime") LocalDateTime handleTime,
                     @Param("remark") String remark);

    /** 分页查询（JOIN 学生/班级/决定，含数据权限范围条件） */
    List<DiscAppealVO> findByQuery(DiscAppealQuery query);

    long findCountByQuery(DiscAppealQuery query);

    /** 第 44 课：某违纪事件（经决定表中转）的全部申诉记录，最新在前——详情弹窗用 */
    List<DiscAppealVO> findVoListByCaseId(@Param("caseId") Long caseId);
}
