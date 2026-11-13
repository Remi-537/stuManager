package com.kk.stumanager.modules.party.service;

import com.kk.stumanager.modules.party.dto.PartyImportMode;
import com.kk.stumanager.modules.party.dto.PartyImportPreviewVO;
import com.kk.stumanager.modules.party.dto.PartyImportResultVO;

import java.io.InputStream;

/**
 * 党员档案批量导入：把系统外的党员名单录入为入党流程档案。
 *
 * <p>只匹配系统中已有的人员，不新建登录账号或学生档案；预览只校验不写库，
 * 提交为整批事务（任一行失败全部回滚）。</p>
 */
public interface PartyImportService {

    /** 预览：解析 + 校验（dry-run），返回可行/跳过/错误明细。 */
    PartyImportPreviewVO preview(InputStream inputStream, PartyImportMode mode);

    /** 提交：重新校验后整批写库；有错误行时 committed=false，不写任何数据。 */
    PartyImportResultVO commit(InputStream inputStream, PartyImportMode mode);
}
