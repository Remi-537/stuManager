package com.kk.stumanager.modules.apartment.mapper;

import com.kk.stumanager.modules.apartment.entity.AptLateReturn;
import com.kk.stumanager.modules.apartment.vo.LateReturnClassVO;
import com.kk.stumanager.modules.apartment.vo.LateReturnRecordVO;
import com.kk.stumanager.modules.apartment.vo.LateReturnStudentVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/** 晚归登记数据访问。 */
@Mapper
public interface AptLateReturnMapper {
    /** 有在读学生的班级下拉项（按年级、班级编码排序）。 */
    List<LateReturnClassVO> findClassOptions();

    /** 按班级 + 姓名 + 学号精确匹配在读学生及当前宿舍（床位优先，宿舍字段兜底）。 */
    LateReturnStudentVO findStudentByClassAndNameAndNo(@Param("classId") Long classId,
                                                       @Param("name") String name,
                                                       @Param("studentNo") String studentNo);

    /** 提交时按学号回查学生快照，不信任客户端回填。 */
    LateReturnStudentVO findStudentByNo(@Param("studentNo") String studentNo);

    int insertLateReturn(AptLateReturn record);

    List<LateReturnRecordVO> findPage(@Param("keyword") String keyword,
                                      @Param("dateFrom") LocalDateTime dateFrom,
                                      @Param("dateToExclusive") LocalDateTime dateToExclusive,
                                      @Param("offset") long offset,
                                      @Param("pageSize") int pageSize);

    long countPage(@Param("keyword") String keyword,
                   @Param("dateFrom") LocalDateTime dateFrom,
                   @Param("dateToExclusive") LocalDateTime dateToExclusive);

    List<AptLateReturn> findAttachmentsByIds(@Param("ids") List<Long> ids);
}
