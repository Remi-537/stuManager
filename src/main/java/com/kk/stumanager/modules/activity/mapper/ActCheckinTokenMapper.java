package com.kk.stumanager.modules.activity.mapper;

import com.kk.stumanager.modules.activity.entity.ActCheckinToken;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 签到/签退二维码 token（第 60 课）。 */
@Mapper
public interface ActCheckinTokenMapper {

    int insert(ActCheckinToken token);

    /** 有效码（status=1 且未过期）；不存在/过期/已作废一律返回 null */
    ActCheckinToken findValid(@Param("token") String token);

    /** 作废同活动同用途的旧码（生成新码时调用，保证只有最新一张可用） */
    int invalidatePrevious(@Param("activityId") Long activityId, @Param("purpose") Integer purpose);
    int hardDeleteByActivity(@Param("activityId") Long activityId);
}
