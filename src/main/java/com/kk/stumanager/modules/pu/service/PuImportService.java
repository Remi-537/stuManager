package com.kk.stumanager.modules.pu.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.pu.dto.PuImportQuery;
import com.kk.stumanager.modules.pu.vo.PuImportVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * PU 截图导入业务：学生上传 → 异步识别 → 教师审核 → 综测取数。
 *
 * 并发约束由数据库生成列唯一键兜底（见 pu_import 表）：
 * 每生每学年最多一条待处理、一条生效，Service 只负责把冲突翻译成可读提示。
 */
public interface PuImportService {

    /**
     * 学生上传截图并投递识别任务。
     *
     * @param file         截图（jpg/jpeg/png）
     * @param academicYear 学生选择的学年（必须是具体学年，不能是 all）
     * @return 新建记录（status=0 待识别）
     */
    PuImportVO upload(MultipartFile file, String academicYear);

    /** 学生本人记录（按学年筛选可空=全部，倒序，含分类明细）。 */
    List<PuImportVO> myList(String academicYear);

    /** 单条详情：本人或具备审核权限且在其数据范围内的教师可看。 */
    PuImportVO detail(Long id);

    /** 教师审核列表（数据范围：admin 全部 / 院长书记本院 / 辅导员本班）。 */
    PageResult<PuImportVO> page(PuImportQuery query);

    /** 审核通过：该生该学年旧生效记录置为"已被替换"，本条生效。 */
    void approve(Long id, String remark);

    /** 审核驳回：保留识别结果，记录审核意见。 */
    void reject(Long id, String remark);
}