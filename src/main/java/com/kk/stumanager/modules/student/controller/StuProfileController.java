package com.kk.stumanager.modules.student.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.modules.student.dto.StuProfileChangeSubmit;
import com.kk.stumanager.modules.student.dto.StuProfileReview;
import com.kk.stumanager.modules.student.service.StuProfileService;
import com.kk.stumanager.modules.student.vo.StuProfileChangeVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 学生个人信息自助编辑、管理员开关与辅导员审核。 */
@RestController
@RequestMapping("/student/profile")
@RequiredArgsConstructor
public class StuProfileController {
    private final StuProfileService profileService;

    @SaCheckLogin
    @GetMapping("/edit-config")
    public Result<Map<String, Boolean>> editConfig() {
        return Result.success(Map.of("enabled", profileService.editEnabled()));
    }

    @SaCheckLogin
    @OperationLog(module = "学生档案", action = "配置学生自助编辑")
    @PutMapping("/edit-config/{enabled}")
    public Result<Void> setEditConfig(@PathVariable boolean enabled) {
        profileService.setEditEnabled(enabled);
        return Result.success();
    }

    @SaCheckLogin
    @GetMapping("/change/my")
    public Result<StuProfileChangeVO> myLatest() {
        return Result.success(profileService.myLatest());
    }

    @SaCheckLogin
    @OperationLog(module = "学生档案", action = "提交个人信息变更")
    @PostMapping("/change")
    public Result<Long> submit(@RequestBody @Valid StuProfileChangeSubmit dto) {
        return Result.success(profileService.submit(dto));
    }

    @SaCheckLogin
    @GetMapping("/change/pending")
    public Result<List<StuProfileChangeVO>> pending() {
        return Result.success(profileService.pendingReviews());
    }

    @SaCheckLogin
    @OperationLog(module = "学生档案", action = "审核个人信息变更")
    @PostMapping("/change/{id}/review")
    public Result<Void> review(@PathVariable Long id, @RequestBody @Valid StuProfileReview dto) {
        profileService.review(id, dto);
        return Result.success();
    }
}
