package com.kk.stumanager.modules.student.mapper;

import com.kk.stumanager.modules.student.entity.StuProfileChange;
import com.kk.stumanager.modules.student.vo.StuProfileChangeVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 学生个人信息变更申请数据访问。 */
@Mapper
public interface StuProfileChangeMapper {
    int insert(StuProfileChange change);
    StuProfileChange findById(@Param("id") Long id);
    StuProfileChangeVO findLatestByStudent(@Param("studentId") Long studentId);
    int countPendingByStudent(@Param("studentId") Long studentId);
    List<StuProfileChangeVO> findPendingByCounselor(@Param("counselorId") Long counselorId);
    int review(@Param("id") Long id, @Param("status") Integer status,
               @Param("reviewerId") Long reviewerId, @Param("remark") String remark);
    int applyToStudent(StuProfileChange change);
}
