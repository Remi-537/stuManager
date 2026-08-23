package com.kk.stumanager.module.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kk.stumanager.module.student.entity.EduCollege;
import org.apache.ibatis.annotations.Mapper;

/**
 * 学院数据访问层（MyBatis-Plus 版）。
 *
 * 空接口！insert / selectById / selectList / selectList(wrapper) /
 * updateById / deleteById（@TableLogic 自动软删）/ selectPage 全部来自 BaseMapper。
 * 对比之前每个模块手写 7 条 SQL，这就是 MP 的价值。
 */
@Mapper
public interface EduCollegeMapper extends BaseMapper<EduCollege> {
}
