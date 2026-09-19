package com.kk.stumanager.modules.student.service;

import com.kk.stumanager.modules.student.dto.StuProfileChangeSubmit;
import com.kk.stumanager.modules.student.dto.StuProfileReview;
import com.kk.stumanager.modules.student.vo.StuProfileChangeVO;

import java.util.List;

/** 学生个人信息自助编辑与审核业务。 */
public interface StuProfileService {
    boolean editEnabled();
    void setEditEnabled(boolean enabled);
    StuProfileChangeVO myLatest();
    Long submit(StuProfileChangeSubmit dto);
    List<StuProfileChangeVO> pendingReviews();
    void review(Long id, StuProfileReview dto);
}
