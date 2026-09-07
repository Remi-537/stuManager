package com.kk.stumanager.module.party.mapper;

import com.kk.stumanager.module.party.dto.PartyProfileQuery;
import com.kk.stumanager.module.party.entity.PartyProfile;
import com.kk.stumanager.module.party.vo.PartyProfileVO;

// ============================================================
// 第 17 课 · 档案 Mapper 接口
// 接口声明已写好；5 个方法签名由你写（去掉「// 」照敲）——
// 方法名必须与 PartyProfileMapper.xml 里的语句 id 一一对应（MyBatis 靠 namespace+id 绑定）。
// ============================================================
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PartyProfileMapper {

    // 新增档案（XML 里 useGeneratedKeys 回填主键）
    // int insert(PartyProfile profile);

    // 分页查询：JOIN 学生/班级 + LEFT JOIN 进行中的流程行，返回 VO
    // List<PartyProfileVO> findByQuery(PartyProfileQuery query);

    // 同条件总数
    // long findCountByQuery(PartyProfileQuery query);

    // 不限删除状态查询（建档去重/推进前校验用）
    // PartyProfile findByIdAny(Long id);

    // 转正联动：改档案身份为党员（@Param 双参数，XML 用 #{id}/#{profileType}）
    // int updateType(@Param("id") Long id, @Param("profileType") Integer profileType);
}
